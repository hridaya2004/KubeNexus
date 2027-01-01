package client

import (
	"context"
	"errors"
	"fmt"
	"io"
	"strings"
	"sync"

	corev1 "k8s.io/api/core/v1"
	"k8s.io/client-go/kubernetes/scheme"
	"k8s.io/client-go/tools/remotecommand"
)

// ExecCallback receives streamed output and lifecycle events for an interactive
// exec session.
//
// Like log streaming, exec is a bidirectional stream rather than a request and
// response, so it stays a purpose-built binding rather than moving to the
// generic JSON resource methods.
type ExecCallback interface {
	// OnStdout and OnStderr deliver raw bytes, which may end in the middle of a character.
	OnStdout(data []byte)
	OnStderr(data []byte)
	// OnCommandNotFound replaces OnError when the container cannot run the command, for
	// example because its image has no such shell.
	OnCommandNotFound()
	OnError(err string)
	OnDone()
}

// errSessionClosed is returned by writes to a session that has ended.
var errSessionClosed = errors.New("session is closed")

// ExecSession represents an active interactive exec session in a container.
//
// mu guards only the closed flag and field reads. It is never held across a pipe
// write: stdin is an io.Pipe, so a write blocks until the remote side reads it,
// and holding the lock there would stop Close (and the session's own shutdown)
// from ever running.
type ExecSession struct {
	stdinWriter io.WriteCloser
	cancel      context.CancelFunc
	sizeQueue   *terminalSizeQueue // nil for sessions without a TTY
	mu          sync.Mutex
	closed      bool
}

// Resize tells the remote TTY its window size in character cells, as a terminal
// emulator does with TIOCSWINSZ. Sizes are coalesced so only the latest pending one is
// sent. It is a no-op for sessions without a TTY and fails once the session has ended.
func (s *ExecSession) Resize(cols, rows int32) error {
	if cols <= 0 || rows <= 0 {
		return fmt.Errorf("invalid terminal size %dx%d", cols, rows)
	}
	s.mu.Lock()
	queue, closed := s.sizeQueue, s.closed
	s.mu.Unlock()
	if closed {
		return errSessionClosed
	}
	if queue != nil {
		queue.push(remotecommand.TerminalSize{Width: clampUint16(cols), Height: clampUint16(rows)})
	}
	return nil
}

func clampUint16(v int32) uint16 {
	if v > 0xffff {
		return 0xffff
	}
	return uint16(v)
}

// terminalSizeQueue implements remotecommand.TerminalSizeQueue. Only the most recent
// size matters, so push replaces a size that has not been consumed yet.
type terminalSizeQueue struct {
	sizes chan remotecommand.TerminalSize
	done  <-chan struct{}
}

func newTerminalSizeQueue(done <-chan struct{}) *terminalSizeQueue {
	return &terminalSizeQueue{sizes: make(chan remotecommand.TerminalSize, 1), done: done}
}

func (q *terminalSizeQueue) push(size remotecommand.TerminalSize) {
	for {
		select {
		case q.sizes <- size:
			return
		default:
		}
		select {
		case <-q.sizes: // drop the stale, unconsumed size
		default:
		}
	}
}

// Next blocks until a size is pushed or the session ends. Returning nil tells
// remotecommand to stop watching for resizes.
func (q *terminalSizeQueue) Next() *remotecommand.TerminalSize {
	select {
	case size := <-q.sizes:
		return &size
	case <-q.done:
		return nil
	}
}

// Write writes string data to the container's standard input.
func (s *ExecSession) Write(data string) error {
	return s.WriteBytes([]byte(data))
}

// WriteBytes writes raw byte data to the container's standard input. It blocks until
// the remote side has consumed the data, so callers must not invoke it on a UI thread.
// Once the session has ended it returns "session is closed".
func (s *ExecSession) WriteBytes(data []byte) error {
	s.mu.Lock()
	writer, closed := s.stdinWriter, s.closed
	s.mu.Unlock()
	if closed || writer == nil {
		return errSessionClosed
	}
	if _, err := writer.Write(data); err != nil {
		if errors.Is(err, io.ErrClosedPipe) || errors.Is(err, errSessionClosed) {
			return errSessionClosed
		}
		return err
	}
	return nil
}

// Close terminates the exec session and releases associated resources. It unblocks
// any write in progress and is safe to call more than once.
func (s *ExecSession) Close() error {
	s.mu.Lock()
	if s.closed {
		s.mu.Unlock()
		return nil
	}
	s.closed = true
	cancel, writer := s.cancel, s.stdinWriter
	s.mu.Unlock()

	if cancel != nil {
		cancel()
	}
	if writer != nil {
		return writer.Close()
	}
	return nil
}

// callbackWriter hands each chunk of a stream to a callback, which must not keep it.
type callbackWriter func(data []byte)

func (w callbackWriter) Write(p []byte) (int, error) {
	// gomobile passes an empty slice to Java as null.
	if len(p) > 0 {
		w(p)
	}
	return len(p), nil
}

// shellMetacharacters are the characters that make a command need a shell to run.
const shellMetacharacters = " \t\n|&;<>()$`\\\"'*?[]#~=%{}!"

// commandArgv turns a command string into the exec argv. A single word with nothing a
// shell would interpret, such as "/bin/bash" or "/busybox/sh", is run directly so it
// works in images without /bin/sh (distroless :debug ships only /busybox/sh). Anything
// else is a command line and goes through /bin/sh -c.
func commandArgv(command string) []string {
	if !strings.ContainsAny(command, shellMetacharacters) {
		return []string{command}
	}
	return []string{"/bin/sh", "-c", command}
}

// StartExecSession starts an interactive exec session in a container with
// streaming callbacks and TTY support.
func (c *Client) StartExecSession(namespace, podName, container, command string, tty bool, callback ExecCallback) (*ExecSession, error) {
	if callback == nil {
		return nil, errors.New("callback cannot be nil")
	}

	cmdTrimmed := strings.TrimSpace(command)
	if cmdTrimmed == "" {
		cmdTrimmed = "/bin/sh"
	}

	opts := &corev1.PodExecOptions{
		Command: commandArgv(cmdTrimmed),
		Stdin:   true,
		Stdout:  true,
		Stderr:  !tty,
		TTY:     tty,
	}
	if container != "" {
		opts.Container = container
	}

	req := c.clientset.CoreV1().RESTClient().Post().
		Resource("pods").
		Namespace(namespace).
		Name(podName).
		SubResource("exec").
		VersionedParams(opts, scheme.ParameterCodec)

	execFactory := c.executorFactory
	if execFactory == nil {
		execFactory = defaultExecutorFactory
	}

	exec, err := execFactory(c.config, "POST", req.URL())
	if err != nil {
		return nil, fmt.Errorf("creating exec executor: %w", err)
	}

	sessionCtx, cancel := context.WithCancel(context.Background())
	stdinReader, stdinWriter := io.Pipe()

	session := &ExecSession{
		stdinWriter: stdinWriter,
		cancel:      cancel,
	}
	if tty {
		session.sizeQueue = newTerminalSizeQueue(sessionCtx.Done())
	}

	var stderrWriter io.Writer
	if !tty {
		stderrWriter = callbackWriter(callback.OnStderr)
	}

	go func() {
		defer callback.OnDone()
		defer func() {
			// Fail pending and future writes before anything else, so a writer blocked
			// on a stream that never started reading stdin is released.
			_ = stdinReader.CloseWithError(errSessionClosed)
			_ = session.Close()
		}()

		streamOptions := remotecommand.StreamOptions{
			Stdin:  stdinReader,
			Stdout: callbackWriter(callback.OnStdout),
			Stderr: stderrWriter,
			Tty:    tty,
		}
		// Assigned only when set: a nil *terminalSizeQueue in the interface field would
		// be a non-nil interface that remotecommand calls Next on.
		if session.sizeQueue != nil {
			streamOptions.TerminalSizeQueue = session.sizeQueue
		}
		err := exec.StreamWithContext(sessionCtx, streamOptions)
		if err == nil || sessionCtx.Err() != nil {
			return
		}
		if isCommandNotFound(err) {
			callback.OnCommandNotFound()
		} else {
			callback.OnError(err.Error())
		}
	}()

	return session, nil
}

package client

import (
	"context"
	"errors"
	"net/url"
	"slices"
	"strings"
	"sync"
	"testing"
	"time"

	"k8s.io/client-go/kubernetes"
	"k8s.io/client-go/rest"
	"k8s.io/client-go/tools/remotecommand"
)

type mockExecCallback struct {
	mu       sync.Mutex
	stdout   []string
	stderr   []string
	notFound bool
	errors   []string
	done     bool
}

func (m *mockExecCallback) OnStdout(data []byte) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.stdout = append(m.stdout, string(data))
}

func (m *mockExecCallback) OnStderr(data []byte) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.stderr = append(m.stderr, string(data))
}

func (m *mockExecCallback) OnCommandNotFound() {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.notFound = true
}

func (m *mockExecCallback) OnError(err string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.errors = append(m.errors, err)
}

func (m *mockExecCallback) OnDone() {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.done = true
}

func (m *mockExecCallback) isDone() bool {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.done
}

type mockExecutor struct {
	streamFunc func(ctx context.Context, options remotecommand.StreamOptions) error
}

func (m *mockExecutor) Stream(options remotecommand.StreamOptions) error {
	return m.StreamWithContext(context.Background(), options)
}

func (m *mockExecutor) StreamWithContext(ctx context.Context, options remotecommand.StreamOptions) error {
	if m.streamFunc != nil {
		return m.streamFunc(ctx, options)
	}
	return nil
}

// newOfflineClient builds a Client whose request construction works without a
// reachable API server, so exec can be exercised end to end with a mocked
// executor.
func newOfflineClient(t *testing.T) *Client {
	t.Helper()

	config := &rest.Config{Host: "http://localhost:8080"}
	clientset, err := kubernetes.NewForConfig(config)
	if err != nil {
		t.Fatalf("kubernetes.NewForConfig() error = %v", err)
	}

	return &Client{
		clientset: clientset,
		config:    config,
		timeout:   defaultTimeout,
	}
}

func TestDefaultExecutorFactory(t *testing.T) {
	config := &rest.Config{Host: "http://localhost:8080"}
	u, err := url.Parse("http://localhost:8080/api/v1/namespaces/default/pods/pod-1/exec")
	if err != nil {
		t.Fatalf("url.Parse() error = %v", err)
	}

	exec, err := defaultExecutorFactory(config, "POST", u)
	if err != nil {
		t.Fatalf("defaultExecutorFactory() error = %v", err)
	}
	if exec == nil {
		t.Fatal("defaultExecutorFactory() returned nil executor")
	}
}

func TestStartExecSession_NilCallback(t *testing.T) {
	c := &Client{timeout: defaultTimeout}
	_, err := c.StartExecSession("default", "pod-1", "container-1", "/bin/sh", true, nil)
	if err == nil {
		t.Fatal("StartExecSession with nil callback expected error, got nil")
	}
}

func TestStartExecSession_StreamsToCallback(t *testing.T) {
	c := newOfflineClient(t)

	streamDone := make(chan struct{})
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				defer close(streamDone)
				if options.Stdout != nil {
					_, _ = options.Stdout.Write([]byte("$ "))
				}
				return nil
			},
		}, nil
	}

	cb := &mockExecCallback{}
	session, err := c.StartExecSession("default", "pod-1", "container-1", "/bin/sh", true, cb)
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}
	if session == nil {
		t.Fatal("StartExecSession() returned nil session")
	}
	<-streamDone

	if err := session.Close(); err != nil {
		t.Errorf("Close() error = %v", err)
	}
}

// With a TTY there is no separate stderr stream, matching kubectl behaviour.
func TestStartExecSession_TTYHasNoStderrStream(t *testing.T) {
	c := newOfflineClient(t)

	gotStderr := make(chan bool, 1)
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				gotStderr <- options.Stderr != nil
				return nil
			},
		}, nil
	}

	session, err := c.StartExecSession("default", "pod-1", "c", "/bin/sh", true, &mockExecCallback{})
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}
	defer func() { _ = session.Close() }()

	if hasStderr := <-gotStderr; hasStderr {
		t.Error("Stderr stream is set for a TTY session, want nil")
	}
}

func TestStartExecSession_DefaultsBlankCommandToShell(t *testing.T) {
	c := newOfflineClient(t)

	gotCommand := make(chan string, 1)
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		gotCommand <- u.RawQuery
		return &mockExecutor{}, nil
	}

	session, err := c.StartExecSession("default", "pod-1", "c", "   ", false, &mockExecCallback{})
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}
	defer func() { _ = session.Close() }()

	if query := <-gotCommand; !strings.Contains(query, "%2Fbin%2Fsh") && !strings.Contains(query, "/bin/sh") {
		t.Errorf("request query = %q, want it to carry /bin/sh", query)
	}
}

func TestCommandArgv(t *testing.T) {
	tests := []struct {
		command string
		want    []string
	}{
		{"/bin/bash", []string{"/bin/bash"}},
		{"/busybox/sh", []string{"/busybox/sh"}},
		{"uname", []string{"uname"}},
		{"ls -la", []string{"/bin/sh", "-c", "ls -la"}},
		{"cat /etc/os-release | head -1", []string{"/bin/sh", "-c", "cat /etc/os-release | head -1"}},
		{"echo $HOME", []string{"/bin/sh", "-c", "echo $HOME"}},
		{"ls*", []string{"/bin/sh", "-c", "ls*"}},
	}
	for _, tt := range tests {
		got := commandArgv(tt.command)
		if strings.Join(got, "\x00") != strings.Join(tt.want, "\x00") {
			t.Errorf("commandArgv(%q) = %q, want %q", tt.command, got, tt.want)
		}
	}
}

func TestExecSession_ClosedOperations(t *testing.T) {
	s := &ExecSession{}
	if err := s.Close(); err != nil {
		t.Errorf("Close() error = %v", err)
	}
	if err := s.Close(); err != nil {
		t.Errorf("second Close() error = %v", err)
	}

	if err := s.Write("data"); err == nil {
		t.Error("Write() on closed session expected error, got nil")
	}
	if err := s.WriteBytes([]byte("data")); err == nil {
		t.Error("WriteBytes() on closed session expected error, got nil")
	}
}

// A write issued while the stream is still connecting blocks, because nothing reads
// stdin yet. If the connection then fails, the write must be released and the session
// must still shut down; previously the write held the session lock that shutdown needed,
// so the write, Close and OnDone all hung forever.
func TestExecSession_WriteDuringFailedConnectDoesNotDeadlock(t *testing.T) {
	c := newOfflineClient(t)

	release := make(chan struct{})
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				<-release // never reads stdin, like a stream that fails to connect
				return errors.New("error dialing backend: 403 Forbidden")
			},
		}, nil
	}

	cb := &mockExecCallback{}
	session, err := c.StartExecSession("default", "pod-1", "c", "/bin/sh", true, cb)
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}

	writeErr := make(chan error, 1)
	go func() { writeErr <- session.WriteBytes([]byte("ls\r")) }()
	time.Sleep(50 * time.Millisecond) // let the write block on the pipe
	close(release)

	select {
	case err := <-writeErr:
		if !errors.Is(err, errSessionClosed) {
			t.Errorf("WriteBytes() error = %v, want %v", err, errSessionClosed)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("WriteBytes() still blocked after the stream failed")
	}

	closed := make(chan error, 1)
	go func() { closed <- session.Close() }()
	select {
	case <-closed:
	case <-time.After(2 * time.Second):
		t.Fatal("Close() blocked")
	}

	deadline := time.Now().Add(2 * time.Second)
	for !cb.isDone() {
		if time.Now().After(deadline) {
			t.Fatal("OnDone was never delivered")
		}
		time.Sleep(10 * time.Millisecond)
	}
	if err := session.Write("x"); !errors.Is(err, errSessionClosed) {
		t.Errorf("Write() after end = %v, want %v", err, errSessionClosed)
	}
}

// Close must release a write that is blocked because the remote side is not reading.
func TestExecSession_CloseUnblocksPendingWrite(t *testing.T) {
	c := newOfflineClient(t)
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				<-ctx.Done()
				return ctx.Err()
			},
		}, nil
	}

	session, err := c.StartExecSession("default", "pod-1", "c", "/bin/sh", true, &mockExecCallback{})
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}

	writeErr := make(chan error, 1)
	go func() { writeErr <- session.Write("pending") }()
	time.Sleep(50 * time.Millisecond)

	if err := session.Close(); err != nil {
		t.Errorf("Close() error = %v", err)
	}
	select {
	case err := <-writeErr:
		if !errors.Is(err, errSessionClosed) {
			t.Errorf("Write() error = %v, want %v", err, errSessionClosed)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("Write() still blocked after Close()")
	}
}

// Resize must reach remotecommand's size queue so the remote PTY lays out for the
// phone's real grid instead of a default size.
func TestExecSession_ResizeFeedsTerminalSizeQueue(t *testing.T) {
	c := newOfflineClient(t)

	gotSize := make(chan *remotecommand.TerminalSize, 1)
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				if options.TerminalSizeQueue == nil {
					gotSize <- nil
					return nil
				}
				gotSize <- options.TerminalSizeQueue.Next()
				<-ctx.Done()
				return nil
			},
		}, nil
	}

	session, err := c.StartExecSession("default", "pod-1", "c", "/bin/sh", true, &mockExecCallback{})
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}
	defer func() { _ = session.Close() }()

	// Only the latest of several quick resizes matters.
	if err := session.Resize(80, 24); err != nil {
		t.Fatalf("Resize() error = %v", err)
	}
	if err := session.Resize(46, 31); err != nil {
		t.Fatalf("Resize() error = %v", err)
	}

	select {
	case size := <-gotSize:
		if size == nil {
			t.Fatal("TTY session has no TerminalSizeQueue")
		}
		if size.Width != 46 || size.Height != 31 {
			t.Errorf("remote size = %dx%d, want 46x31", size.Width, size.Height)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("no size reached the queue")
	}

	if err := session.Resize(0, 10); err == nil {
		t.Error("Resize(0, 10) error = nil, want an error")
	}
	_ = session.Close()
	if err := session.Resize(80, 24); !errors.Is(err, errSessionClosed) {
		t.Errorf("Resize() after Close = %v, want %v", err, errSessionClosed)
	}
}

// Without a TTY there is no window size, and the stream must not be given a queue.
func TestExecSession_NoSizeQueueWithoutTTY(t *testing.T) {
	c := newOfflineClient(t)

	hasQueue := make(chan bool, 1)
	c.executorFactory = func(cfg *rest.Config, method string, u *url.URL) (remotecommand.Executor, error) {
		return &mockExecutor{
			streamFunc: func(ctx context.Context, options remotecommand.StreamOptions) error {
				hasQueue <- options.TerminalSizeQueue != nil
				return nil
			},
		}, nil
	}

	session, err := c.StartExecSession("default", "pod-1", "c", "/bin/sh", false, &mockExecCallback{})
	if err != nil {
		t.Fatalf("StartExecSession() error = %v", err)
	}
	defer func() { _ = session.Close() }()
	if <-hasQueue {
		t.Error("non-TTY session was given a TerminalSizeQueue")
	}
	if err := session.Resize(80, 24); err != nil && !errors.Is(err, errSessionClosed) {
		t.Errorf("Resize() on non-TTY session = %v, want nil", err)
	}
}

// Bytes must arrive unchanged, also where a chunk splits a character or is not UTF-8 at all.
func TestCallbackWriter(t *testing.T) {
	var got []string
	w := callbackWriter(func(data []byte) { got = append(got, string(data)) })

	for _, chunk := range []string{"ok\xe7", "", "\x95\x8c\xff"} {
		if n, err := w.Write([]byte(chunk)); n != len(chunk) || err != nil {
			t.Errorf("Write(%q) = %d, %v", chunk, n, err)
		}
	}
	if want := []string{"ok\xe7", "\x95\x8c\xff"}; !slices.Equal(got, want) {
		t.Errorf("callback received %q, want %q", got, want)
	}
}

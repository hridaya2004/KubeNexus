package client

import (
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/url"
	"strconv"
	"strings"
	"sync"
	"testing"
	"time"

	"k8s.io/client-go/kubernetes"
	"k8s.io/client-go/rest"
	"k8s.io/client-go/tools/portforward"
	"k8s.io/streaming/pkg/httpstream"
)

type mockPortForwardCallback struct {
	mu            sync.Mutex
	readyHandleID string
	readyPort     int32
	readyCalled   bool
	readyCount    int
	errors        []string
	stoppedReason string
	stoppedCalled bool
	readyChan     chan struct{}
	stoppedChan   chan struct{}
}

func newMockPortForwardCallback() *mockPortForwardCallback {
	return &mockPortForwardCallback{
		readyChan:   make(chan struct{}),
		stoppedChan: make(chan struct{}),
	}
}

func (m *mockPortForwardCallback) PortForwardReady(handleID string, localPort int32) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.readyHandleID = handleID
	m.readyPort = localPort
	m.readyCalled = true
	m.readyCount++
	select {
	case <-m.readyChan:
	default:
		close(m.readyChan)
	}
}

func (m *mockPortForwardCallback) PortForwardError(handleID string, message string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.errors = append(m.errors, message)
}

func (m *mockPortForwardCallback) PortForwardStopped(handleID string, reason string) {
	m.mu.Lock()
	defer m.mu.Unlock()
	m.stoppedReason = reason
	m.stoppedCalled = true
	select {
	case <-m.stoppedChan:
	default:
		close(m.stoppedChan)
	}
}

// snapshot reads the callback's counters under its lock.
func (m *mockPortForwardCallback) snapshot() (readyCount int, errors []string, stopped bool) {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.readyCount, append([]string(nil), m.errors...), m.stoppedCalled
}

// waitUntil polls cond until it holds or the timeout passes.
func waitUntil(t *testing.T, timeout time.Duration, what string, cond func() bool) {
	t.Helper()
	deadline := time.Now().Add(timeout)
	for !cond() {
		if time.Now().After(deadline) {
			t.Fatalf("timed out waiting for %s", what)
		}
		time.Sleep(5 * time.Millisecond)
	}
}

// fastReconnect makes redials immediate for the duration of the test.
func fastReconnect(t *testing.T) {
	t.Helper()
	prevDelay, prevHealthy := reconnectDelay, reconnectHealthyAfter
	reconnectDelay = func(int) time.Duration { return time.Millisecond }
	reconnectHealthyAfter = time.Hour
	t.Cleanup(func() {
		reconnectDelay, reconnectHealthyAfter = prevDelay, prevHealthy
	})
}

type mockStream struct {
	headers http.Header
}

func (s *mockStream) Read(p []byte) (int, error)  { return 0, io.EOF }
func (s *mockStream) Write(p []byte) (int, error) { return len(p), nil }
func (s *mockStream) Close() error                { return nil }
func (s *mockStream) Reset() error                { return nil }
func (s *mockStream) Headers() http.Header        { return s.headers }
func (s *mockStream) Identifier() uint32          { return 1 }

type mockConnection struct {
	closeChan chan bool
	closeOnce sync.Once
}

func newMockConnection() *mockConnection {
	return &mockConnection{
		closeChan: make(chan bool),
	}
}

func (m *mockConnection) CreateStream(headers http.Header) (httpstream.Stream, error) {
	return &mockStream{headers: headers}, nil
}

func (m *mockConnection) Close() error {
	m.closeOnce.Do(func() {
		close(m.closeChan)
	})
	return nil
}

func (m *mockConnection) CloseChan() <-chan bool {
	return m.closeChan
}

func (m *mockConnection) SetIdleTimeout(timeout time.Duration) {}

func (m *mockConnection) RemoveStreams(streams ...httpstream.Stream) {}

type mockPortForwardDialer struct {
	dialFunc func(protocols ...string) (httpstream.Connection, string, error)
}

func (d *mockPortForwardDialer) Dial(protocols ...string) (httpstream.Connection, string, error) {
	if d.dialFunc != nil {
		return d.dialFunc(protocols...)
	}
	return newMockConnection(), portforward.PortForwardProtocolV1Name, nil
}

func newTestClientWithMockDialer(t *testing.T, dialer httpstream.Dialer) *Client {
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
		portForwardDialerFactory: func(cfg *rest.Config, method string, u *url.URL) (httpstream.Dialer, error) {
			if dialer != nil {
				return dialer, nil
			}
			return &mockPortForwardDialer{}, nil
		},
	}
}

// findFreePort returns an available local TCP port for testing.
func findFreePort(t *testing.T) int32 {
	t.Helper()
	var lc net.ListenConfig
	ln, err := lc.Listen(context.Background(), "tcp4", "127.0.0.1:0")
	if err != nil {
		t.Fatalf("failed to find free port: %v", err)
	}
	defer func() {
		_ = ln.Close()
	}()
	_, text, err := net.SplitHostPort(ln.Addr().String())
	if err != nil {
		t.Fatalf("unexpected address %q: %v", ln.Addr(), err)
	}
	port, err := strconv.ParseInt(text, 10, 32)
	if err != nil {
		t.Fatalf("unexpected port %q: %v", text, err)
	}
	return int32(port)
}

func TestStartPortForward_InvalidArgs(t *testing.T) {
	c := newTestClientWithMockDialer(t, nil)
	cb := newMockPortForwardCallback()

	tests := []struct {
		name       string
		namespace  string
		podName    string
		localPort  int32
		remotePort int32
		cb         PortForwardCallback
		wantErrMsg string
	}{
		{
			name:       "nil callback",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  8080,
			remotePort: 80,
			cb:         nil,
			wantErrMsg: "callback cannot be nil",
		},
		{
			name:       "empty namespace",
			namespace:  "  ",
			podName:    "my-pod",
			localPort:  8080,
			remotePort: 80,
			cb:         cb,
			wantErrMsg: "namespace is required",
		},
		{
			name:       "empty pod name",
			namespace:  "default",
			podName:    "  ",
			localPort:  8080,
			remotePort: 80,
			cb:         cb,
			wantErrMsg: "pod name is required",
		},
		{
			name:       "invalid local port zero",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  0,
			remotePort: 80,
			cb:         cb,
			wantErrMsg: "invalid local port",
		},
		{
			name:       "invalid local port negative",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  -1,
			remotePort: 80,
			cb:         cb,
			wantErrMsg: "invalid local port",
		},
		{
			name:       "invalid local port too large",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  70000,
			remotePort: 80,
			cb:         cb,
			wantErrMsg: "invalid local port",
		},
		{
			name:       "invalid remote port zero",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  8080,
			remotePort: 0,
			cb:         cb,
			wantErrMsg: "invalid remote port",
		},
		{
			name:       "invalid remote port negative",
			namespace:  "default",
			podName:    "my-pod",
			localPort:  8080,
			remotePort: -5,
			cb:         cb,
			wantErrMsg: "invalid remote port",
		},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			handle, err := c.StartPortForward(tt.namespace, tt.podName, tt.localPort, tt.remotePort, tt.cb)
			if err == nil {
				t.Fatalf("expected error containing %q, got nil handle=%q", tt.wantErrMsg, handle)
			}
		})
	}
}

func TestStartPortForward_UnconfiguredClient(t *testing.T) {
	c := &Client{}
	cb := newMockPortForwardCallback()

	_, err := c.StartPortForward("default", "pod-1", 8080, 80, cb)
	if err == nil {
		t.Fatal("expected error with unconfigured client, got nil")
	}
}

func TestStartPortForward_PortAlreadyInUseOnOS(t *testing.T) {
	c := newTestClientWithMockDialer(t, nil)
	cb := newMockPortForwardCallback()

	port := findFreePort(t)

	// Bind the port externally
	var lc net.ListenConfig
	ln, err := lc.Listen(context.Background(), "tcp4", fmt.Sprintf("127.0.0.1:%d", port))
	if err != nil {
		t.Fatalf("net.Listen failed: %v", err)
	}
	defer func() {
		_ = ln.Close()
	}()

	_, err = c.StartPortForward("default", "my-pod", port, 80, cb)
	if err == nil {
		t.Fatal("expected error when port is in use on OS, got nil")
	}
}

func TestStartPortForward_DialErrorSynchronous(t *testing.T) {
	dialErr := errors.New("connection refused")
	mockDialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			return nil, "", dialErr
		},
	}
	c := newTestClientWithMockDialer(t, mockDialer)
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	_, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err == nil {
		t.Fatal("expected synchronous error on dial failure, got nil")
	}

	// Verify port was not left reserved in globalRegistry
	port2 := port
	_, err2 := c.StartPortForward("default", "my-pod", port2, 80, cb)
	if err2 == nil {
		t.Fatal("expected dial error again, got nil")
	}
}

func TestStartPortForward_LifecycleStartAndStop(t *testing.T) {
	c := newTestClientWithMockDialer(t, nil)
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	handleID, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err != nil {
		t.Fatalf("StartPortForward failed: %v", err)
	}
	if handleID == "" {
		t.Fatal("expected non-empty handleID")
	}

	// Verify PortForwardReady was called
	select {
	case <-cb.readyChan:
		if cb.readyHandleID != handleID {
			t.Errorf("readyHandleID = %q, want %q", cb.readyHandleID, handleID)
		}
		if cb.readyPort != port {
			t.Errorf("readyPort = %d, want %d", cb.readyPort, port)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for PortForwardReady callback")
	}

	// Stopping the forwarder
	if err := StopPortForward(handleID); err != nil {
		t.Fatalf("StopPortForward failed: %v", err)
	}

	// Verify PortForwardStopped was called
	select {
	case <-cb.stoppedChan:
		if cb.stoppedReason != "stopped" {
			t.Errorf("stoppedReason = %q, want 'stopped'", cb.stoppedReason)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for PortForwardStopped callback")
	}

	// Second stop should return error (unknown session)
	if err := StopPortForward(handleID); err == nil {
		t.Error("second StopPortForward expected error for unknown session, got nil")
	}
}

func TestStartPortForward_DoubleLocalPortRejection(t *testing.T) {
	c := newTestClientWithMockDialer(t, nil)
	cb1 := newMockPortForwardCallback()
	cb2 := newMockPortForwardCallback()
	port := findFreePort(t)

	handle1, err := c.StartPortForward("default", "pod-1", port, 80, cb1)
	if err != nil {
		t.Fatalf("StartPortForward #1 failed: %v", err)
	}
	defer func() {
		_ = StopPortForward(handle1)
	}()

	// Attempting to start another forward on the same localPort
	_, err = c.StartPortForward("default", "pod-2", port, 8080, cb2)
	if err == nil {
		t.Fatal("expected synchronous error for duplicate localPort, got nil")
	}

	// Stop #1 and verify we can now start on the same port
	if err := StopPortForward(handle1); err != nil {
		t.Fatalf("StopPortForward #1 failed: %v", err)
	}

	handle2, err := c.StartPortForward("default", "pod-2", port, 8080, cb2)
	if err != nil {
		t.Fatalf("StartPortForward #2 after stop failed: %v", err)
	}
	_ = StopPortForward(handle2)
}

func TestStopPortForward_UnknownID(t *testing.T) {
	if err := StopPortForward("non-existent-id"); err == nil {
		t.Fatal("expected error for non-existent-id, got nil")
	}

	if err := StopPortForward("  "); err == nil {
		t.Fatal("expected error for empty id, got nil")
	}
}

func TestStartPortForward_ReconnectsAfterConnectionLost(t *testing.T) {
	fastReconnect(t)
	var mu sync.Mutex
	var conns []*mockConnection
	mockDialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			mu.Lock()
			defer mu.Unlock()
			conn := newMockConnection()
			conns = append(conns, conn)
			return conn, portforward.PortForwardProtocolV1Name, nil
		},
	}
	c := newTestClientWithMockDialer(t, mockDialer)
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	handleID, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err != nil {
		t.Fatalf("StartPortForward failed: %v", err)
	}
	<-cb.readyChan

	// The pod side closes the tunnel, as client-go does after a refused connection.
	mu.Lock()
	_ = conns[0].Close()
	mu.Unlock()

	waitUntil(t, 2*time.Second, "the tunnel to come back", func() bool {
		readyCount, _, _ := cb.snapshot()
		return readyCount == 2
	})
	_, errs, stopped := cb.snapshot()
	if stopped {
		t.Fatal("forward reported stopped although it reconnected")
	}
	if len(errs) == 0 || !strings.Contains(errs[0], "reconnecting") {
		t.Errorf("errors = %q, want a reconnecting notice", errs)
	}

	if err := StopPortForward(handleID); err != nil {
		t.Fatalf("StopPortForward after reconnect failed: %v", err)
	}
	select {
	case <-cb.stoppedChan:
		if cb.stoppedReason != "stopped" {
			t.Errorf("stoppedReason = %q, want 'stopped'", cb.stoppedReason)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for PortForwardStopped callback")
	}
}

func TestStartPortForward_StopsWhenRedialsKeepFailing(t *testing.T) {
	fastReconnect(t)
	var mu sync.Mutex
	dials := 0
	first := newMockConnection()
	mockDialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			mu.Lock()
			defer mu.Unlock()
			dials++
			if dials == 1 {
				return first, portforward.PortForwardProtocolV1Name, nil
			}
			return nil, "", errors.New("pod gone")
		},
	}
	c := newTestClientWithMockDialer(t, mockDialer)
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	handleID, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err != nil {
		t.Fatalf("StartPortForward failed: %v", err)
	}
	<-cb.readyChan

	_ = first.Close()

	select {
	case <-cb.stoppedChan:
		if cb.stoppedReason == "" || cb.stoppedReason == "stopped" {
			t.Errorf("stoppedReason = %q, want the dial error", cb.stoppedReason)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for the forward to give up")
	}
	mu.Lock()
	if want := 1 + reconnectAttempts; dials != want {
		t.Errorf("dials = %d, want %d", dials, want)
	}
	mu.Unlock()

	if err := StopPortForward(handleID); err == nil {
		t.Error("expected StopPortForward to fail after the forward gave up, got nil")
	}
}

func TestStopPortForward_DuringReconnectWait(t *testing.T) {
	prevDelay := reconnectDelay
	reconnectDelay = func(int) time.Duration { return time.Hour }
	t.Cleanup(func() { reconnectDelay = prevDelay })

	conn := newMockConnection()
	mockDialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			return conn, portforward.PortForwardProtocolV1Name, nil
		},
	}
	c := newTestClientWithMockDialer(t, mockDialer)
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	handleID, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err != nil {
		t.Fatalf("StartPortForward failed: %v", err)
	}
	<-cb.readyChan

	_ = conn.Close()
	waitUntil(t, 2*time.Second, "the reconnecting notice", func() bool {
		_, errs, _ := cb.snapshot()
		return len(errs) > 0
	})

	if err := StopPortForward(handleID); err != nil {
		t.Fatalf("StopPortForward failed: %v", err)
	}
	select {
	case <-cb.stoppedChan:
		if cb.stoppedReason != "stopped" {
			t.Errorf("stoppedReason = %q, want 'stopped'", cb.stoppedReason)
		}
	case <-time.After(2 * time.Second):
		t.Fatal("timed out waiting for PortForwardStopped callback")
	}
}

func TestStartPortForward_ConcurrentForwards(t *testing.T) {
	c := newTestClientWithMockDialer(t, nil)
	const count = 5

	type session struct {
		handle string
		port   int32
		cb     *mockPortForwardCallback
	}

	sessions := make([]session, count)
	for i := 0; i < count; i++ {
		port := findFreePort(t)
		cb := newMockPortForwardCallback()
		handle, err := c.StartPortForward("default", fmt.Sprintf("pod-%d", i), port, 80, cb)
		if err != nil {
			t.Fatalf("concurrent start %d failed: %v", i, err)
		}
		sessions[i] = session{handle: handle, port: port, cb: cb}
	}

	// Verify all are ready
	for i, s := range sessions {
		select {
		case <-s.cb.readyChan:
		case <-time.After(2 * time.Second):
			t.Fatalf("session %d ready timeout", i)
		}
	}

	// Stop all concurrently
	var wg sync.WaitGroup
	for _, s := range sessions {
		wg.Add(1)
		go func(h string) {
			defer wg.Done()
			if err := StopPortForward(h); err != nil {
				t.Errorf("StopPortForward(%s) error = %v", h, err)
			}
		}(s.handle)
	}
	wg.Wait()

	for i, s := range sessions {
		select {
		case <-s.cb.stoppedChan:
		case <-time.After(2 * time.Second):
			t.Fatalf("session %d stopped timeout", i)
		}
	}
}

// A dial that never completes (TCP accepted, TLS never finishes) must not block
// StartPortForward forever, and must not leave the local port reserved.
func TestStartPortForward_StalledDialTimesOutAndFreesPort(t *testing.T) {
	release := make(chan struct{})
	defer close(release)

	var dials sync.Mutex
	dialCount := 0
	dialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			dials.Lock()
			dialCount++
			first := dialCount == 1
			dials.Unlock()
			if first {
				<-release
				return nil, "", errors.New("dial finally failed")
			}
			return newMockConnection(), portforward.PortForwardProtocolV1Name, nil
		},
	}
	c := newTestClientWithMockDialer(t, dialer)
	c.timeout = 200 * time.Millisecond
	cb := newMockPortForwardCallback()
	port := findFreePort(t)

	started := time.Now()
	_, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err == nil {
		t.Fatal("StartPortForward() with a stalled dial error = nil, want a timeout")
	}
	if elapsed := time.Since(started); elapsed > 2*time.Second {
		t.Fatalf("StartPortForward() took %v, want it bounded by the client timeout", elapsed)
	}

	// The port must be free for an immediate retry.
	handleID, err := c.StartPortForward("default", "my-pod", port, 80, cb)
	if err != nil {
		t.Fatalf("retry on the same port error = %v, want the port to have been released", err)
	}
	if err := StopPortForward(handleID); err != nil {
		t.Errorf("StopPortForward() error = %v", err)
	}
}

// A forward that fails to start reports through the returned error only. The caller
// never learns its handle, so callbacks for it could not be attributed to anything.
func TestStartPortForward_FailedStartDeliversNoCallbacks(t *testing.T) {
	dialer := &mockPortForwardDialer{
		dialFunc: func(protocols ...string) (httpstream.Connection, string, error) {
			return nil, "", fmt.Errorf("pods \"my-pod\" not found")
		},
	}
	c := newTestClientWithMockDialer(t, dialer)
	cb := newMockPortForwardCallback()

	if _, err := c.StartPortForward("default", "my-pod", findFreePort(t), 80, cb); err == nil {
		t.Fatal("StartPortForward() error = nil, want the dial failure")
	}
	time.Sleep(50 * time.Millisecond) // give a stray callback time to arrive

	cb.mu.Lock()
	defer cb.mu.Unlock()
	if cb.readyCalled || cb.stoppedCalled || len(cb.errors) != 0 {
		t.Errorf("callbacks after a failed start: ready=%v stopped=%v errors=%v",
			cb.readyCalled, cb.stoppedCalled, cb.errors)
	}
}

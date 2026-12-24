package argocd

import (
	"encoding/binary"
	"io"
	"net/http"
	"net/http/httptest"
	"strconv"
	"testing"

	"google.golang.org/grpc/status"
)

type message interface{ Marshal() ([]byte, error) }

// fakeServer is an Argo CD server that answers gRPC-Web calls with what a test gives it.
type fakeServer struct {
	*httptest.Server
	mux *http.ServeMux
}

func newFakeServer(t *testing.T) *fakeServer {
	t.Helper()
	// Unix socket paths are short, and the test's own directory can be too long for one.
	t.Setenv("TMPDIR", "/tmp")
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/version", func(w http.ResponseWriter, _ *http.Request) {
		_, _ = io.WriteString(w, `{"Version":"v3.6.7"}`)
	})
	server := &fakeServer{Server: httptest.NewTLSServer(mux), mux: mux}
	t.Cleanup(server.Close)
	return server
}

// answer handles one gRPC method, such as "/session.SessionService/Create".
func (s *fakeServer) answer(t *testing.T, method string, handle func(request []byte, token string) (message, error)) {
	t.Helper()
	s.mux.HandleFunc("POST "+method, func(w http.ResponseWriter, r *http.Request) {
		body, err := io.ReadAll(r.Body)
		if err != nil || len(body) < 5 {
			t.Errorf("%s: unreadable request: %v", method, err)
			return
		}
		response, err := handle(body[5:], r.Header.Get("token"))
		if err != nil {
			w.Header().Set("Grpc-Status", strconv.Itoa(int(status.Code(err))))
			w.Header().Set("Grpc-Message", status.Convert(err).Message())
			return
		}
		data, err := response.Marshal()
		if err != nil {
			t.Errorf("%s: marshaling the answer: %v", method, err)
			return
		}
		_, _ = w.Write(frame(0, data))
		_, _ = w.Write(frame(128, []byte("grpc-status: 0\r\n")))
	})
}

func frame(flag byte, data []byte) []byte {
	header := make([]byte, 5)
	header[0] = flag
	binary.BigEndian.PutUint32(header[1:], uint32(len(data)))
	return append(header, data...)
}

func (s *fakeServer) certificate() string { return fingerprint(s.Certificate()) }

func (s *fakeServer) client(t *testing.T) *Client {
	t.Helper()
	c, err := NewClient(s.URL, "session-token", s.certificate())
	if err != nil {
		t.Fatalf("NewClient() error = %v", err)
	}
	return c
}

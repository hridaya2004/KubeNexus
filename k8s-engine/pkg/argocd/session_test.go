package argocd

import (
	"io"
	"net/http"
	"strings"
	"testing"

	sessionpkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/session"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

func TestLogin_ReturnsTheSessionToken(t *testing.T) {
	server := newFakeServer(t)
	server.answer(t, "/session.SessionService/Create", func(data []byte, _ string) (message, error) {
		var request sessionpkg.SessionCreateRequest
		if err := request.Unmarshal(data); err != nil {
			return nil, err
		}
		if request.Username != "admin" || request.Password != "s3cret" {
			return nil, status.Error(codes.Unauthenticated, "Invalid username or password")
		}
		return &sessionpkg.SessionResponse{Token: "fresh-token"}, nil
	})

	token, err := Login(server.URL, "admin", "s3cret", server.certificate())
	if err != nil || token != "fresh-token" {
		t.Fatalf("Login() = %q, %v", token, err)
	}

	_, err = Login(server.URL, "admin", "wrong", server.certificate())
	if got := ErrorReason(err); got != "Unauthorized" {
		t.Errorf("ErrorReason() = %q, want Unauthorized", got)
	}
	if err == nil || err.Error() != "Invalid username or password" {
		t.Errorf("Login() error = %v, want the server's own words", err)
	}
}

func TestLogin_RefusesACertificateNobodyTrusts(t *testing.T) {
	server := newFakeServer(t)

	if _, err := Login(server.URL, "admin", "s3cret", ""); err == nil || !strings.Contains(err.Error(), "certificate") {
		t.Errorf("Login() error = %v, want a certificate error", err)
	}
}

func TestNewClient_RefusesAddressesItMustNotUse(t *testing.T) {
	for _, address := range []string{"http://argocd.example.com", "", "https://", "ftp://argocd.example.com"} {
		if _, err := NewClient(address, "", ""); err == nil {
			t.Errorf("NewClient(%q) expected an error", address)
		}
	}
	c, err := NewClient(" argocd.example.com:8443/argo/ ", "", "")
	if err != nil {
		t.Fatalf("NewClient() error = %v", err)
	}
	if got := c.base.String(); got != "https://argocd.example.com:8443/argo" {
		t.Errorf("base = %q", got)
	}
}

// A login page read as gRPC-Web would be taken for a message of hundreds of megabytes.
func TestUsername_RefusesALoginProxy(t *testing.T) {
	server := newFakeServer(t)
	server.Config.Handler = http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		_, _ = io.WriteString(w, "<!DOCTYPE html><title>Sign in</title>")
	})

	if _, err := server.client(t).Username(); err == nil || !strings.Contains(err.Error(), "login proxy") {
		t.Errorf("Username() error = %v, want one about a login proxy", err)
	}
}

func TestUsername_FailsWhenTheTokenIsNotAccepted(t *testing.T) {
	server := newFakeServer(t)
	server.answer(t, "/session.SessionService/GetUserInfo", func(_ []byte, token string) (message, error) {
		return &sessionpkg.GetUserInfoResponse{LoggedIn: token == "session-token", Username: "admin"}, nil
	})

	if name, err := server.client(t).Username(); err != nil || name != "admin" {
		t.Errorf("Username() = %q, %v", name, err)
	}
	stale, err := NewClient(server.URL, "stale", server.certificate())
	if err != nil {
		t.Fatal(err)
	}
	if _, err := stale.Username(); ErrorReason(err) != "Unauthorized" {
		t.Errorf("Username() error = %v, want Unauthorized", err)
	}
}

func TestAccountJSON_DescribesTheServerAndTheUser(t *testing.T) {
	server := newFakeServer(t)
	server.answer(t, "/session.SessionService/GetUserInfo", func([]byte, string) (message, error) {
		return &sessionpkg.GetUserInfoResponse{LoggedIn: true, Iss: "https://id.example.com", Groups: []string{"ops"}}, nil
	})

	got, err := server.client(t).AccountJSON()
	if want := `{"version":"v3.6.7","issuer":"https://id.example.com","groups":["ops"]}`; err != nil || got != want {
		t.Errorf("AccountJSON() = %s, %v, want %s", got, err, want)
	}
}

func TestLogout_RevokesTheToken(t *testing.T) {
	server := newFakeServer(t)
	var revoked string
	server.mux.HandleFunc("POST /auth/logout", func(w http.ResponseWriter, r *http.Request) {
		if cookie, err := r.Cookie("argocd.token"); err == nil {
			revoked = cookie.Value
		}
		http.Redirect(w, r, "/login", http.StatusSeeOther)
	})

	if err := server.client(t).Logout(); err != nil {
		t.Fatalf("Logout() error = %v", err)
	}
	if revoked != "session-token" {
		t.Errorf("revoked %q, want the session's token", revoked)
	}
}

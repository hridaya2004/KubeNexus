package argocd

import (
	"io"
	"net/http"
	"net/http/httptest"
	"net/url"
	"testing"

	"golang.org/x/oauth2"
)

func startTestSSO(t *testing.T) *SSOLogin {
	t.Helper()
	provider := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.FormValue("code") != "good" || r.FormValue("code_verifier") == "" {
			http.Error(w, "bad code", http.StatusBadRequest)
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_, _ = io.WriteString(w, `{"access_token":"access","token_type":"Bearer","id_token":"identity"}`)
	}))
	t.Cleanup(provider.Close)
	login, err := listenForSSO(&oauth2.Config{
		ClientID:    "argocd",
		RedirectURL: ssoRedirectURL,
		Endpoint:    oauth2.Endpoint{AuthURL: provider.URL + "/authorize", TokenURL: provider.URL + "/token"},
	}, provider.Client(), nil)
	if err != nil {
		t.Fatalf("listenForSSO() error = %v", err)
	}
	t.Cleanup(login.Cancel)
	return login
}

func callback(t *testing.T, state, code string) int {
	t.Helper()
	query := url.Values{"state": {state}, "code": {code}}
	address := "http://" + ssoListenAddress + "/auth/callback?" + query.Encode()
	request, err := http.NewRequestWithContext(t.Context(), http.MethodGet, address, nil)
	if err != nil {
		t.Fatalf("callback: %v", err)
	}
	response, err := http.DefaultClient.Do(request)
	if err != nil {
		t.Fatalf("callback: %v", err)
	}
	defer closeQuietly(response.Body)
	return response.StatusCode
}

func TestSSOLogin_ReturnsTheIDTokenDespiteAStrangersRequest(t *testing.T) {
	login := startTestSSO(t)
	page, err := url.Parse(login.URL())
	if err != nil {
		t.Fatal(err)
	}
	state := page.Query().Get("state")
	if state == "" || page.Query().Get("code_challenge_method") != "S256" {
		t.Errorf("URL() = %q lacks a state or a PKCE challenge", page)
	}

	if got := callback(t, "forged", "good"); got != http.StatusBadRequest {
		t.Errorf("a forged callback got HTTP %d", got)
	}
	if got := callback(t, state, "good"); got != http.StatusOK {
		t.Errorf("the callback got HTTP %d", got)
	}
	if err := login.AwaitAnswer(); err != nil {
		t.Fatalf("AwaitAnswer() error = %v", err)
	}
	login.Cancel()
	if token, err := login.Token(); err != nil || token != "identity" {
		t.Errorf("Token() = %q, %v", token, err)
	}
}

func TestSSOLogin_CancelEndsTheWaitAndFreesThePort(t *testing.T) {
	login := startTestSSO(t)

	login.Cancel()

	if err := login.AwaitAnswer(); err == nil {
		t.Error("AwaitAnswer() succeeded, want an error")
	}
	// Fails to listen if the port is still taken.
	startTestSSO(t)
}

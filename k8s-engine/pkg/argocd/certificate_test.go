package argocd

import (
	"crypto/tls"
	"crypto/x509"
	"strings"
	"testing"

	sessionpkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/session"
)

func TestReadSignInOptions_AsksAboutACertificateNobodyTrusts(t *testing.T) {
	server := newFakeServer(t)

	for _, trusted := range []string{"", "AB:CD"} {
		options, err := ReadSignInOptions(server.URL, trusted)
		if err != nil || *options != (SignInOptions{UntrustedCertificate: server.certificate()}) {
			t.Errorf("ReadSignInOptions(%q) = %+v, %v", trusted, options, err)
		}
	}
}

// Every way to the server has to refuse a changed certificate before the token is sent.
func TestClient_SendsNothingToAServerWithAnotherCertificate(t *testing.T) {
	server := newFakeServer(t)
	reached := false
	server.answer(t, "/session.SessionService/GetUserInfo", func([]byte, string) (message, error) {
		reached = true
		return &sessionpkg.GetUserInfoResponse{LoggedIn: true}, nil
	})
	c, err := NewClient(server.URL, "session-token", "AB:CD")
	if err != nil {
		t.Fatal(err)
	}
	ctx, cancel := requestContext()
	defer cancel()

	if _, err := c.userInfo(ctx); err == nil || !strings.Contains(err.Error(), "not the one you trusted") {
		t.Errorf("userInfo() error = %v, want one about the certificate", err)
	}
	if err := c.revokeToken(ctx); err == nil || !strings.Contains(err.Error(), "not the one you trusted") {
		t.Errorf("revokeToken() error = %v, want one about the certificate", err)
	}
	if reached {
		t.Error("the token was sent")
	}
}

func TestVerify_HoldsOtherHostsToTheUsualChecks(t *testing.T) {
	server := newFakeServer(t)
	state := tls.ConnectionState{ServerName: "example.com", PeerCertificates: []*x509.Certificate{server.Certificate()}}

	if err := verify(state, "AB:CD"); err == nil {
		t.Error("verify() accepted a certificate no authority signed")
	}
	if err := verify(state, server.certificate()); err != nil {
		t.Errorf("verify() error = %v for the trusted certificate", err)
	}
}

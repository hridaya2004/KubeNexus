package argocd

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/http"
	"net/url"
	"slices"
	"sync"
	"time"

	settingspkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/settings"
	oidcutil "github.com/argoproj/argo-cd/v3/util/oidc"
	"github.com/argoproj/argo-cd/v3/util/rand"
	"github.com/coreos/go-oidc/v3/oidc"
	"golang.org/x/oauth2"
)

const (
	// The address the argocd CLI receives sign-ins at. Identity providers accept only the ones
	// they were told of, so any other would need changes on every server.
	ssoListenAddress = "127.0.0.1:8085"
	ssoRedirectURL   = "http://localhost:8085/auth/callback"

	ssoTimeout      = 5 * time.Minute
	ssoStateLength  = 32
	ssoFarewell     = "Go back to KubeNexus to finish signing in."
	ssoHeaderExpiry = 10 * time.Second
)

// SSOLogin is one sign-in through the server's identity provider, which happens in a browser.
type SSOLogin struct {
	url      string
	oauth    *oauth2.Config
	client   *http.Client
	verifier string
	state    string
	server   *http.Server
	listener net.Listener
	finish   context.CancelFunc
	done     <-chan struct{}

	once sync.Once
	code string
	err  error
}

// StartSSOLogin prepares a sign-in and listens for its answer. Open URL in a browser,
// AwaitAnswer, then ask for the Token. Always end with AwaitAnswer or Cancel, which free the port.
func StartSSOLogin(serverURL, trustedCertificate string) (*SSOLogin, error) {
	c, err := NewClient(serverURL, "", trustedCertificate)
	if err != nil {
		return nil, err
	}
	ctx, cancel := requestContext()
	defer cancel()
	if err := c.checkServer(ctx); err != nil {
		return nil, err
	}
	httpClient, err := c.redirectingHTTPClient()
	if err != nil {
		return nil, err
	}
	settings, err := c.settings(ctx)
	if err != nil {
		return nil, err
	}
	config, provider, err := c.api.OIDCConfig(oidc.ClientContext(ctx, httpClient), settings)
	if err != nil {
		return nil, fmt.Errorf("reading the single sign-on settings: %w", err)
	}
	discovered, err := oidcutil.ParseConfig(provider)
	if err != nil {
		return nil, fmt.Errorf("reading the identity provider's settings: %w", err)
	}
	if oidcutil.InferGrantType(discovered) != oidcutil.GrantTypeAuthorizationCode {
		return nil, errors.New("the identity provider does not support the authorization code flow")
	}

	config.RedirectURL = ssoRedirectURL
	// shortcut: a sign-in lasts as long as its ID token; ask for offline access and keep the
	// refresh token once signing in again becomes a nuisance.
	config.Scopes = slices.DeleteFunc(config.Scopes, func(scope string) bool { return scope == oidc.ScopeOfflineAccess })
	options := []oauth2.AuthCodeOption{}
	if claims := settings.GetOIDCConfig().GetIDTokenClaims(); claims != nil {
		options = oidcutil.AppendClaimsAuthenticationRequestParameter(options, claims)
	}
	if connector := settings.GetDexConfig().GetDexAuthConnectorID(); connector != "" {
		options = append(options, oauth2.SetAuthURLParam("connector_id", connector))
	}
	return listenForSSO(config, httpClient, options)
}

func (c *Client) settings(ctx context.Context) (*settingspkg.Settings, error) {
	conn, client, err := c.api.NewSettingsClientWithContext(ctx)
	if err != nil {
		return nil, fmt.Errorf("connecting to %s: %w", c.base.Host, err)
	}
	defer closeQuietly(conn)
	settings, err := client.Get(ctx, &settingspkg.SettingsQuery{})
	return settings, readable(err)
}

func listenForSSO(config *oauth2.Config, httpClient *http.Client, options []oauth2.AuthCodeOption) (*SSOLogin, error) {
	state, err := rand.String(ssoStateLength)
	if err != nil {
		return nil, fmt.Errorf("creating the sign-in state: %w", err)
	}
	ctx, finish := context.WithTimeout(context.Background(), ssoTimeout)
	listener, err := (&net.ListenConfig{}).Listen(ctx, "tcp", ssoListenAddress)
	if err != nil {
		finish()
		return nil, fmt.Errorf("listening for the sign-in: %w", err)
	}

	verifier := oauth2.GenerateVerifier()
	login := &SSOLogin{
		url:      config.AuthCodeURL(state, append(options, oauth2.S256ChallengeOption(verifier))...),
		oauth:    config,
		client:   httpClient,
		verifier: verifier,
		state:    state,
		listener: listener,
		finish:   finish,
		done:     ctx.Done(),
		err:      errors.New("the sign-in was not completed"),
	}
	mux := http.NewServeMux()
	mux.HandleFunc("GET /auth/callback", login.handleCallback)
	login.server = &http.Server{
		Handler:           mux,
		ReadHeaderTimeout: ssoHeaderExpiry,
	}
	go func() { _ = login.server.Serve(listener) }()
	return login, nil
}

// URL is the page to open in a browser.
func (l *SSOLogin) URL() string { return l.url }

// AwaitAnswer returns once the user is done in the browser. It fails when they do not sign in within
// five minutes, or when Cancel is called.
func (l *SSOLogin) AwaitAnswer() error {
	<-l.done
	ctx, cancel := context.WithTimeout(context.Background(), time.Second)
	defer cancel()
	// Lets the browser finish reading the last page; nothing is lost if it does not.
	_ = l.server.Shutdown(ctx)
	// Waits for a callback that is still being answered, and refuses any later one.
	l.once.Do(func() {})
	return l.err
}

// Cancel gives up on the sign-in. It is safe to call more than once and after AwaitAnswer.
func (l *SSOLogin) Cancel() {
	l.finish()
	_ = l.server.Close()
	// The server does not know its listener yet if it has only just been started.
	_ = l.listener.Close()
}

func (l *SSOLogin) handleCallback(w http.ResponseWriter, r *http.Request) {
	// Any page on the device can call this address, so a stranger's request must not end the sign-in.
	if r.URL.Query().Get("state") != l.state {
		http.Error(w, "This sign-in is not the one KubeNexus started.", http.StatusBadRequest)
		return
	}
	l.once.Do(func() {
		l.code, l.err = readCode(r.URL.Query())
		message := ssoFarewell
		if l.err != nil {
			w.WriteHeader(http.StatusBadRequest)
			message = "The sign-in failed. Go back to KubeNexus to see why."
		}
		_, _ = fmt.Fprintln(w, message)
		l.finish()
	})
}

func readCode(query url.Values) (string, error) {
	if refusal := query.Get("error"); refusal != "" {
		return "", fmt.Errorf("the identity provider refused: %s %s", refusal, query.Get("error_description"))
	}
	return query.Get("code"), nil
}

// Token finishes the sign-in once AwaitAnswer has succeeded. It is a step of its own because Android
// gives an app no network while the browser is in front of it.
func (l *SSOLogin) Token() (string, error) {
	ctx, cancel := requestContext()
	defer cancel()
	// The client trusts what the user chose to trust.
	token, err := l.oauth.Exchange(oidc.ClientContext(ctx, l.client), l.code, oauth2.VerifierOption(l.verifier))
	if err != nil {
		return "", fmt.Errorf("finishing the sign-in: %w", err)
	}
	// Argo CD identifies its users by the ID token, not the access token.
	idToken, ok := token.Extra("id_token").(string)
	if !ok {
		return "", errors.New("the identity provider sent no ID token")
	}
	return idToken, nil
}

package argocd

import (
	"context"
	"fmt"
	"net/http"
	"strings"

	"github.com/argoproj/argo-cd/v3/common"
	sessionpkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/session"
	httputil "github.com/argoproj/argo-cd/v3/util/http"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

// Login exchanges a local account's password for a session token.
func Login(serverURL, username, password, trustedCertificate string) (string, error) {
	c, err := NewClient(serverURL, "", trustedCertificate)
	if err != nil {
		return "", err
	}
	ctx, cancel := requestContext()
	defer cancel()
	if err := c.checkServer(ctx); err != nil {
		return "", err
	}

	conn, sessions, err := c.api.NewSessionClientWithContext(ctx)
	if err != nil {
		return "", fmt.Errorf("connecting to %s: %w", c.base.Host, err)
	}
	defer closeQuietly(conn)
	session, err := sessions.Create(ctx, &sessionpkg.SessionCreateRequest{Username: username, Password: password})
	if err != nil {
		return "", readable(err)
	}
	return session.Token, nil
}

// Username names the user the token belongs to, and fails when the server does not accept it.
func (c *Client) Username() (string, error) {
	ctx, cancel := requestContext()
	defer cancel()
	if err := c.checkServer(ctx); err != nil {
		return "", err
	}
	user, err := c.userInfo(ctx)
	if err != nil {
		return "", err
	}
	return user.Username, nil
}

// AccountJSON describes the server and the user the token belongs to: its version, the user's
// groups, and who vouched for them, which is "argocd" for a local account.
func (c *Client) AccountJSON() (string, error) {
	ctx, cancel := requestContext()
	defer cancel()
	version, err := c.serverVersion(ctx)
	if err != nil {
		return "", err
	}
	user, err := c.userInfo(ctx)
	if err != nil {
		return "", err
	}
	return toJSON(struct {
		Version string   `json:"version"`
		Issuer  string   `json:"issuer"`
		Groups  []string `json:"groups"`
	}{version, user.Iss, user.Groups})
}

func (c *Client) userInfo(ctx context.Context) (*sessionpkg.GetUserInfoResponse, error) {
	conn, sessions, err := c.api.NewSessionClientWithContext(ctx)
	if err != nil {
		return nil, fmt.Errorf("connecting to %s: %w", c.base.Host, err)
	}
	defer closeQuietly(conn)
	user, err := sessions.GetUserInfo(ctx, &sessionpkg.GetUserInfoRequest{})
	if err != nil {
		return nil, readable(err)
	}
	if !user.LoggedIn {
		return nil, readable(status.Error(codes.Unauthenticated, "the server did not accept this sign-in"))
	}
	return user, nil
}

// Logout has the server revoke the token, as the argocd CLI does.
func (c *Client) Logout() error {
	ctx, cancel := requestContext()
	defer cancel()
	return c.revokeToken(ctx)
}

func (c *Client) revokeToken(ctx context.Context) error {
	httpClient, err := c.httpClient()
	if err != nil {
		return err
	}
	request, err := http.NewRequestWithContext(ctx, http.MethodPost, c.base.JoinPath(common.LogoutEndpoint).String(), http.NoBody)
	if err != nil {
		return fmt.Errorf("creating logout request: %w", err)
	}
	// A token with many groups does not fit in one cookie, so it is split the way the server joins it.
	cookies, err := httputil.MakeCookieMetadata(common.AuthCookieName, c.token)
	if err != nil {
		return fmt.Errorf("sending the token: %w", err)
	}
	request.Header.Set("Cookie", strings.Join(cookies, "; "))
	response, err := httpClient.Do(request)
	if err != nil {
		return fmt.Errorf("reaching %s: %w", c.base.Host, err)
	}
	defer closeQuietly(response.Body)
	if response.StatusCode != http.StatusOK && response.StatusCode != http.StatusSeeOther {
		return fmt.Errorf("revoking the token: HTTP %d", response.StatusCode)
	}
	return nil
}

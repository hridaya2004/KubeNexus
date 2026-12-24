// Package argocd signs in to an Argo CD server and works with its applications, over the same
// API client the argocd CLI uses. Like package client, it is shaped for Android bindings:
// anything richer than a string or a number crosses as JSON.
package argocd

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"strings"
	"time"

	"github.com/argoproj/argo-cd/v3/pkg/apiclient"
)

const (
	requestTimeout = 30 * time.Second
	userAgent      = "KubeNexus-Android"
	// maxProbeBytes is far more than the version document needs.
	maxProbeBytes = 64 << 10
)

// Client talks to one Argo CD server, as one user once it has their token.
type Client struct {
	api   apiclient.Client
	base  *url.URL
	token string
	// trusted is the fingerprint of the certificate the user accepted, or empty.
	trusted string
}

// SetTempDir tells the API client where it may create its sockets. Android has no temporary
// directory an app can write to, so this must be called before anything else.
func SetTempDir(dir string) error {
	return os.Setenv("TMPDIR", dir)
}

// NewClient creates a client for the server at serverURL, which must use https. The token may
// be empty until the user has signed in. A certificate no authority signed is refused unless
// trustedCertificate is its fingerprint, see SignInOptions.
func NewClient(serverURL, token, trustedCertificate string) (*Client, error) {
	base, err := parseServerURL(serverURL)
	if err != nil {
		return nil, err
	}
	api, err := apiclient.NewClient(&apiclient.ClientOptions{
		ServerAddr: base.Host,
		AuthToken:  token,
		UserAgent:  userAgent,
		// Plain gRPC needs HTTP/2 all the way, which tunnels and ingresses often lack.
		GRPCWeb:         true,
		GRPCWebRootPath: base.Path,
	})
	if err != nil {
		return nil, fmt.Errorf("creating Argo CD client: %w", err)
	}
	if trustedCertificate != "" {
		if err := trustInCalls(api, trustedCertificate); err != nil {
			return nil, err
		}
	}
	return &Client{api: api, base: base, token: token, trusted: trustedCertificate}, nil
}

// parseServerURL reads the address as a user types it, with or without a scheme.
//
// Plain http is refused because Android's network security config does not govern Go's
// sockets, so this check is what keeps the password and the token on TLS.
func parseServerURL(serverURL string) (*url.URL, error) {
	raw := strings.TrimSpace(serverURL)
	if !strings.Contains(raw, "://") {
		raw = "https://" + raw
	}
	parsed, err := url.Parse(raw)
	if err != nil || parsed.Hostname() == "" {
		return nil, errors.New("enter the address of an Argo CD server, such as argocd.example.com")
	}
	if !strings.EqualFold(parsed.Scheme, "https") {
		return nil, errors.New("KubeNexus only connects to Argo CD over https")
	}
	return &url.URL{Scheme: "https", Host: parsed.Host, Path: strings.TrimRight(parsed.Path, "/")}, nil
}

// checkServer makes sure that Argo CD itself answers.
//
// A login proxy in front of it answers with a page instead, which the gRPC-Web client would
// misread as the length of a very large message.
func (c *Client) checkServer(ctx context.Context) error {
	_, err := c.serverVersion(ctx)
	return err
}

func (c *Client) serverVersion(ctx context.Context) (string, error) {
	httpClient, err := c.httpClient()
	if err != nil {
		return "", err
	}
	request, err := http.NewRequestWithContext(ctx, http.MethodGet, c.base.JoinPath("api/version").String(), http.NoBody)
	if err != nil {
		return "", fmt.Errorf("creating version request: %w", err)
	}
	response, err := httpClient.Do(request)
	if err != nil {
		return "", fmt.Errorf("reaching %s: %w", c.base.Host, err)
	}
	defer closeQuietly(response.Body)

	var version struct{ Version string }
	err = json.NewDecoder(io.LimitReader(response.Body, maxProbeBytes)).Decode(&version)
	if err != nil || version.Version == "" {
		return "", fmt.Errorf("%s did not answer as an Argo CD server (HTTP %d); it may be behind a login proxy",
			c.base.Host, response.StatusCode)
	}
	return version.Version, nil
}

// httpClient is for the few endpoints outside the gRPC API. It never follows a redirect, which
// would only lead to a login page.
func (c *Client) httpClient() (*http.Client, error) {
	httpClient, err := c.redirectingHTTPClient()
	if err != nil {
		return nil, err
	}
	httpClient.CheckRedirect = func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }
	return httpClient, nil
}

func (c *Client) redirectingHTTPClient() (*http.Client, error) {
	httpClient, err := c.api.HTTPClient()
	if err != nil {
		return nil, fmt.Errorf("creating http client: %w", err)
	}
	if c.trusted != "" {
		if err := trust(httpClient.Transport, c.trusted); err != nil {
			return nil, err
		}
	}
	return httpClient, nil
}

func requestContext() (context.Context, context.CancelFunc) {
	return context.WithTimeout(context.Background(), requestTimeout)
}

func toJSON(value any) (string, error) {
	data, err := json.Marshal(value)
	if err != nil {
		return "", fmt.Errorf("marshaling %T: %w", value, err)
	}
	return string(data), nil
}

// closeQuietly closes what has only been read from, where a failure loses nothing.
func closeQuietly(closer io.Closer) {
	_ = closer.Close()
}

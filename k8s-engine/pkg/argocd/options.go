package argocd

import (
	settingspkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/settings"
)

// SignInOptions says which sign-ins a server offers, as its own login page would.
type SignInOptions struct {
	// UntrustedCertificate is the fingerprint of the server's certificate when it is neither signed
	// by a known authority nor the trusted one. The server was then asked nothing.
	UntrustedCertificate string
	// SSOLabel is the text of the single sign-on button, or empty when the server has none.
	SSOLabel string
	// SSOForWebOnly is whether the server names no client of its identity provider for programs, so
	// that the one of its web page has to do. That one may refuse them.
	SSOForWebOnly bool
	// Password is whether local accounts may sign in.
	Password bool
}

// ReadSignInOptions asks the server how users may sign in to it, which needs no token.
func ReadSignInOptions(serverURL, trustedCertificate string) (*SignInOptions, error) {
	c, err := NewClient(serverURL, "", trustedCertificate)
	if err != nil {
		return nil, err
	}
	ctx, cancel := requestContext()
	defer cancel()
	if err := c.checkServer(ctx); err != nil {
		if untrusted := untrustedCertificate(err); untrusted != "" {
			return &SignInOptions{UntrustedCertificate: untrusted}, nil
		}
		return nil, err
	}
	settings, err := c.settings(ctx)
	if err != nil {
		return nil, err
	}
	return &SignInOptions{
		SSOLabel:      ssoLabel(settings),
		SSOForWebOnly: settings.OIDCConfig != nil && settings.OIDCConfig.CLIClientID == "",
		Password:      !settings.UserLoginsDisabled,
	}, nil
}

// ssoLabel follows the order of Argo CD's login page.
func ssoLabel(settings *settingspkg.Settings) string {
	connectors := settings.GetDexConfig().GetConnectors()
	if settings.OIDCConfig == nil && len(connectors) == 0 {
		return ""
	}
	if settings.UiLoginButtonText != "" {
		return settings.UiLoginButtonText
	}
	if name := settings.GetOIDCConfig().GetName(); name != "" {
		return "Log in via " + name
	}
	if settings.OIDCConfig == nil {
		for _, connector := range connectors {
			if len(connectors) == 1 || connector.ID == settings.DexConfig.DexAuthConnectorID {
				return "Log in via " + connector.Name
			}
		}
	}
	return "Log in via SSO"
}

package argocd

import (
	"testing"

	settingspkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/settings"
)

func TestReadSignInOptions_OffersWhatTheLoginPageDoes(t *testing.T) {
	github := &settingspkg.Connector{Name: "GitHub", ID: "github"}
	authentik := &settingspkg.Connector{Name: "authentik", ID: "authentik"}
	oidc := &settingspkg.OIDCConfig{Name: "Pocket ID"}
	for name, test := range map[string]struct {
		settings settingspkg.Settings
		want     SignInOptions
	}{
		"local accounts only": {settingspkg.Settings{}, SignInOptions{Password: true}},
		"dex without connectors": {
			settingspkg.Settings{DexConfig: &settingspkg.DexConfig{}}, SignInOptions{Password: true},
		},
		"oidc": {settingspkg.Settings{OIDCConfig: oidc}, SignInOptions{SSOLabel: "Log in via Pocket ID", SSOForWebOnly: true, Password: true}},
		"sso only": {
			settingspkg.Settings{OIDCConfig: oidc, UserLoginsDisabled: true},
			SignInOptions{SSOLabel: "Log in via Pocket ID", SSOForWebOnly: true, Password: false},
		},
		"a client for programs": {
			settingspkg.Settings{OIDCConfig: &settingspkg.OIDCConfig{Name: "Pocket ID", CLIClientID: "cli"}},
			SignInOptions{SSOLabel: "Log in via Pocket ID", Password: true},
		},
		"own button text": {
			settingspkg.Settings{OIDCConfig: oidc, UiLoginButtonText: "Staff"}, SignInOptions{SSOLabel: "Staff", SSOForWebOnly: true, Password: true},
		},
		"one connector": {
			settingspkg.Settings{DexConfig: &settingspkg.DexConfig{Connectors: []*settingspkg.Connector{authentik}}},
			SignInOptions{SSOLabel: "Log in via authentik", Password: true},
		},
		"several connectors": {
			settingspkg.Settings{DexConfig: &settingspkg.DexConfig{Connectors: []*settingspkg.Connector{github, authentik}}},
			SignInOptions{SSOLabel: "Log in via SSO", Password: true},
		},
		"forced connector": {
			settingspkg.Settings{DexConfig: &settingspkg.DexConfig{
				Connectors: []*settingspkg.Connector{github, authentik}, DexAuthConnectorID: "authentik",
			}},
			SignInOptions{SSOLabel: "Log in via authentik", Password: true},
		},
	} {
		t.Run(name, func(t *testing.T) {
			server := newFakeServer(t)
			server.answer(t, "/cluster.SettingsService/Get", func([]byte, string) (message, error) {
				return &test.settings, nil
			})
			got, err := ReadSignInOptions(server.URL, server.certificate())
			if err != nil || *got != test.want {
				t.Errorf("ReadSignInOptions() = %+v, %v, want %+v", got, err, test.want)
			}
		})
	}
}

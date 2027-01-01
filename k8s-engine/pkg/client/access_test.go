package client

import (
	"fmt"
	"io"
	"net/http"
	"net/http/httptest"
	"slices"
	"strings"
	"testing"

	"k8s.io/client-go/tools/clientcmd"
)

func TestHasAdminAccess(t *testing.T) {
	for _, allowed := range []bool{true, false} {
		server := httptest.NewTLSServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			w.Header().Set("Content-Type", "application/json")
			_, _ = fmt.Fprintf(w, `{"kind":"SelfSubjectAccessReview","apiVersion":"authorization.k8s.io/v1","status":{"allowed":%t}}`, allowed)
		}))
		defer server.Close()

		c, err := NewClient(tlsKubeconfig(server))
		if err != nil {
			t.Fatal(err)
		}
		if got, err := c.HasAdminAccess(); err != nil || got != allowed {
			t.Errorf("HasAdminAccess() = %v, %v; want %v", got, err, allowed)
		}
	}
}

func TestCreateLimitedKubeconfig(t *testing.T) {
	const rbac = "/apis/rbac.authorization.k8s.io/v1/"
	tests := []struct {
		name      string
		canEdit   bool
		namespace string
		account   string
		wantEdit  string
	}{
		{"view", false, "", "kubenexus-view", ""},
		{"edit everywhere", true, "", "kubenexus-edit", rbac + "clusterrolebindings/kubenexus-edit:edit"},
		{"edit one namespace", true, "shop", "kubenexus-edit-shop", rbac + "namespaces/shop/rolebindings/kubenexus-edit-shop"},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			var edits []string
			server := httptest.NewTLSServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
				body, _ := io.ReadAll(r.Body)
				if strings.Contains(r.URL.Path, "bindings/") && strings.Contains(string(body), `"name":"edit"`) {
					edits = append(edits, r.URL.Path)
				}
				if strings.HasSuffix(r.URL.Path, "/clusterroles/kubenexus-view") {
					if want := `"verbs":["get","list","watch"],"apiGroups":["","metrics.k8s.io"],"resources":["nodes","secrets"]`; !strings.Contains(string(body), want) {
						t.Errorf("view role is %s", body)
					}
				}
				w.Header().Set("Content-Type", "application/json")
				if r.Method == http.MethodGet {
					body = []byte(`{"kind":"Namespace","apiVersion":"v1"}`)
				}
				if strings.HasSuffix(r.URL.Path, "/serviceaccounts/"+tt.account+"/token") {
					body = []byte(`{"kind":"TokenRequest","apiVersion":"authentication.k8s.io/v1","status":{"token":"limited"}}`)
				}
				_, _ = w.Write(body)
			}))
			defer server.Close()

			out, err := CreateLimitedKubeconfig(tlsKubeconfig(server), tt.canEdit, tt.namespace, 3600)
			if err != nil {
				t.Fatal(err)
			}
			var want []string
			if tt.wantEdit != "" {
				want = []string{tt.wantEdit}
			}
			if !slices.Equal(edits, want) {
				t.Errorf("edit granted by %v, want %v", edits, want)
			}
			if strings.Contains(out, "test-token") {
				t.Error("the admin token is still in the kubeconfig")
			}
			config, err := clientcmd.RESTConfigFromKubeConfig([]byte(out))
			if err != nil {
				t.Fatal(err)
			}
			if config.BearerToken != "limited" || config.Host != server.URL || len(config.CAData) == 0 {
				t.Errorf("token %q, host %q, CA %d bytes", config.BearerToken, config.Host, len(config.CAData))
			}
		})
	}
}

func TestCreateLimitedKubeconfig_MissingNamespaceChangesNothing(t *testing.T) {
	server := httptest.NewTLSServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodGet {
			t.Errorf("unexpected %s %s", r.Method, r.URL.Path)
		}
		w.WriteHeader(http.StatusNotFound)
	}))
	defer server.Close()

	if _, err := CreateLimitedKubeconfig(tlsKubeconfig(server), true, "nope", 3600); err == nil {
		t.Error("error = nil, want the missing namespace reported")
	}
}

func TestKubeconfigWithToken_DropsEveryOtherCredential(t *testing.T) {
	out, err := kubeconfigWithToken(`
apiVersion: v1
kind: Config
current-context: a
contexts:
- {name: a, context: {cluster: a, user: admin, namespace: shop}}
- {name: b, context: {cluster: b, user: other}}
clusters:
- {name: a, cluster: {server: "https://a:6443", tls-server-name: internal}}
- {name: b, cluster: {server: "https://b:6443"}}
users:
- {name: admin, user: {client-certificate-data: Y2VydA==, client-key-data: a2V5}}
- {name: other, user: {password: hunter2, username: x}}
`, "kubenexus-view", "limited")
	if err != nil {
		t.Fatal(err)
	}
	for _, leaked := range []string{"client-", "hunter2", "admin", "https://b"} {
		if strings.Contains(out, leaked) {
			t.Errorf("kubeconfig still contains %q:\n%s", leaked, out)
		}
	}
	for _, kept := range []string{"namespace: shop", "tls-server-name: internal", "token: limited"} {
		if !strings.Contains(out, kept) {
			t.Errorf("kubeconfig lost %q:\n%s", kept, out)
		}
	}
}

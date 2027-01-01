package client

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
	"k8s.io/client-go/rest"
)

func newTestClient(t *testing.T, handler http.Handler) *Client {
	t.Helper()
	srv := httptest.NewServer(handler)
	t.Cleanup(srv.Close)

	c, err := newClientFromConfig(&rest.Config{Host: srv.URL}, defaultTimeout)
	if err != nil {
		t.Fatalf("newClientFromConfig() error = %v", err)
	}
	return c
}

func serveJSON(mux *http.ServeMux, path, body string) {
	mux.HandleFunc(path, func(w http.ResponseWriter, _ *http.Request) {
		w.Header().Set("Content-Type", "application/json")
		_, _ = w.Write([]byte(body))
	})
}

// discoveryMux serves the core group and names apps/v1, which the caller answers for.
func discoveryMux() *http.ServeMux {
	mux := http.NewServeMux()
	serveJSON(mux, "/api", `{"kind":"APIVersions","versions":["v1"]}`)
	serveJSON(mux, "/apis", `{"kind":"APIGroupList","apiVersion":"v1","groups":[{"name":"apps",
		"versions":[{"groupVersion":"apps/v1","version":"v1"}],
		"preferredVersion":{"groupVersion":"apps/v1","version":"v1"}}]}`)
	serveJSON(mux, "/api/v1", `{"kind":"APIResourceList","groupVersion":"v1","resources":[
		{"name":"pods","singularName":"pod","namespaced":true,"kind":"Pod","verbs":["get","list"],"shortNames":["po"]},
		{"name":"pods/log","singularName":"","namespaced":true,"kind":"Pod","verbs":["get"]}]}`)
	return mux
}

func listResources(t *testing.T, mux *http.ServeMux) map[string][]metav1.APIResource {
	t.Helper()
	payload, err := newTestClient(t, mux).ListAPIResourcesJSON()
	if err != nil {
		t.Fatalf("ListAPIResourcesJSON() error = %v", err)
	}
	var lists []metav1.APIResourceList
	if err := json.Unmarshal([]byte(payload), &lists); err != nil {
		t.Fatalf("decoding %s: %v", payload, err)
	}
	resources := make(map[string][]metav1.APIResource)
	for _, list := range lists {
		resources[list.GroupVersion] = list.APIResources
	}
	return resources
}

func TestListAPIResourcesJSON_PassesThrough(t *testing.T) {
	mux := discoveryMux()
	serveJSON(mux, "/apis/apps/v1", `{"kind":"APIResourceList","groupVersion":"apps/v1","resources":[
		{"name":"deployments","singularName":"deployment","namespaced":true,"kind":"Deployment","verbs":["list"]}]}`)

	got := listResources(t, mux)
	core, apps := got["v1"], got["apps/v1"]
	// client-go leaves out subresources such as pods/log.
	if len(core) != 1 || core[0].Name != "pods" || core[0].Kind != "Pod" || !core[0].Namespaced ||
		len(core[0].Verbs) != 2 || len(core[0].ShortNames) != 1 {
		t.Errorf("v1 resources = %+v, want pods with every field", core)
	}
	if len(apps) != 1 || apps[0].Name != "deployments" {
		t.Errorf("apps/v1 resources = %+v, want deployments", apps)
	}
}

// One unavailable group version must not discard those that answered, as in kubectl.
func TestListAPIResourcesJSON_PartialFailureKeepsResults(t *testing.T) {
	mux := discoveryMux()
	mux.HandleFunc("/apis/apps/v1", func(w http.ResponseWriter, _ *http.Request) {
		http.Error(w, "aggregated API unavailable", http.StatusInternalServerError)
	})

	got := listResources(t, mux)
	if len(got["v1"]) != 1 || len(got["apps/v1"]) != 0 {
		t.Errorf("resources = %+v, want only those of v1", got)
	}
}

func TestOpenAPISchemaJSON_ReturnsVerbatimBody(t *testing.T) {
	const schema = `{"swagger": "2.0",  "definitions": {"io.k8s.api.core.v1.Pod": {"type": "object"}}}`
	mux := http.NewServeMux()
	mux.HandleFunc("/openapi/v2", func(w http.ResponseWriter, r *http.Request) {
		if got := r.Header.Get("Accept"); got != "application/json" {
			t.Errorf("Accept header = %q, want application/json", got)
		}
		_, _ = w.Write([]byte(schema))
	})

	got, err := newTestClient(t, mux).OpenAPISchemaJSON()
	if err != nil {
		t.Fatalf("OpenAPISchemaJSON() error = %v", err)
	}
	if got != schema {
		t.Errorf("OpenAPISchemaJSON() = %s, want %s", got, schema)
	}
}

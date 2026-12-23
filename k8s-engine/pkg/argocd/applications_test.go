package argocd

import (
	"encoding/json"
	"testing"

	applicationpkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/application"
	"github.com/argoproj/argo-cd/v3/pkg/apis/application/v1alpha1"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
)

func guestbook() v1alpha1.Application {
	return v1alpha1.Application{
		ObjectMeta: metav1.ObjectMeta{
			Name:          "guestbook",
			Namespace:     "argocd",
			ManagedFields: []metav1.ManagedFieldsEntry{{Manager: "argocd"}},
		},
		Status: v1alpha1.ApplicationStatus{
			Sync:      v1alpha1.SyncStatus{Status: v1alpha1.SyncStatusCodeOutOfSync},
			Resources: []v1alpha1.ResourceStatus{{Kind: "Service", Name: "guestbook"}},
			History:   v1alpha1.RevisionHistories{{ID: 3, Revision: "abc"}},
		},
	}
}

func TestApplications_ListIsTrimmedAndOneIsNot(t *testing.T) {
	server := newFakeServer(t)
	server.answer(t, "/application.ApplicationService/List", func([]byte, string) (message, error) {
		return &v1alpha1.ApplicationList{Items: []v1alpha1.Application{guestbook()}}, nil
	})
	server.answer(t, "/application.ApplicationService/Get", func(data []byte, _ string) (message, error) {
		var query applicationpkg.ApplicationQuery
		if err := query.Unmarshal(data); err != nil {
			return nil, err
		}
		if query.GetName() != "guestbook" || query.GetAppNamespace() != "argocd" || query.GetRefresh() != "hard" {
			t.Errorf("Get() asked for %s", query.String())
		}
		app := guestbook()
		return &app, nil
	})
	c := server.client(t)

	listJSON, err := c.ListApplicationsJSON()
	if err != nil {
		t.Fatalf("ListApplicationsJSON() error = %v", err)
	}
	var list v1alpha1.ApplicationList
	if err := json.Unmarshal([]byte(listJSON), &list); err != nil {
		t.Fatal(err)
	}
	listed := list.Items[0]
	if listed.Name != "guestbook" || listed.Status.Sync.Status != v1alpha1.SyncStatusCodeOutOfSync {
		t.Errorf("listed %+v", listed)
	}
	if listed.Status.Resources != nil || listed.Status.History != nil || listed.ManagedFields != nil {
		t.Error("the list carries what only an application's page needs")
	}

	oneJSON, err := c.GetApplicationJSON("argocd", "guestbook", "hard")
	if err != nil {
		t.Fatalf("GetApplicationJSON() error = %v", err)
	}
	var one v1alpha1.Application
	if err := json.Unmarshal([]byte(oneJSON), &one); err != nil {
		t.Fatal(err)
	}
	if len(one.Status.Resources) != 1 || len(one.Status.History) != 1 {
		t.Errorf("one application lost its resources or history: %+v", one.Status)
	}
}

func TestSync_AsksForWhatTheUserChose(t *testing.T) {
	server := newFakeServer(t)
	var request applicationpkg.ApplicationSyncRequest
	server.answer(t, "/application.ApplicationService/Sync", func(data []byte, _ string) (message, error) {
		if err := request.Unmarshal(data); err != nil {
			return nil, err
		}
		app := guestbook()
		return &app, nil
	})

	if err := server.client(t).Sync("argocd", "guestbook", true, false, true); err != nil {
		t.Fatalf("Sync() error = %v", err)
	}
	if !request.GetPrune() || request.GetDryRun() || !request.GetStrategy().Force() {
		t.Errorf("Sync() sent %s", request.String())
	}
}

func TestRollback_ReportsWhyItWasRefused(t *testing.T) {
	const refusal = "rollback cannot be initiated when auto-sync is enabled"
	server := newFakeServer(t)
	server.answer(t, "/application.ApplicationService/Rollback", func([]byte, string) (message, error) {
		return nil, status.Error(codes.FailedPrecondition, refusal)
	})

	if err := server.client(t).Rollback("argocd", "guestbook", 3); err == nil || err.Error() != refusal {
		t.Errorf("Rollback() error = %v, want %q", err, refusal)
	}
}

// An empty group filters nothing on the server, which may then answer with a namesake first.
func TestResourceDiffJSON_IsForTheResourceAskedFor(t *testing.T) {
	server := newFakeServer(t)
	server.answer(t, "/application.ApplicationService/ManagedResources", func([]byte, string) (message, error) {
		return &applicationpkg.ManagedResourcesResponse{Items: []*v1alpha1.ResourceDiff{
			{Group: "serving.knative.dev", Kind: "Service", Namespace: "web", Name: "api"},
			{Kind: "Service", Namespace: "web", Name: "api", NormalizedLiveState: `{"spec":{}}`},
		}}, nil
	})
	c := server.client(t)

	diffJSON, err := c.ResourceDiffJSON("argocd", "guestbook", "", "Service", "web", "api")
	if err != nil {
		t.Fatalf("ResourceDiffJSON() error = %v", err)
	}
	var diff v1alpha1.ResourceDiff
	if err := json.Unmarshal([]byte(diffJSON), &diff); err != nil {
		t.Fatal(err)
	}
	if diff.Group != "" || diff.NormalizedLiveState == "" {
		t.Errorf("got the comparison of another resource: %+v", diff)
	}
	if _, err := c.ResourceDiffJSON("argocd", "guestbook", "", "Service", "web", "gone"); ErrorReason(err) != "NotFound" {
		t.Errorf("ResourceDiffJSON() error = %v, want NotFound", err)
	}
}

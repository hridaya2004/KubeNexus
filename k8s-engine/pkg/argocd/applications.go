package argocd

import (
	"context"
	"fmt"

	applicationpkg "github.com/argoproj/argo-cd/v3/pkg/apiclient/application"
	"github.com/argoproj/argo-cd/v3/pkg/apis/application/v1alpha1"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

// ListApplicationsJSON returns the applications the user may see, as an ApplicationList without
// the parts only an application's own page needs.
func (c *Client) ListApplicationsJSON() (string, error) {
	return withApplications(c, func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) (string, error) {
		list, err := apps.List(ctx, &applicationpkg.ApplicationQuery{})
		if err != nil {
			return "", err
		}
		for i := range list.Items {
			trimForList(&list.Items[i])
		}
		return toJSON(list)
	})
}

// trimForList drops what grows with an application, so that hundreds of them stay a small list.
func trimForList(app *v1alpha1.Application) {
	app.ManagedFields = nil
	app.Annotations = nil
	app.Status.Resources = nil
	app.Status.History = nil
	if app.Status.OperationState != nil {
		app.Status.OperationState.SyncResult = nil
	}
}

// GetApplicationJSON returns one application. A refresh of "normal" has Argo CD compare it with
// its source first, and "hard" also has it render the manifests again; empty does neither.
func (c *Client) GetApplicationJSON(namespace, name, refresh string) (string, error) {
	return withApplications(c, func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) (string, error) {
		query := &applicationpkg.ApplicationQuery{Name: &name, AppNamespace: &namespace}
		if refresh != "" {
			query.Refresh = &refresh
		}
		app, err := apps.Get(ctx, query)
		if err != nil {
			return "", err
		}
		app.ManagedFields = nil
		return toJSON(app)
	})
}

// Sync starts bringing an application to what its source declares and returns at once. With
// prune, resources that are no longer declared are deleted; with force, ones that cannot be
// changed are deleted and created again; with dryRun nothing is changed.
func (c *Client) Sync(namespace, name string, prune, dryRun, force bool) error {
	return c.change(func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) error {
		_, err := apps.Sync(ctx, &applicationpkg.ApplicationSyncRequest{
			Name:         &name,
			AppNamespace: &namespace,
			Prune:        &prune,
			DryRun:       &dryRun,
			Strategy: &v1alpha1.SyncStrategy{
				Hook: &v1alpha1.SyncStrategyHook{SyncStrategyApply: v1alpha1.SyncStrategyApply{Force: force}},
			},
		})
		return err
	})
}

// Rollback starts a sync to the deployment that has historyID in the application's history. The
// server refuses while automated sync is on, which would undo it.
func (c *Client) Rollback(namespace, name string, historyID int64) error {
	return c.change(func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) error {
		_, err := apps.Rollback(ctx, &applicationpkg.ApplicationRollbackRequest{
			Name:         &name,
			AppNamespace: &namespace,
			Id:           &historyID,
		})
		return err
	})
}

// TerminateOperation stops the sync that is running.
func (c *Client) TerminateOperation(namespace, name string) error {
	return c.change(func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) error {
		_, err := apps.TerminateOperation(ctx, &applicationpkg.OperationTerminateRequest{
			Name:         &name,
			AppNamespace: &namespace,
		})
		return err
	})
}

// ResourceDiffJSON returns the live and the predicted state of one resource of an application,
// as a ResourceDiff. The server hides the values of Secrets.
func (c *Client) ResourceDiffJSON(appNamespace, appName, group, kind, namespace, name string) (string, error) {
	return withApplications(c, func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) (string, error) {
		response, err := apps.ManagedResources(ctx, &applicationpkg.ResourcesQuery{
			ApplicationName: &appName,
			AppNamespace:    &appNamespace,
			Group:           &group,
			Kind:            &kind,
			Namespace:       &namespace,
			Name:            &name,
		})
		if err != nil {
			return "", err
		}
		for _, item := range response.Items {
			// An empty filter matches everything, so a core resource also finds its namesakes.
			if item.Group == group && item.Kind == kind && item.Namespace == namespace && item.Name == name {
				return toJSON(item)
			}
		}
		return "", status.Errorf(codes.NotFound, "Argo CD has no comparison for %s %s", kind, name)
	})
}

func (c *Client) change(call func(context.Context, applicationpkg.ApplicationServiceClient) error) error {
	_, err := withApplications(c, func(ctx context.Context, apps applicationpkg.ApplicationServiceClient) (string, error) {
		return "", call(ctx, apps)
	})
	return err
}

func withApplications(
	c *Client,
	call func(context.Context, applicationpkg.ApplicationServiceClient) (string, error),
) (string, error) {
	ctx, cancel := requestContext()
	defer cancel()
	conn, apps, err := c.api.NewApplicationClientWithContext(ctx)
	if err != nil {
		return "", fmt.Errorf("connecting to %s: %w", c.base.Host, err)
	}
	defer closeQuietly(conn)
	result, err := call(ctx, apps)
	return result, readable(err)
}

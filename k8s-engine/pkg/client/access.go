package client

import (
	"context"
	"errors"
	"fmt"

	authenticationv1 "k8s.io/api/authentication/v1"
	authorizationv1 "k8s.io/api/authorization/v1"
	rbacv1 "k8s.io/api/rbac/v1"
	metav1 "k8s.io/apimachinery/pkg/apis/meta/v1"
	corev1ac "k8s.io/client-go/applyconfigurations/core/v1"
	rbacv1ac "k8s.io/client-go/applyconfigurations/rbac/v1"
	"k8s.io/client-go/tools/clientcmd"
	clientcmdapi "k8s.io/client-go/tools/clientcmd/api"
)

const (
	// accessNamespace holds the service accounts, so deleting it revokes every token at once.
	accessNamespace = "kubenexus"
	// viewRole adds the Secrets and nodes that the built-in view role leaves out. It names them
	// because a wildcard would include pods/exec, which a get is enough to open.
	viewRole = "kubenexus-view"
)

// HasAdminAccess reports whether the kubeconfig may do anything to anything in the cluster.
func (c *Client) HasAdminAccess() (bool, error) {
	ctx, cancel := c.requestContext()
	defer cancel()

	review, err := c.clientset.AuthorizationV1().SelfSubjectAccessReviews().Create(ctx,
		&authorizationv1.SelfSubjectAccessReview{
			Spec: authorizationv1.SelfSubjectAccessReviewSpec{
				ResourceAttributes: &authorizationv1.ResourceAttributes{Verb: "*", Group: "*", Resource: "*"},
			},
		}, metav1.CreateOptions{})
	if err != nil {
		return false, fmt.Errorf("checking access: %w", err)
	}
	return review.Status.Allowed, nil
}

// CreateLimitedKubeconfig uses an admin kubeconfig to set up a service account, and returns a
// kubeconfig for the same cluster that signs in with a token for it.
//
// The account can view the whole cluster. With canEdit it also gets the built-in edit role, in
// editNamespace or, when that is empty, everywhere. Everything is applied rather than created,
// so adding the cluster again reuses the account. The server may shorten ttlSeconds.
func CreateLimitedKubeconfig(kubeconfigYAML string, canEdit bool, editNamespace string, ttlSeconds int64) (string, error) {
	c, err := NewClient(kubeconfigYAML)
	if err != nil {
		return "", err
	}
	ctx, cancel := c.requestContext()
	defer cancel()

	account := "kubenexus-view"
	if canEdit {
		account = "kubenexus-edit"
		if editNamespace != "" {
			account += "-" + editNamespace
		}
	}
	if err := c.applyAccess(ctx, account, canEdit, editNamespace); err != nil {
		return "", err
	}

	token, err := c.clientset.CoreV1().ServiceAccounts(accessNamespace).CreateToken(ctx, account,
		&authenticationv1.TokenRequest{
			Spec: authenticationv1.TokenRequestSpec{ExpirationSeconds: &ttlSeconds},
		}, metav1.CreateOptions{})
	if err != nil {
		return "", fmt.Errorf("creating token: %w", err)
	}
	return kubeconfigWithToken(kubeconfigYAML, account, token.Status.Token)
}

func (c *Client) applyAccess(ctx context.Context, account string, canEdit bool, editNamespace string) error {
	opts := metav1.ApplyOptions{FieldManager: "kubenexus", Force: true}
	rbac := c.clientset.RbacV1()

	// Checked first, so a mistyped namespace leaves nothing behind.
	if editNamespace != "" {
		if _, err := c.clientset.CoreV1().Namespaces().Get(ctx, editNamespace, metav1.GetOptions{}); err != nil {
			return fmt.Errorf("finding namespace %s: %w", editNamespace, err)
		}
	}
	if _, err := c.clientset.CoreV1().Namespaces().Apply(ctx, corev1ac.Namespace(accessNamespace), opts); err != nil {
		return fmt.Errorf("creating namespace %s: %w", accessNamespace, err)
	}
	if _, err := c.clientset.CoreV1().ServiceAccounts(accessNamespace).
		Apply(ctx, corev1ac.ServiceAccount(account, accessNamespace), opts); err != nil {
		return fmt.Errorf("creating service account %s: %w", account, err)
	}
	if _, err := rbac.ClusterRoles().Apply(ctx, rbacv1ac.ClusterRole(viewRole).WithRules(
		rbacv1ac.PolicyRule().WithAPIGroups("", "metrics.k8s.io").WithResources("nodes", "secrets").WithVerbs("get", "list", "watch"),
	), opts); err != nil {
		return fmt.Errorf("creating cluster role %s: %w", viewRole, err)
	}

	subject := rbacv1ac.Subject().WithKind(rbacv1.ServiceAccountKind).WithName(account).WithNamespace(accessNamespace)
	roleRef := func(role string) *rbacv1ac.RoleRefApplyConfiguration {
		return rbacv1ac.RoleRef().WithAPIGroup(rbacv1.GroupName).WithKind("ClusterRole").WithName(role)
	}

	clusterRoles := []string{"view", viewRole}
	if canEdit && editNamespace == "" {
		clusterRoles = append(clusterRoles, "edit")
	}
	for _, role := range clusterRoles {
		binding := rbacv1ac.ClusterRoleBinding(account + ":" + role).WithRoleRef(roleRef(role)).WithSubjects(subject)
		if _, err := rbac.ClusterRoleBindings().Apply(ctx, binding, opts); err != nil {
			return fmt.Errorf("granting %s: %w", role, err)
		}
	}
	if canEdit && editNamespace != "" {
		binding := rbacv1ac.RoleBinding(account, editNamespace).WithRoleRef(roleRef("edit")).WithSubjects(subject)
		if _, err := rbac.RoleBindings(editNamespace).Apply(ctx, binding, opts); err != nil {
			return fmt.Errorf("granting edit in namespace %s: %w", editNamespace, err)
		}
	}
	return nil
}

// kubeconfigWithToken keeps how the current context reaches its cluster and replaces every
// credential with token.
func kubeconfigWithToken(kubeconfigYAML, user, token string) (string, error) {
	if token == "" {
		return "", errors.New("the cluster returned an empty token")
	}
	config, err := clientcmd.Load([]byte(kubeconfigYAML))
	if err != nil {
		return "", fmt.Errorf("parsing kubeconfig: %w", err)
	}
	if err := clientcmdapi.MinifyConfig(config); err != nil {
		return "", fmt.Errorf("reading current context: %w", err)
	}
	config.AuthInfos = map[string]*clientcmdapi.AuthInfo{user: {Token: token}}
	config.Contexts[config.CurrentContext].AuthInfo = user

	data, err := clientcmd.Write(*config)
	if err != nil {
		return "", fmt.Errorf("writing kubeconfig: %w", err)
	}
	return string(data), nil
}

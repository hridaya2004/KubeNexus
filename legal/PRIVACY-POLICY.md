# KubeNexus Privacy Policy

**Last updated: 26 December 2026**

KubeNexus is an Android app (`dev.hridaya.kubenexus`) published by **Hridaya
Prajapati**, an independent developer ("we", "us").

## The short version

- **We receive none of your data.** We run no servers, and KubeNexus has no
  accounts, ads, analytics or crash reporting.
- **Your cluster credentials are encrypted on your device.** They are used only
  to sign in to the servers you connect to.
- **The app connects directly to your servers:** your Kubernetes clusters and,
  if you sign in to one, your Argo CD server.
- **Logs are uploaded or shared only when you ask.**

## What the app stores on your device

| Data | Why |
|---|---|
| **Cluster credentials:** the kubeconfig you add, including any certificates, keys or tokens in it | To connect to your cluster. Encrypted. |
| **Cluster details:** name, server address, context, user and namespace | To list your clusters and switch between them |
| **Cached cluster data:** namespaces, API resources and API schemas | To load faster and work offline. Pods, deployments and other resources are not saved. |
| **Argo CD sign-in:** server address, user name, session token and the fingerprint of any certificate you chose to trust | To keep you signed in. Encrypted. Your password is never saved. |
| **Preferences:** theme, favourite resource types, pinned namespaces and log upload services | To remember your choices |
| **App logs:** diagnostic messages the app writes about itself | To help you troubleshoot |
| **Log files you share** | To pass them to the app you pick. Files older than an hour are deleted the next time you share. |

The app does not access your contacts, photos, location, microphone, camera,
messages or call history, and does not read your advertising ID or other
permanent device identifiers.

## What leaves your device, and where it goes

- **Your Kubernetes clusters.** The app sends your sign-in and the actions you
  take to the server in your kubeconfig, or through a proxy if your kubeconfig
  names one.
- **Your Argo CD server, if you sign in to one.** The app sends it your sign-in
  and the actions you take. With single sign-on, the app also contacts that
  server's identity provider, and you sign in on the provider's page in your
  browser.
- **A paste service, if you upload logs.** See [Sharing logs](#sharing-logs).
- **Google Play, if you installed the app from there.** The app uses Google Play
  to check for updates when you open it, and to download Argo CD support if you
  install it. Google Play uses your device's metadata, the app version and the
  list of installed app modules to do this. Google states that this data is
  encrypted, is not shared with third parties and is deleted after a fixed
  period.

None of this reaches us. Whoever runs those servers and services decides what
they keep, and their own privacy terms apply. They may be in another country.

This is also why our Google Play listing says the app collects **user IDs** and
**other user-generated content**: Google counts data as collected when it leaves
your device, even if the developer never receives it. The first is the account
you use to sign in to your servers. The second is the logs you choose to upload.

## Sharing logs

You can share pod logs and the app's own logs in two ways:

- **As a file**, through Android's share menu. The app you pick receives the
  file and handles it under its own terms.
- **As a link**, by uploading them to a paste service: dpaste.org by default, or
  a server you add in Settings. The app contacts a server you add to identify its
  type, without sending any logs.

Before every upload, the app names the service and asks you to confirm. Please
keep in mind:

- **Anyone with the link can read the logs**, and some links can be guessed.
- The app hides the passwords, tokens and keys it recognises, but **it cannot
  catch every secret**. Logs may also contain server addresses or personal data.
- The app asks the service to delete the logs after 7 days. Neither you nor we
  can delete them sooner from the app.

## Port forwarding

Port forwarding carries traffic between your device and a pod in your cluster.
We do not see it, and the app does not record it. Other apps on your device can
use an open tunnel, but other devices cannot. You can stop tunnels at any time
in the app, or from the notification if you allow notifications.

## How your data is protected

- **On your device:** your kubeconfigs and Argo CD sign-in are encrypted with a
  key kept in the Android Keystore. Android keeps the rest of the app's data
  separate from other apps.
- **On the network:** connections to clusters and Argo CD servers use HTTPS, and
  so do log uploads. The app checks each server's certificate unless your
  kubeconfig turns that check off, or you choose to trust an Argo CD certificate
  that could not be verified.
- **In backups:** your clusters, credentials, cached data and Argo CD sign-in are
  left out of Android backups and transfers to a new phone. Your preferences,
  including the names of pinned namespaces, may be included.

## Deleting your data

Your data stays on your device until you remove it:

- **One cluster:** delete it in Manage Clusters. This removes its credentials,
  details and cached data. The names of namespaces you pinned stay in your
  preferences, so unpin them first if you want them gone.
- **Cached data for every cluster:** Settings → Data.
- **Argo CD sign-in:** sign out from the info button above your applications.
- **App logs:** Settings → Diagnostics → Logcat, then the clear button.
- **Everything on the device:** uninstall KubeNexus. If Android backup is on,
  a copy of your preferences may remain in your Google backup, which you manage
  through your Google account.

There is no KubeNexus account to delete, and we hold no data about you. For data
held by a server or paste service, contact whoever runs it. If a credential has
leaked, revoke it in your cluster as well as removing it from the app.

## Your rights

You may have a legal right to access, correct, delete or export your personal
data, or to object to its use. We hold none, so the controls above are the
quickest way to manage it. You can still email us with any question or request,
and we will reply within 30 days.

## Children

KubeNexus is made for adults who manage servers. It is not directed at children,
and we do not knowingly collect their data.

## Changes to this policy

When this policy changes, we will update the date at the top and mention the
change in the app's release notes. If the change is significant, we will tell you
in the app before it takes effect.

## Contact

For privacy questions or security reports, email
[info.hridayaprajapati@gmail.com](mailto:info.hridayaprajapati@gmail.com).

You can read the app's source code at
<https://github.com/hridaya2004/kubenexus>.

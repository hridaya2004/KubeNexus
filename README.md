![KubeNexus: your Kubernetes clusters, close at hand](docs/images/feature-graphic.png)

# KubeNexus

A Kubernetes client for Android, built with Material Design. Your phone talks directly to your
clusters: no account, no server in between, no ads or analytics.

<p align="center">
  <img src="docs/images/1-clusters.png" width="24%" alt="Home, with the connected cluster's CPU, memory and pod usage">
  <img src="docs/images/2-pod.png" width="24%" alt="A pod's status and resource usage">
  <img src="docs/images/3-logs.png" width="24%" alt="Live logs of a pod">
  <img src="docs/images/4-terminal.png" width="24%" alt="A shell in a container">
  <img src="docs/images/5-scale.png" width="24%" alt="A deployment, with scale and restart">
  <img src="docs/images/6-edit.png" width="24%" alt="Reviewing an edit before saving it">
  <img src="docs/images/7-port-forward.png" width="24%" alt="A service with a forwarded port">
  <img src="docs/images/8-colors.png" width="24%" alt="The app in several color themes">
</p>

## Features

- **Clusters**: add them by pasting or importing a kubeconfig, and switch between them from Home.
- **Resources**: browse workloads, networking, configuration, storage and custom resources. Create,
  edit and delete them, with a review of your changes before saving.
- **Pods**: follow live logs, chart CPU and memory, and open a shell in a terminal powered by
  [Ghostty](https://github.com/ghostty-org/ghostty).
- **Deployments**: scale, restart and read logs.
- **Port forwarding**: reach a service from your phone, even with the app in the background.
- **Argo CD**: see what is out of sync, compare, sync and roll back applications.
- **Widgets**: pods that need attention, cluster usage, Argo CD and port forwards on the home
  screen.
- **Themes**: light, dark, or colors from your wallpaper.

CPU and memory usage need [metrics-server](https://github.com/kubernetes-sigs/metrics-server) in the
cluster.

A kubeconfig that signs in through a credential plugin, as the ones from `aws`, `gcloud` and
`kubelogin` do, won't work: those programs don't exist on Android. Use one with a token or client
certificate.

## Security

Kubeconfigs are encrypted with AES-256-GCM, using a key held in the Android Keystore, and are left
out of backups. If you add one with full control of its cluster, the app offers to create a service
account with less access and an expiry date, and to save only that. Delete the `kubenexus` namespace
to revoke every token made this way. See the [privacy policy](legal/PRIVACY-POLICY.md) for
everything the app stores and sends.

## Building

KubeNexus runs on Android 15 or newer, on `arm64-v8a` and `x86_64`. To build it you need:

- the Android SDK with its command-line tools, at `~/Android/Sdk` or `$ANDROID_HOME`
- an Android SDK platform, API 35 or newer
- a JDK, with `javac` and `jar` on the `PATH`
- Go, at the version in [`k8s-engine/go.mod`](k8s-engine/go.mod)
- Zig, at the version in [`libghostty/build.zig.zon`](libghostty/build.zig.zon)
- CMake 3.20 or newer, Make, Python 3, `zip` and `unzip`
- `clang-format`, for the `fmt` target only

Then, with a device or emulator connected:

```sh
cmake -B build
cmake --build build --target install-debug
```

This also installs the pinned NDK, accepting its license for you, and builds the native libraries.
Afterward the project opens in Android Studio as usual.

Gradle and Android Studio don't build the native libraries. After you pull or edit `k8s-engine` or
`libghostty`, run:

```sh
cmake --build build --target jni-go jni-zig
```

| Target | What it does |
|---|---|
| `build-debug`, `build-release` | Build an APK |
| `install-debug`, `install-release` | Build and install on the connected device |
| `lint` | Run every linter and the architecture tests |
| `fmt` | Format the Kotlin, Go, Zig and C sources |

Release builds are signed with the debug key unless `KEYSTORE_PATH` is set, so don't distribute
those.

Run the tests, once the native libraries are built, with:

```sh
./gradlew testDebugUnitTest :core:test :domain:test
(cd k8s-engine && go test ./...)
```

## Project layout

| Path | Contents |
|---|---|
| `android/app` | Screens and view models, in Jetpack Compose |
| `android/domain` | Models, repository interfaces and use cases |
| `android/data` | Repositories, local storage and the bridge to the Go engine |
| `android/core` | Shared utilities and encryption |
| `android/terminal` | Kotlin side of the terminal: state, keys and the bridge to `libghostty` |
| `android/argocd` | Argo CD as an on-demand module, for Google Play builds only |
| `k8s-engine` | Go engine for Kubernetes and Argo CD, bound with gomobile |
| `libghostty` | Zig and C bridge to Ghostty's terminal core |

## License

[Apache License 2.0](LICENSE). Third-party components are listed in [NOTICE](NOTICE) and
[legal/THIRD-PARTY-NOTICES.md](legal/THIRD-PARTY-NOTICES.md). The KubeNexus name, logo and icons are
not covered by the license; see the [trademark notice](legal/TRADEMARK-NOTICE.md).

Kubernetes is a registered trademark of LF Projects, LLC, and Argo of The Linux Foundation.
KubeNexus is not affiliated with or endorsed by either, or by the Kubernetes project.
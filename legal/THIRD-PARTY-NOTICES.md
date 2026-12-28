# Third-Party Notices

KubeNexus is built with the open-source software listed here. We are grateful to
everyone who makes it.

The app shows every component with its licence in **Settings → About → Open source
licenses**. This page covers the main ones. KubeNexus's own licence is in
[LICENSE](../LICENSE).

## Ghostty

The terminal uses **Ghostty**'s terminal core, `libghostty`.

- **Source:** <https://github.com/ghostty-org/ghostty>
- **Version:** 1.4.1-dev, commit `58deb5fb92503433c9da25047f9e7932b0ef1a2c`
- **License:** MIT

```
MIT License

Copyright (c) 2024 Mitchell Hashimoto, Ghostty contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Kubernetes client libraries

KubeNexus talks to clusters through the official Kubernetes Go client libraries,
used unmodified.

- **Source:** <https://github.com/kubernetes>
- **License:** [Apache License 2.0](LICENSE-Apache-2.0.txt)
- **Copyright:** The Kubernetes Authors

| Module | Version |
|---|---|
| `k8s.io/api` | v0.37.4 |
| `k8s.io/apimachinery` | v0.37.4 |
| `k8s.io/client-go` | v0.37.4 |
| `k8s.io/streaming` | v0.37.4 |
| `k8s.io/klog/v2` | v2.140.0 |
| `k8s.io/kube-openapi` | v0.0.0-20260721132016-d427ff9ee9ad |
| `k8s.io/utils` | v0.0.0-20261209134722-0fdc4ec4e9cd |
| `sigs.k8s.io/yaml` | v1.6.0 |
| `sigs.k8s.io/json` | v0.0.0-20260909141634-11ed52e25bc5 |
| `sigs.k8s.io/randfill` | v1.0.0 |
| `sigs.k8s.io/structured-merge-diff/v6` | v6.4.2 |

## Argo CD client library

Argo CD support uses the project's own API client, unmodified.

- **Source:** <https://github.com/argoproj/argo-cd>
- **Modules:** `github.com/argoproj/argo-cd/v3` and its `gitops-engine/v3`, v3.6.7
- **License:** [Apache License 2.0](LICENSE-Apache-2.0.txt)
- **Copyright:** The Argo Authors

The Argo logo comes from the CNCF artwork repository, in
[colour](https://github.com/cncf/artwork/blob/main/projects/argo/icon/color/argo-icon-color.svg) and
[one colour](https://github.com/cncf/artwork/blob/main/projects/argo/icon/black/argo-icon-black.svg).
It belongs to The Linux Foundation and is not under an open-source licence. See
the [trademark notice](TRADEMARK-NOTICE.md). If you have a concern about its use, email
[info.hridayaprajapati@gmail.com](mailto:info.hridayaprajapati@gmail.com).

## Other native components

| Component | License | Copyright |
|---|---|---|
| Wuffs (image decoding) | [MIT](../android/config/licenses/lic_wuffs-mit.json) | 2023 The Wuffs Authors |
| Zig standard library | [MIT](../android/config/licenses/lic_zig-mit.json) | Zig contributors |
| Go runtime, standard library and gomobile bindings | [BSD-3-Clause](../android/config/licenses/lic_go-bsd-3-clause.json) | 2009 The Go Authors |
| Other Go modules | [Apache-2.0, MIT, BSD-2-Clause, BSD-3-Clause, ISC and MPL-2.0](../android/config/licenses/lic_go-module-notices.json) | Listed with each licence |

Four of the Go modules are under the Mozilla Public License 2.0 and are used
unmodified: `filepath-securejoin`, `go-cleanhttp`, `go-retryablehttp` and
`r3labs/diff`. The licences screen in the app says where to find their source.

Some packages are downloaded to build Ghostty but are not part of the app: aro,
translate_c, uucode, zlib, afl++ (GPL-2.0), Nerd Fonts (SIL OFL 1.1) and colour
themes.

## Android libraries

These are under the Apache License 2.0:

- AndroidX and Jetpack Compose
- Kotlin standard library, coroutines and serialization
- Dagger Hilt and `javax.inject`
- snakeyaml-engine
- AboutLibraries
- Material Symbols icons

These Google libraries are not open source:

- **Play In-App Updates and Play Feature Delivery:** Play Core Software
  Development Kit Terms of Service
- **Google Play services base libraries:** Android Software Development Kit
  License

## Questions

Email [info.hridayaprajapati@gmail.com](mailto:info.hridayaprajapati@gmail.com)
if a notice is missing or wrong.

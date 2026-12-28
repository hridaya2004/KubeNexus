# Legal compliance notes

Rules for maintainers. The documents for users are in [legal/](../legal). This is
our reading of the policies linked below, not legal advice.

## Trademarks

Kubernetes® ([LF Projects policy](https://lfprojects.org/policies/trademark-policy/))
and Argo® ([Linux Foundation guidelines](https://www.linuxfoundation.org/legal/trademark-usage)):

- Put "KubeNexus" first and use the mark as an adjective: "KubeNexus for
  Kubernetes® clusters", never "Kubernetes® KubeNexus". No plurals or possessives.
- Add ® on first use, and never make the mark more prominent than "KubeNexus".
- Never use a mark in the app name, package ID, domain or icon.
- Never claim to be "Official", "Partner" or "Certified".
- Do not use the Kubernetes, LF or CNCF logos without written permission from
  trademarks@lfprojects.org.

Ghostty publishes no trademark policy that we found. Name it only to credit the
terminal core, and do not use its logo.

### Argo logo

- **Sign-in page:** must stay a link to the project page, which the guidelines
  expressly permit.
- **Argo CD row in Explore, and its favourite on Home and in the edit sheet:** not
  expressly permitted. We show it only to identify the product.
- Keep the official proportions, and never draw over it or show it more prominently
  than "KubeNexus".
- Keep the official colours of the colour logo. The favourites show the official
  one-colour logo in the theme's colours, which the guidelines do not expressly permit.
- If The Linux Foundation objects, go back to a generic icon.

### Store listing

- Include the non-affiliation statement and trademark lines from the
  [trademark notice](../legal/TRADEMARK-NOTICE.md).
- Keep the Kubernetes, LF, CNCF, Argo and Ghostty logos out of screenshots and the
  feature graphic. That rules out the Argo CD sign-in page, Explore, and Home with
  the Argo CD favourite.

## Privacy and Play Data safety

Update the [privacy policy](../legal/PRIVACY-POLICY.md) and the Play Data safety
answers together, before shipping a change to what the app stores or sends. Adding
an SDK, accounts, sync or purchases would change both. The policy URL is linked
from the app and must stay public.

Both declared types are collected, not shared, optional, for app functionality and
not processed ephemerally:

- **Personal info → User IDs:** the account used to sign in to a cluster or Argo CD.
- **App activity → Other user-generated content:** logs uploaded to a paste service.

## Third-party licences

- Declare every new native component in `android/config/libraries/`. The build
  cannot detect a missing one.
- `cmake --build build --target notices` regenerates the Go, Kubernetes, Ghostty
  and Zig entries. CI fails if they are stale. The Ghostty, Wuffs and Zig licence
  texts are copied by hand.
- Update the versions in the
  [third-party notices](../legal/THIRD-PARTY-NOTICES.md) by hand when bumping
  Ghostty, Kubernetes or Argo CD.
- Keep `client-go` unmodified. Apache-2.0 §4(b) requires changed files to be marked.
- `afl++` (GPL-2.0) must never be linked into a shipped library. The `verify-jni`
  target checks this.
- If Nerd Fonts ever ships, its SIL OFL text must ship too.
- `cmake --build build --target licenses` writes an audit report to
  `legal/compliance/`, which is not committed.

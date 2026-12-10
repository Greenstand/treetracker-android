# Task 119 - Verified App Links for org links

## Goal

Open org links on `app.treetracker.org` in the app directly, with no browser or website in between
(issue #1468).

## Problem

Org links pointed to `app.html`, which redirected to `app://mobile.treetracker.org/org`. A tap went
link, browser, `app.html`, redirect, app: it needed a network connection and could show an
"open with" chooser. `app.treetracker.org` now serves `/.well-known/assetlinks.json` with the
package and the Play app-signing SHA-256, and the admin panel's org links are
`https://app.treetracker.org/?org_name=...&org_id=...`.

## Changes

- `AndroidManifest.xml`: a separate `autoVerify` intent filter for
  `https://app.treetracker.org/` (path `/` only) on `TreeTrackerActivity`.
- `OrgDeepLink.kt`: `parseStartRoute` reads `org_id` and `org_name` from that link into the same
  `SplashRoute` the custom-scheme link fills, so the rest of the org-link flow (Remote Config or a
  minimal org, the planter binding) is unchanged. Host and path are in `OrgAppLink`. The
  `app://mobile.treetracker.org/org` link is kept for the browser hop older installs still take.
- `OrgDeepLinkTest`: the new link, its params, and wrong scheme, host, path and params.
- `e2e/flows/org-app-link.yaml` (G5): opens the link with no target app and checks the app, not a
  browser, takes it and that the link's org is current (Dev options shows its name and id).
  `seed-org.sh app-link` seeds Ada and approves
  the domain for the debug app, since a debug build cannot pass verification.
- Docs: `org-link-features.md`, the e2e test plan.

## Open

- Since Dec 8 the panel shares `https://app.treetracker.org/?org_name=..&org_id=..` (path `/`).
  The app accepts only `/` (`OrgAppLink.PATH` and the manifest filter); `/app.html` links no
  longer open the app.
- A link tapped while the app is running is still ignored (cold start only, finding 4 in the test
  plan); unchanged here.

## App Links only (follow-up)

- The `app://mobile.treetracker.org/org` intent filter and its parsing (`OrgSchemeLink`) are
  removed, so the verified https App Link is the only way to link into the app.
- Trade-off: `app.html` redirected unverified installs to `app://`. That redirect now goes
  nowhere, so a phone that hasn't verified (or approved) `app.treetracker.org` stays in the
  browser. Release builds from Play verify at install.
- The debug-only `treetracker-e2e://` test links are unchanged.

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

- `AndroidManifest.xml`: one `autoVerify` intent filter for `https://app.treetracker.org/`
  (path `/` only) on `TreeTrackerActivity`. The `app://mobile.treetracker.org/org` filter is
  removed, so the verified App Link is the only way to link into the app.
- `OrgDeepLink.kt`: `parseStartRoute` reads `org_id` and `org_name` from that link into
  `SplashRoute`, so the rest of the org-link flow (Remote Config or a minimal org) is unchanged.
  Host and path are in `OrgAppLink`. The custom-scheme parsing (`OrgSchemeLink`) is removed.
- `OrgDeepLinkTest`: the link, its params and decoding; `app://`, `/app.html`, http, other and
  look-alike hosts, other paths and the old `id`/`name` params are all rejected.
- `e2e/flows/org-app-link.yaml` (G5): opens the link with no target app and checks the app, not a
  browser, takes it and that the link's org is current (Dev options shows its name and id).
  `seed-org.sh app-link` seeds Ada and approves the domain for the debug app (API 31+), since a
  debug build cannot pass verification.
- Docs: `org-link-features.md`, `org-links.md`, the e2e test plan.
- The debug-only `treetracker-e2e://` test links are unchanged.

## Breaking for links already shared

- `/app.html` links no longer open the app: they open the landing page, which redirects to
  `app://`, which this app no longer handles. On a test phone that redirect opened an unrelated
  app that also claims `app://`, so the landing page should stop redirecting to it.
- Installs from before this change have no https filter, so new links open the landing page there.
- Phones that haven't verified (or approved) `app.treetracker.org` stay in the browser. Release
  builds from Play verify at install.
- The link must keep the trailing slash (`https://app.treetracker.org/?org_id=..`). Without it the
  path is empty and neither the filter nor the parser matches, and the filter can't match an empty
  path without claiming the whole site.

## Open

- A link tapped while the app is running is still ignored (cold start only, finding 4 in the test
  plan); unchanged here.
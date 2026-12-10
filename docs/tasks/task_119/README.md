# Task 119 - Org App Links on app.treetracker.org

## Goal

Open org links as verified Android App Links instead of a browser hop to the `app://` deep
link (issue #1468). `https://app.treetracker.org/.well-known/assetlinks.json` is live with the
release package and the Play app-signing SHA-256, and the admin panel now shares
`https://app.treetracker.org/?org_name=..&org_id=..`.

## Changes

- `AndroidManifest.xml`: an `autoVerify` https intent filter for host `app.treetracker.org`,
  paths `/` and `/app.html` (the older landing page path).
- `OrgDeepLink.parseStartRoute` reads `org_id` / `org_name` from that link. The `app://` link
  (`id` / `name`) still works, for links already shared and the landing page's redirect.
- Flow `e2e/flows/org-app-link.yaml`: the https link opens the app and applies a minimal org,
  so capture setup skips Add org.

## Testing on a device

Only the release package (`org.greenstand.android.TreeTracker`) is in assetlinks.json, so only
release builds verify. For a debug/dev build, approve the domain by hand (Android 12+):

```bash
PKG=org.greenstand.android.TreeTracker.debug
adb shell pm set-app-links-user-selection --user cur --package $PKG true app.treetracker.org
adb shell am start -a android.intent.action.VIEW -d "https://app.treetracker.org/?org_id=42&org_name=Acme"
```

Release build: `adb shell pm verify-app-links --re-verify org.greenstand.android.TreeTracker`,
then `adb shell pm get-app-links org.greenstand.android.TreeTracker` should show
`app.treetracker.org: verified`.

## Verification

- `OrgDeepLinkTest` covers the https link shapes. Run in CI (the authoring session had no
  Android SDK).

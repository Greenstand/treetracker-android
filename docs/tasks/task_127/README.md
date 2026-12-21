# Task 127 - An org link keeps the right org

Follow-up review of the App Link change ([task 119](../task_119/README.md)).

## Bugs

- **Offline link reset a saved org.** At cold start a link whose Remote Config didn't answer always
  wrote a minimal org over the stored one, so an org already on the device lost its wallet and its
  setup and capture steps.
- **Recents applied an old link again.** A task started by a link keeps that link as its intent. After
  leaving the app with back, reopening it from Recents ran the splash screen with the same link and
  replaced an org picked since.
- **The install referrer replaced a newer link.** When the first launch came from an App Link, the
  referrer stayed unread and was applied on the next plain launch, over the link's org.

## Fix

- `OrgRepo.addMinimalOrg` keeps the stored wallet and flows of an org already on the device and only
  updates its name (when the link has one). A malformed Remote Config takes the same path.
- `parseStartRoute` ignores an intent with `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`.
- `InstallReferrerOrgProvider.discard` marks the referrer as read when a link brings the org in.
- `org-link-features.md`: the Remote Config key is `org_{id}` (as `OrgConfigProvider` reads it), not
  `org_config_{id}`, and the minimal org has no add-org step.

Limit: a link whose splash screen is left with back before it finishes is not applied when the app is
reopened from Recents. Tapping the link again applies it.

## Tests

- `OrgRepoRemoteConfigTest`, `OrgDeepLinkTest`, `InstallReferrerOrgTest`, `SplashScreenViewModelTest`.
- Validating flow `e2e/flows/org-app-link-stored.yaml` for the offline link.

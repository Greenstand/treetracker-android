# Task 119 - Bind planters to the org from an org link

## Goal

Send the org id from an org link with the planter's wallet registration, so the backend binds
the planter to that org (Greenstand/treetracker#21). This is the interim rule agreed in
#android_chat: send the link's org id, and drop it if the planter works for another org. Org per
session/project is a later model change and out of scope.

## Changes

- `OrgRepo` remembers the last org an org link applied (deep link or install referrer), in
  preferences: `linkedOrg()`. Switching org with the picker does not change it; a new link does.
- `LinkedOrgIdResolver` picks the id for a planter:
  - no org link, or a non-numeric id: none;
  - planter has sessions: the link id only if every session's org name is the linked org's
    name, so typing or picking another org on Add org drops it;
  - no sessions yet: the link id only if the device's current org is the linked org.
- `WalletRegistrationRequest` has `organization_id: Int?` (v2 `wallet_registrations`), filled by
  `PlanterUploader`. No database migration.

## Verification

- Unit tests: `LinkedOrgIdResolverTest`, new cases in `OrgRepoRemoteConfigTest` and
  `PlanterUploaderTest`. Run in CI (the authoring session had no Android SDK).
- No validating flow: the id only appears in the uploaded bundle, which no screen shows.

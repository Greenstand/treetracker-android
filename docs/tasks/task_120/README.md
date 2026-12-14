# Task 120 - Upload the org link's id with session bundles

## Goal

Send the org link's `org_id` with each session upload, so the backend can attach a session's trees
to the organization the planter was invited to (Greenstand/treetracker#21).

## Rule

Interim rule agreed for this release: send the org id from the org link, and drop it when the
planter worked for a different org. Per session:

- No org link opened (the default org, id `-1`): `organization_id` is `null`.
- The session's org name (typed, picked or the current org's) matches the current org link's
  name (trimmed): `organization_id` is the link's `org_id`.
- Any other org name: `organization_id` is `null`.

## Changes

- `SessionEntity`: new nullable `organization_id` column. Folded into schema 10 and its
  `AutoMigration(9, 10)` (added for `user.organization_id` in #1472, unreleased), so there's no
  extra version bump; `app/schemas/.../10.json` updated (identity hash computed with Room's
  algorithm, checked against the existing schemas).
- `SessionTracker.createSession`: stores the id from `OrgRepo.baseCurrentOrg()` under the rule above.
- `SessionRequest`: new `organization_id` (string, or `null`) at the end, so positional callers are
  unchanged. `SessionUploader` passes it through.
- Tests: `SessionTrackerTest`, `SessionUploaderTest`, `UploadRequestsSerializationTest`,
  `AppDatabaseMigrationTest` (schema 9 sessions upgrade and accept an id).

## Backend

`bulk-pack-transformer-v2` whitelists session fields today, so the new key is dropped until the
backend reads it. The id is sent as the link gives it (a string, currently a numeric legacy org id).
The backend change (treetracker-field-data accepts it, bulk-pack-transformer-v2 forwards it) is
separate; field-data must deploy first.

# Task 125 - Keep the typed org when setup is restored after process death

## Problem

Found while reviewing #1477 (org id in session uploads). For an org whose setup flow has a step
after Add org (`user-select, wallet-select, add-org, session-note`):

1. Open an org link, start capture setup, type a different org name in Add org and tap Next.
2. On session note, Android kills the app in the background. Reopen it.
3. Tap Next to start the session.

The typed name lived only in the in-memory setup scope, so it was gone. The session fell back to the
link's org name, and since #1477 it also got the link's `organization_id`, so its trees were
attributed to an org the planter had opted out of.

## Fix

`CaptureSetupRestorer.loadUser` already saves the setup user's id on every step. It now saves the
setup's org name next to it (`system-settings/capture-setup-org-name`) and puts it back on restore.
A setup without a typed name saves null, so a name from an earlier setup can't come back.

## Tests

`CaptureSetupProcessDeathTest`:

- `the org typed before session note survives process death` (fails without the fix)
- `an org typed in an earlier setup is not restored into a setup without one`

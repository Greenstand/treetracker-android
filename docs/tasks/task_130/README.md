# Task 130 - Capture crash two sessions after the profile icon (#1478, #1411)

## Bug

Capture session 1 left with the profile icon, session 2 left with the back arrow: in session 3 the
first back arrow (or photo) crashed with `CaptureFlowScope not open`.

## Cause

`CaptureFlowNavigationController.goToUserSelect` navigated with
`popUpTo<DashboardRoute> { inclusive = true }`, which also removed the Dashboard (#1411: Back on
that user select closed the app). Session 2's back arrow (`goToDashboard`) then found no Dashboard
to pop to and pushed a new one on top of `[UserSelect, AddOrg, Capture]`. Session 2's capture
entry stayed on the stack, so session 3's capture entry (same content key) reused its
`TreeCaptureViewModel`. The capture scope is opened only when that ViewModel is created, so it stayed
closed and the first `CaptureFlowScopeManager.nav` call crashed.

## Fix

`goToUserSelect` pops back to the Dashboard and keeps it (`popUpTo<DashboardRoute>()`). Everything
above the Dashboard is still removed, user select is pushed on it, and Back from user select
returns to the Dashboard.

Double tap: the capture screen stays tappable while it fades out, after leaving has closed the
capture scope, so a quick second tap on the profile icon or back arrow crashed with the same error
(also before this change). `TreeCaptureScreen` now drops it (`navigator.canNavigate`).

## Tests

- `CaptureFlowNavigationControllerTest`: stack after `goToUserSelect` is `[Dashboard, UserSelect]`;
  new test: profile icon, capture again, back arrow leaves only `[Dashboard]`.
- `ReturnToUserSelectFromCaptureUiTest`: stack expectation updated.
- `LeaveCaptureDoubleTapUiTest`: double tap on the profile icon and on the back arrow.
- Validating flow `e2e/flows/capture-exit-profile-then-back.yaml`.

# Task 123 - Sign-up stuck on the selfie when the camera was denied (#1480)

## Bug

Camera denied at first launch: the selfie screen showed a black preview, the capture button did
nothing, and the app neither asked again nor said why. Only restarting the app helped.

## Cause

The splash screen asks for every permission once and moves on whatever the answer. The selfie
screen (`ImageCaptureActivity` → `SelfieScreen`) never checked or requested the camera: CameraX
just failed to open it.

## Fix

`SelfieScreen` asks for the camera itself:

- On open, if the camera is not allowed, it requests it (Android shows its dialog again after one
  denial).
- After Android answered with a denial: `SelfieCameraPermissionDialog` shows the camera rationale
  (Allow asks again) while Android can still ask, or the "open settings" dialog once the denial is
  final. Cancel leaves the selfie (back to the signup form).
- The capture button asks for the camera while it is not allowed.
- The CameraX preview enters the composition only once the camera is allowed, so it binds when the
  permission arrives later (dialog or app settings).

## Tests

- `SelfieCameraPermissionDialogUiTest`: which dialog shows and what its buttons do.
- Validating flow `e2e/flows/sad-selfie-camera-denied.yaml`.

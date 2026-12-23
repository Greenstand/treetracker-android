# Task 123 - Sign-up stuck on the selfie when the camera was denied (#1480)

## Bug

Camera denied at first launch: the selfie screen showed a black preview, the capture button did
nothing, and the app neither asked again nor said why. Only restarting the app helped.

## Cause

The splash screen asks for every permission once and moves on whatever the answer. The selfie
screen (`ImageCaptureActivity` → `SelfieScreen`) never checked or requested the camera: CameraX
just failed to open it.

## Fix

`requestCameraPermissionIfNeeded(onCancel)` (`permissions/CameraPermission.kt`) does everything and
returns whether the camera is allowed:

- If the camera is not allowed, it requests it (Android shows its dialog again after one denial).
- After a denial it shows the camera rationale (Allow asks again) while Android can still ask, or
  the "open settings" dialog once the denial is final. Cancel calls `onCancel`.
- Coming back from the app settings asks again, so "Ask every time" there leads to Android's dialog
  instead of the same "open settings" dialog over and over.

It is the only code that asks for the camera:

- Selfie: cancel goes back to the signup form.
- Splash: asks for the camera first, then for the other permissions together. A denial now shows the
  dialog right there, on every start while the camera is denied; cancel carries on without it.
- Tree capture: asks for the camera first, then `PermissionRequest` handles location. Cancel goes
  back, as before. Allow in the rationale now stays on the capture screen.

The selfie and capture screens show the CameraX preview only when it returns true, so the camera
binds when the permission arrives later.

## Tests

- `CameraPermissionUiTest`: the function with Android's answers faked.
- `SelfieScreenUiTest`, `SplashUiTest`: cancel leaves the selfie / carries on with startup.
- Validating flows `sad-selfie-camera-denied` (selfie) and `sad-camera-settings-ask-again` (splash,
  through Android's settings).
- `sad-camera-denied` and `sad-camera-rationale-next` (capture) now also cancel the splash's dialog;
  the latter also allows the camera on the capture screen and takes a photo.

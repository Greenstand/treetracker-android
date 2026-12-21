### Before and after

| Flow | Before (base app) | After (this PR's app) | Verdict |
|---|---|---|---|
| `sad-selfie-camera-denied` | ❌ failed | ✅ passed | ✅ **validated**: fails without this change, passes with it |
| `sad-camera-settings-ask-again` | ❌ failed | ✅ passed | ✅ **validated**: fails without this change, passes with it |
| `sad-camera-denied` | ❌ failed | ✅ passed | ✅ **validated**: fails without this change, passes with it |

**`sad-selfie-camera-denied`** before: Assertion is false: id: permission_allow_foreground_only_button|permission_allow_button is visible

**`sad-camera-settings-ask-again`** before: Assertion is false: id: CameraRationaleDialog is visible

**`sad-camera-denied`** before: Assertion is false: id: CameraRationaleDialog is visible

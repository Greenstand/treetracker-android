### Flow run: 0 passed, 1 failed

App at `88af9123c3`, API 35.

| Flow | Result | Time | Screenshots |
|---|---|---|---|
| `settings-profile-edit` | ❌ failed | 36s | 1 |

**`settings-profile-edit`** failed: type: the field did not show the first key ("H") within 3000 ms, and its app sent no accessibility event meanwhile that would prove its UI was running (it may be stalled, and show the key later), so the key was not typed again: a key typed again could go in twice

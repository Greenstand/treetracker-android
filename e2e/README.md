# End-to-end flows

Flows for [Test Buddy](https://github.com/Elforama/testbuddy) (`tb`), which reads Maestro-style
YAML and drives the installed debug app on an emulator or device.

- `flows/first-screen.yaml`: a fresh install opens on the language picker.
- `flows/signup-*.yaml` (tag `signup`): first run and signup, A1–A6 in
  `docs/testing/e2e-flow-test-plan.md`.
- `flows/capture-*.yaml` (tag `capture`): tree capture, B1–B6. Each starts from a fresh install
  and signs up through `flows/subflows/signup.yaml`, then reaches the capture screen through
  `flows/subflows/start-capture.yaml`. Capture needs a GPS fix (`adb emu geo fix 37.3 -3.5`) and
  an emulator started with `-camera-back emulated -camera-front emulated`.
- `flows/returning-user-relaunch.yaml`, `flows/settings-*.yaml` (tag `settings`): returning user,
  language and Settings, E1–E9. They start from a fresh install and sign up through the sub-flow.
- `flows/sad-*.yaml` (tag `sad-path`): permissions, process death (`killApp` after `pressKey:
  Home`), double taps and system back, H1–H10.
- Flows also tagged `known-bug` assert the fixed behaviour of a confirmed bug (section 4 of the
  plan), so they fail until it's fixed. `run.sh` skips them; run them with
  `tb test e2e/flows/ --include-tags known-bug`, and drop the tag in the PR that fixes the bug.
- `flows/org-*.yaml` (tag `org-config`): org-configured setup and capture steps, C1–C4. Org config
  normally comes from Firebase Remote Config, so `seed-org.sh -s <serial> <variant>` writes the org
  into the app's database and makes it current; `run-org.sh` seeds before each flow. The flows
  start with a plain `launchApp`.
- `flows/dev-options.yaml`, `flows/debug-overlays.yaml` (tag `dev-tools`): run after
  `setup-device.sh` seeds a user and two trees.
- `flows/sync-*.yaml` (tag `sync`): sync and upload, D1–D5. Each changes the data it
  syncs, so `run-sync.sh` resets and seeds the device before every flow, as `run-org.sh` does for
  org flows. CI has no working storage, so the flows swap S3 for `FakeObjectStorage` through
  their link (see the parameters below).

Sub-flows in `flows/subflows/` have no `tags` and are only run through `runFlow`.
- `flows/dev-options.yaml`: I1, change a developer parameter and verify persistence
  after navigating back and restarting the app.
- `flows/debug-overlays.yaml`: I2, toggle both overlays during capture and a real
  offline sync attempt, using the developer switches and floating menu.

CI runs them in the "Android end-to-end" check (`.github/workflows/android-e2e.yml`). A failed
step makes `tb` exit non-zero, which fails the check.

To run chosen flows on CI from a session without an emulator, with a screenshot after each step,
use the Flow runner: [docs/testing/ci-flows.md](../docs/testing/ci-flows.md).

Run locally with `adb` and `tb` on PATH and a **disposable emulator** running.
The runner clears this emulator's debug app, grants runtime permissions, seeds
the fixtures, and restores airplane mode and Wi-Fi when it exits. Other devices
are not used. Use dummy keys as CI does; the seeded sync test runs offline.

```bash
ANDROID_SERIAL=emulator-5584 ./gradlew :app:installDebug
TB=tb bash e2e/run.sh -s emulator-5584
```

`run.sh` (and `ci/run-flows.sh`) first call `warm-up-tb.sh`. On an emulator that does not have
Test Buddy's helper app yet (a freshly booted CI emulator), tb installs the helper at the start
of its first session and enables the helper's accessibility service straight away; the system
can drop that setting while it is still registering the package, and tb then runs the whole
session without the service: every tap waits a full second, typed text is not verified and keys
get lost or doubled. The warm-up is one short tb session (`first-screen`), after which the
helper is installed and the setting stays. It does nothing when the helper is already there.
A run that is in this state logs `the focused field is unavailable through the device focus
API` on its `inputText` steps and `nothing changed (… waited 1000 ms)` on most taps
(`log.txt`); see `docs/tasks/task_126`.

JUnit reports and failure artifacts are written to `build/e2e/` (`OUT` overrides
the destination). CI uses the same runner on API 35 with emulated cameras.

## Seed first, then open a screen

`setup-device.sh` reuses the
[`agent-app-functions` skill](../.claude/skills/agent-app-functions/SKILL.md):
`reset`, `createAccount` and `captureTrees`. It creates Ada Admin, phone
`5551230001`, and two trees near latitude -3.5, longitude 37.3. On API 37+ it
calls AppFunctions; on API 35/36 a debug-only setup link calls the very same
`AgentAccountCreator` and `AgentTreeCapturer` helpers. No signup or camera UI
is needed to prepare tests.

```bash
# Clears the named emulator's debug app, seeds it, then opens a screen.
bash e2e/setup-device.sh -s emulator-5584 dev-options

# Re-run only the seeded tests; omit clearState so fixtures survive.
tb test e2e/flows/ -p android --device emulator-5584 --include-tags dev-tools
```

The `treetracker-e2e://` links exist only in debug/dev builds:

| Link | Result |
| --- | --- |
| `treetracker-e2e://dashboard` | Dashboard with seeded counts |
| `treetracker-e2e://dev-options` | Dev options, with Dashboard under it for Back |
| `treetracker-e2e://capture` | Capture with a real session for the admin, with Dashboard under it |
| `treetracker-e2e://setup` | API 35/36 fixture fallback; used by the script after reset |
| `treetracker-e2e://seed?...` | Seeds orgs, accounts and trees from its parameters, then opens a screen (below) |

The screen links take three optional parameters. All finish before the screen renders, so a flow
only has to wait for the screen. Only debug builds accept them; dev builds, which reach testers,
ignore them:

| Parameter | Effect |
| --- | --- |
| `trees=N` | Adds N more trees for the admin (in batches of 500, the AppFunctions limit) |
| `storage=ok` or `storage=slow` | Replaces S3 with `FakeObjectStorage` until the app process dies: every upload succeeds without a network. `slow` waits `delayMs` (default 1000) per upload, so a sync can be stopped part-way |
| `syncChecks=release` | Runs the sync checks only release builds do, such as "Nothing to Sync", until the app process dies |

The screen links render the real app Host and initialize the org, device config
and capture session before rendering a screen. They do not emulate screen
behavior. Flows still exercise the long-press logo, navigation back, parameter
persistence, overlay controls and real sync worker themselves. The sync assertion
checks the worker's durable error diagnostic, not a successful upload; offline test data
stays on the emulator. The runner stops the app to cancel outstanding work before
restoring network settings.

For navigation/onboarding tests, continue using the real entry points. The
first-screen flow runs before seeding because it deliberately clears app data.

## One link that seeds the app

`treetracker-e2e://seed` sets up a fresh install in one step and opens a screen, so a flow that
doesn't test sign-up or org links can skip them. Debug builds only (dev builds ignore it). It
creates the orgs, then the accounts, then the trees, through the same code as the org link,
sign-up and `captureTrees`, and renders the screen once they are saved:

```yaml
- launchApp:
    clearState: true   # a fresh install, with runtime permissions granted
- stopApp
- openLink: treetracker-e2e://seed?org=e2e-seed,E2E%20Seed&orgSetup=user-select,session-note&user=Ada,Admin,5551230001&user=Bob,Planter,5551230002&trees=3&trees=5551230002:2
- extendedWaitUntil:
    visible: {id: TrackButton}
    timeout: 30000
```

| Parameter | Effect |
| --- | --- |
| `user=First,Last[,phone or email]` | Repeatable, in order. The first account on the device becomes the admin. Without a phone or email, a random unused `555` phone. Default: `Ada,Admin,5551230001`. An existing wallet is kept |
| `org=<id>[,<name>]` | Repeatable. Adds the org as an org link with Remote Config would, with the minimal flows (user select; capture, review). The last one becomes the current org |
| `orgSetup=<steps>` | The current org's setup steps: `user-select`, `wallet-select`, `session-note`, `add-org`. Starts with `user-select`, which the app always opens first |
| `orgCapture=<steps>` | The current org's capture steps: `capture`, `review`, `tree-height`; add a feature with `:`, as in `review:forceNote`. Starts with `capture` |
| `trees=N` or `trees=<wallet>:N` | Repeatable. N trees for the admin, or for that wallet, each set in one finished session (one per 500 trees) |
| `lat=..&lon=..` | Where the trees go (within about 80 m). Default -3.5, 37.3 |
| `note=..` | The trees' note |
| `screen=dashboard` | Or `dev-options` or `capture`, as the screen links above. `storage` and `syncChecks` work here too |

Encode spaces as `%20` and a `+` (in a phone or email) as `%2B`. A bad parameter shows "E2E link failed: <reason>" in a toast and writes
it to `files/e2e-setup-result.txt` (`ready` on success), and no screen opens.
`flows/seed-link.yaml` is the example.

## Ids for flows

Screens tag the controls a flow needs with names from `TestTags`
(`app/src/main/java/org/greenstand/android/TreeTracker/view/TestTags.kt`), and each composition
root sets `Modifier.exposeTestTags()` so the tags become resource ids. Use them in flows:

```yaml
- tapOn: {id: "TrackButton"}
- tapOn: {id: "UserButton_5551230001"}
- extendedWaitUntil: {visible: {id: "CaptureButton"}, timeout: 15000}
```

`tb` only shows an id when it is unique on screen, so repeated items carry their own suffix
(`LanguageOption_ENGLISH`, `TreeButton_0`) and dialog buttons have their own names
(`DialogPositiveButton`). When you add a screen or a dialog window, tag its controls in
`TestTags` and check them with `tb look`.

## Typing

Tap the field by id, type, then assert the text is in the field before acting on it:

```yaml
- tapOn: {id: ProfileFirstName}
- eraseText
- inputText: Grace
- assertVisible: {id: ProfileFirstName, text: "Grace"}
```

`inputText` can pass without the text having reached the field (tb then logs `typed: nothing
changed`). With the assertion a lost or doubled key fails at the typing step, with the field's
real content in the error, not several screens later where the text is read back.

## Screen tour

`tour/tour.sh` walks most screens and saves what `tb look` sees on each one (look text,
screenshot, hierarchy) and ends with the number of failed steps. Run it on an API 35 emulator
started with `-camera-back emulated -camera-front emulated`:

```bash
adb emu geo fix 37.3 -3.5
./gradlew :app:installDebug
OUT=build/tour TB=tb bash e2e/tour/tour.sh
```

The `tb screen tour` workflow (`.github/workflows/tb-screen-tour.yml`) runs it on CI for this
branch and for master and uploads the results with a video. It only runs by hand, from the
Actions tab.

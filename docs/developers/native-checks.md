# Native checks

These fixtures exercise packaged JARs in disposable Minecraft clients. They are development tools, not an installer or a substitute for an installed-pack test. Start with [Development](development.md#build-and-checks); use [Verification](verification.md) to distinguish observer capability from executed coverage.

## Prepare and run

Run commands from the repository root.

1. Build matching distributions and preserve the previous report, runtime copies, and useful captures for the selected fixture.
2. Run the helper without `--run` to prepare a marked test directory and print the product/hash selection.
3. Obtain graphical desktop access, then add `--run` to the same invocation. Stop or yield on human pause or lost access.
4. Check the report and launcher result, confirm the exact owned process has exited, release desktop access, and retain evidence before preparing again.

To prepare the editor and camera case:

```sh
python3 tools/native_probe.py --target neoforge-1_21_1 --mode native --semantic-profiles --semantic-viewport
```

Available target names are `fabric-1_21_1`, `neoforge-1_21_1`, `fabric-26_3`, and `neoforge-26_3`. The helper's `--help` lists switches. `prepare()` in [native_probe.py](../../tools/native_probe.py) defines accepted combinations and refuses incompatible modifiers before launch.

`--mode native` omits the optional renderer. `fresh` and `off` cases use the pinned optional inputs in [verification/inputs.json](../../verification/inputs.json); `--fetch` downloads only missing verification inputs. `--scene` creates a disposable flat container world. These dependencies and worlds are never product contents.

An unpublished library additionally needs `--reform-repository /absolute/path/to/repository` and a coherent exact build pin.

`--gui-scale` accepts 0 through 4; 0 is Auto. `--local-profile` copies a bounded, test-owned profile, not a personal profile tree. `--expected-private-sprites` selects an exact count from 0 through 128 where that case supports it.

## Editor checks

Each row describes an observer's intended scope. Actual target and version coverage remains in Verification.

| Selection                        | Main observation                                                                                                 |
| -------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| `--semantic-profiles`            | Header/history/Home, inline profile edits, read-only audition, complete provider inputs, drawing, and retirement |
| Add `--semantic-viewport`        | Orbit, pan, dolly, fractional wheel, Frame/Reset, Escape outside the viewport, and same-capture parent reflow    |
| Add `--semantic-subjects`        | Twelve Container/Looted/Open combinations and independent Artwork acceptance                                     |
| Add `--semantic-layout`          | Real height-only and width-only changes, retained query/caret/focus/camera, and a fresh draw                     |
| Add `--semantic-keyboard`        | Native Tab reach, revealed controls, focused narration, and accepted gestures                                    |
| Add `--semantic-journey`         | The connected layout, keyboard, subject, and Artwork journey                                                     |
| Add `--semantic-cancellation`    | Pending, queued, and entered preparation cancellation with worker drain                                          |
| `--semantic-completion`          | Models ID completion, disclosure, blur, invalid input, and generated-source withdrawal/restoration               |
| Add `--semantic-completion-pair` | The same completion controls for both Models and Artwork                                                         |
| `--semantic-search`              | Explicit query submission, paging, empty results, and retained field selection                                   |
| `--semantic-list`                | Native inline list selection, draft retention, and view re-entry                                                 |
| `--unavailable-home`             | Malformed startup settings remain unavailable; unopened Home does no additional work and Done preserves the file |

The viewport, layout, keyboard, cancellation, subject, and combined-journey cases require native semantic profiles and exclude local profiles. Viewport is a separate case, not a modifier for the layout/keyboard/subject matrix. The combined journey supplies those three modifiers itself.

Completion-pair requires completion.

Search, list, and completion use their own generated native fixtures; do not mix them with a personal profile. If preparation refuses a combination, read its reason rather than weakening the assertions.

The separate controlled recovery extension in [UnavailableHomeProbe](../../verification/common/src/main/java/design/inherent/lootr_styled/verification/UnavailableHomeProbe.java) uses `.lootr-styled-recovery-check` in a prepared `native-unavailable` fixture. It retries malformed input, then explicitly repairs only the fixture file, opens one original editor, removes stale unavailable feedback, and closes normally.

This is not the ordinary `--unavailable-home` contract: its result ends Ready and needs the recovery assertions, rather than the normal unavailable-state validator.

Keep its inputs and reports separate; adding the marker is not a new supported CLI flag.

The viewport case preserves the original owner, complete draft, and preparation counts. If layout changes between press and drag, it retains the same capture, observes settled geometry across completed draws, and checks the next movement against the original camera math before Escape restoration.

It does not release/repress, reset, or extend the deadline to manufacture a pass.

Typed navigation observers await the actual `REVEALED` attempt before inspecting or driving a mounted view. For native history buttons, await the expected current destination and its live controls. Actor admission or a handled callback alone does not establish that the target view is ready.

Reacquire controls after a rebuild; retired controls are refusal tests. Await Undo and other asynchronous readiness before the next action, and never use a direct actor edit to bypass mounted widget input.

## Focused rewrite checks

These cases keep the production owner and shared renderer while isolating comparison, save status, or creator workflows. Use the same prepare/access/run procedure above; a scoped result does not establish the other cases.

| Selection                            | Scope                                                                                                                                                                                           |
| ------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `--semantic-comparison`              | Retained coupled-scene comparison; use `--motion-comparison` for the current independent branch implementation                                                                                  |
| `--motion-comparison`                | Original loaded A and validated B, Play/Pause, projected lid edits, stale-port retirement, synchronized drawn phases, and final aggregate retirement                                            |
| `--saved-status`                     | Native edit, separate Save/reload, combined Save and reload, hidden-field history/defaults, dirty page Back/Forward, and Profiles/Appearance return with the same owner and no navigation write |
| `--creator-journey`                  | Actual export, an automated PNG edit in the owned copy, discovery, audition, explicit Artwork selection, Save/reload, and refreshed A                                                           |
| `--creator-journey --creator-barrel` | An exported barrel model with a new surface PNG, separate role auditions/selections, and Save/reload into A                                                                                     |
| `--graphics-only --motion-geometry`  | Isolated evaluated chest pose meshes through the public renderer; endpoint samples do not establish continuous playback                                                                         |
| `--graphics-only --state-grid`       | Twelve static ordinary/trapped/barrel subjects with independent loot and pose axes, visible fixture labels, narration, resource hashes, and retirement                                          |

For the changing-preview path, prepare `--mode native --motion-comparison` without optional rigs, or `--mode fresh --motion-comparison` for the pinned optional stack.

The latter still requires its supported resources to be admitted; a native hinge fallback does not count as Fresh rig evaluation.

Keep the test window in the foreground: the slider checks actual native focus. Programmatic pointer callbacks are not physical mouse evidence.

A verification-only `.lootr-styled-layout-review` marker extends the original motion fixture with wide, narrow, and returned window captures. It checks actual 75%-height viewports, settings/preview placement, vertical A/B order, unchanged requests and camera, and retained input focus/caret and widget ownership.

This is an owned fixture extension, not a player setting or a separate renderer. Its explicit result and captures remain separate from the base motion validator.

Installation and drawing are separate checks. A shared installed phase does not establish that both panes were visible or submitted a native draw.

Retain the paired image, actual submitted phases, all root-draw receipts, and runtime class witnesses. A subject change can replace its stamped request; retire the old capability rather than relabeling it for the new proposal.

The creator case uses a separate `-creator` fixture and the actual target-version chest texture path. Its barrel variant adds `-barrel` and changes only the copied model's surface binding and its new PNG.

These edits simulate an artist's file changes; they do not automate an external painting application.

World checks require separate cases. Never count a scoped pass as acceptance of an unrun combined test.

The state grid requires native mode and its own `-state-grid` fixture. It cannot combine with a local profile or the motion witness. Its labels describe the supplied subject, not observed inventory contents.

Retain all twelve images before judging artwork; successful compilation, different resource hashes, and labels do not establish visible state distinctions, color-discrimination access, low-light or shader behavior, or the production editor's narration.

## Specialized retained cases

These switches retain earlier UI contracts. Compilation alone does not establish that they run on the current interface; consult their historical inputs before selecting them. Select only one production/host/world mode per preparation.

| Selection                  | Scope                                                                                                                 |
| -------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| `--graphics-only`          | Frozen domain mesh draw without an editor or world                                                                    |
| `--preview-host`           | Original provider, worker preparation, a test-mounted shared widget, refusal/recovery, and native use retirement      |
| `--production-shutdown`    | Registered task discard/reopen and normal stop with outstanding native use                                            |
| `--production-viewport`    | Real window resizing, camera controls, bounded callback measurements, and repeated retirement                         |
| `--production-input`       | Invalid input and valid sibling through reflow, hidden-field document actions, conflict review, and query retention   |
| `--production-chooser`     | Search/inspection, missing references, review fields, bookmark restoration, and scrolling through real window changes |
| `--production-operation`   | One active reload and retained operation result through resize, without saving                                        |
| `--production-locale`      | Language/font reload, actual labels, complete input retention, and restoration                                        |
| `--production-close`       | Dirty preview close, Keep editing, discard, and original owner retirement                                             |
| `--production-preparation` | Entered worker cancellation/replacement, resource generation change, hidden return, and late closure                  |
| `--production-failure`     | Refused unsupported tint and explicit healthy preview recovery using an owned profile                                 |
| `--production-effects`     | Save-only, failed/cancelled reload, confirmed receipts, pending close, and no-write retry                             |
| `--production-document`    | Native choice Undo, external source conflict, document-value import, staging, and explicit save                       |

Fault hooks are verification-only. A failed reload future is not a partially completed renderer; an external file edit is not an uncertain filesystem write. Pending cancellation and a completed save remain separate facts. These cases must preserve the original production services and assertions rather than substitute a successful observer-side implementation.

## Reports and captures

The helper stages runs under `verification/<target>/runs/`. Preparing a case resets its test settings/options and clears named reports, captures, and retained runtime archives.

A live PID marker refuses preparation.

Confirm the process and working directory before treating a marker as stale; never stop unrelated Java clients.

Retain `lootr-styled-probe-report.json`, `launcher.log`, images used for review, original input hashes, and actual `runtime-artifacts/` copies. Fabric 1.21.1 may load a Loom-remapped copy. Original archive identity, retained runtime bytes, selected class-resource witnesses, and transformed JVM code are distinct observations.

Inspect typed completion and operation results as well as the overall pass flag. A handled mouse event does not prove that the action began. A fast case may finish before pending feedback is observed; report that gap rather than counting it as a positive observation.

Native controls and key/window events are invoked programmatically unless a case explicitly records OS input. These checks do not qualify physical typing or IME input.

Modified-wheel checks must observe the modifier through the game's native key poll. Supplying a modifier bit to an unrelated callback, or receiving a successful OS command exit, does not establish that state.

Any task-only OS input driver must target the admitted owned client, retain its actual modifier observations, and release held keys on success, failure, or interrupted access.

Keep an input-driver failure separate from a product failure.

Captures that require stability bind the expected root, completed render/extraction callbacks, native-loop completion, and image-write completion. A visible image is separate evidence from a JSON reading or widget rectangle.

Scrolled or offscreen rectangles do not prove optical alignment, and modern extraction does not prove GPU completion or display presentation.

Preserve each capture's own timing contract instead of assigning it another observer's guarantee.

Record the launcher exit and exact native process absence separately. Do not invent a child exit status when the launcher does not export it. Timeouts and interrupted wrappers require process readback before fixture reuse. Keep an earlier negative and a corrected run separately attributed.

## Prism fixtures

Build the separate NeoForge 1.21.1 probe against the requested product hash, then consult `python3 tools/prepare_pack_probe.py --help`. [The pack helper](../../tools/prepare_pack_probe.py) requires a new destination and an owned extracted pack projection. It copies game files but never launcher accounts.

Use no personal saves.

The NeoForge launch profile needs native LWJGL 3.3.3; the helper adds it when absent and preserves an existing selection. Removing Sodium cannot repair an incomplete launch classpath.

Obtain desktop access before launching through Prism. In the marked scene the observer accepts Minecraft's experimental-settings confirmation and AnalogLib's Ask me later action, without downloading optional binaries.

Explicitly select Default models/artwork: the observer requires packed bindings and compares twelve effective images, rather than accepting an unrelated seeded choice.

Shader-off/on cases observe the actual Iris API after rendering, not only configuration text, and cover their selected tuple rather than the whole pack.

Prism can return after IPC handoff, before Minecraft starts or exits. Require the matching report and independently confirm the exact owned JVM's exit.

An in-world disconnect, direct application stop, and forced cleanup have different outcomes. Keep their failures separate from a successful scene report.

If a new fixture ID is unknown, refresh launcher discovery only after its game processes stop; never replace accounts or register a fixture by altering a personal instance.

Follow the pack's own instance procedure for live installation or synchronization. A fixture report, source-only pack update, and an updated personal instance are different states.

## Added container texture resources

After building matching distributions, prepare the affected disposable resource case:

```sh
python3 tools/native_probe.py --target neoforge-1_21_1 --mode native --texture-coverage
```

The other configured target keys use the same option, selecting a separate `native-textures` fixture. Add `--run` only with graphical desktop access.

It checks the eight added images after initial load and reload, original versus generated ownership, changed-pixel counts and alpha, and the four block-atlas sprites.

This case uses the native Lootr baseline for its trim-only pixel expectations. Installed-pack adaptation and pot/shulker world rendering need separate observations. Current executed coverage is recorded in [Verification](verification.md#current-qualification).

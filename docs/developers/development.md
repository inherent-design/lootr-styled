# Development

Build from the repository root with the pinned wrapper and toolchains. This guide covers setup and ordinary checks; [native checks](native-checks.md) covers disposable game fixtures.

Use [Architecture](architecture.md) for implementation structure, [Profiles](../profiles.md) for data/resource contracts, and [Dependencies](dependencies.md) when updating an integration.

## Prerequisites

- Java 25 runs the Gradle Wrapper. Keep Java 21 available for the shared core and Minecraft 1.21.1; Minecraft 26.3 uses Java 25. Gradle does not download toolchains automatically.
- Python 3.11 or newer runs repository tools.
- Install the tools declared in [mise.toml](../../mise.toml) for Markdown and workflow checks.
- Formal checks also need Node 22 or newer and `tar` with Zstandard support. Their pinned Bend and Lean tools remain local to `.tools/`.

Do not replace a global Java installation to satisfy a checkout. Select toolchains explicitly when needed.

## Build and checks

```sh
./gradlew --no-daemon --max-workers=2 check build
mise run check:docs
mise run check:ci
```

The build stages four installable JARs and four source JARs in `build/distributions/`, one pair per game/loader target. It checks the resolved re:form inputs against [gradle/reform.json](../../gradle/reform.json). A four-target build establishes compilation and configured checks, not native rendering.

Run the formatter for the files you changed:

```sh
./gradlew --no-daemon --max-workers=2 spotlessApply
mise run format:markdown
```

After building matching archives, run the tooling tests when changing repository tools or distribution declarations:

```sh
python3 -m unittest discover -s tools/tests
```

Distribution mutation tests inspect the actual staged archives. Preserve a consequential failure before rebuilding or restaging them.

## Dependency changes

[Runtime admission](runtime-admission.md) separates exact engineering inputs, admitted installed versions, and pack selections. Change the manifest, four hashes, loader declarations, qualifier guard, tests, and guidance together when the API family changes. Synthetic version strings exercise admission decisions; real newer artifacts need their own affected checks.

For an unpublished candidate, append `-Preform_repository=/absolute/path/to/repository` to Gradle commands and pass `--reform-repository /absolute/path/to/repository` to the native fixture helper. The build still verifies the original library hashes. Do not compile against sibling source, substitute another candidate, or overwrite already-consumed candidate bytes. Hosted release builds require publicly resolvable inputs.

[Dependencies](dependencies.md) covers native ABI, loader prerequisites, coupled assets, and patch retirement. Record original library inputs separately from any loader-remapped runtime copy.

## Shared CI tooling

[mod-workflows.json](../../mod-workflows.json) records the full tooling SHA and configured checks. Check out that exact revision of [mc-mod-workflows](https://github.com/inherent-design/mc-mod-workflows), then put its checkout on `PYTHONPATH`. These commands run from the Styled root:

```sh
export PYTHONPATH=/absolute/path/to/mc-mod-workflows
python3 -m mc_mod_workflows --root . validate
python3 -m mc_mod_workflows --root . wrappers --check
python3 -m mc_mod_workflows --root . check --runner macos-15-intel
```

Choose the configured runner for your environment; its result also records the observed host and tools. Local checks do not replace the hosted main checks required before tag promotion.

For private dependency checks, `ORG_GRADLE_PROJECT_reform_repository` supplies an already-verified repository without putting a machine path in CI. Hosted release checks need public tooling and dependency inputs.

After changing the pin or configuration, run `wrappers` without `--check`, review the generated wrappers, and run the relevant checks. [The shared guide](https://github.com/inherent-design/mc-mod-workflows/blob/main/docs/reference.md) describes result schemas, fresh output directories, and failures. Keep progress off JSON stdout. [Publishing](publishing.md#main-checks-and-tag-promotion) explains Styled's release requirements and artifact naming.

## Developer inspection

`/lootrstyled inspect` opens the ordinary workspace with a read-only inspector beside it. Normal entry leaves it closed.

**Capture** reads the mounted Appearance or Profiles metadata; Home has no inspection target. **Clear capture** releases the observation, and **Close developer inspection** restores the workspace's space.

Opening or paging the inspector does not perform a capture or change settings. Changing its target or retiring the editor invalidates the capture.

A capture records metadata at one point in time. It does not establish what was displayed or measure unobserved resources.

## Native client fixtures

Use the [native-check reference](native-checks.md) to select a case, prepare its marked fixture, and retain its reports. The fixture loads packaged distribution JARs, rather than product class directories. A typical editor/viewport preparation is:

```sh
python3 tools/native_probe.py --target neoforge-1_21_1 --mode native --semantic-profiles --semantic-viewport
```

Preparation resets owned test settings and clears previous named reports and captures. Preserve useful evidence first. After obtaining graphical desktop access, add `--run` to launch the selected case. Never use a personal instance or world as its disposable input.

[Verification](verification.md) identifies the cases that actually ran and their limits. A compiled observer or a prepared fixture is not a native pass.

## Formal checks

```sh
python3 tools/setup_proofs.py
python3 tools/check_proofs.py
node tools/proof_vectors.mjs
```

[The toolchain manifest](../../proofs/toolchain.json) pins the downloaded tools and hashes. Bend's separate kernel verdict, Lean bounds, Java vector conformance, and native behavior establish different claims. Read `bend guide` before editing Bend. No proof runtime or JVM bridge is shipped.

Ordinary Java tests use committed evaluated vectors and require no Bend, Lean, or Node runtime. After reviewing a model change, regenerate vectors with `node tools/proof_vectors.mjs --write` and retain the independent model/Java checks.

A failed tool download remains available for inspection. Verify its file and pinned hash before removing only that failed archive and retrying; never change a pin to accept it. Proof checks replace `build/proofs/`. `proof_vectors.mjs` normally writes build output; only `--write` replaces committed vectors.

## Retained output and recovery

Keep private reports, accounts, copied inputs, and worlds out of tracked docs. Before preparing a fixture again, retain the exact product/library inputs, report, useful images, logs, command, and outcome. Inspect its PID and working directory; a timeout or a stale-looking marker does not prove that its process stopped.

Interrupted preparation or export does not undo completed work. Inspect the marked output before retrying, and keep an earlier failure distinct from a corrected run. Retain useful evidence before removing owned disposable output. Cleanup must not remove shared fixtures, Git metadata, or player data without separate authorization.

## Artwork handoffs

[NOTICE](../../NOTICE) records source credits and terms. A bundled artwork handoff includes the twelve native chest/barrel PNGs, any auxiliary maps and geometry, profile mappings, source hashes, modification notes, and a comparison preview. Keep editable body, trim, and mask layers where available. Donor archives and private authoring inputs remain outside the product.

Native-slot inputs live under `resources/assets/lootr_styled/textures/default/`; two packed barrel maps live under `resources/assets/lootr_styled/textures/block/default/barrel/`. [The artwork manifest](../../resources/lootr-styled-artwork.json) binds fourteen images; [the content manifest](../../resources/lootr-styled-content.json) binds eight state/UV model inputs. Packed and native-slot variants must retain the same geometry. Explicit overrides and refused artwork must not reveal a hidden Default skin.

Frame palette corrections and pot/shulker trim lighting read installed Lootr images; neither source nor generated PNGs belong in the bundled inventory. Change recognized fingerprints only after checking provenance, trim pixels, body/alpha preservation, and both game layouts.

Suspicious-block defaults remain inherited. Automatic pot-body transfer also reads the installed vanilla pot base without bundling pack artwork; [Profile targets](../profiles.md#additional-artwork-targets) lists the supported slots.

To exercise the external-image integration test, pass all four pinned Lootr JAR paths in `-PlootrArtworkArchives`, separated by the host path separator (`:` on macOS/Linux, `;` on Windows), to `:core:test`. The four `verification/<target>/build.gradle` dependency declarations pin Lootr; [the additional-input manifest](../../verification/inputs.json) owns the optional verification inputs. These tests read external archives rather than bundled test images.

Add `-PpotArtworkPack=/path/to/Redecorated_Pot.zip` to exercise the actual installed pack against all four native archives, including body transfer, preserved trim/alpha, Off, inherited Artwork, and explicit Lootr precedence.

For a replacement, validate the profile and decoded images, then inspect normal/trapped, looted/unlooted, and open/closed states. Check seams, alpha, handles, native mips, export, and both game targets. Update the owning contracts with behavior actually integrated; an authoring export alone does not change the built-in profile.

For barrel-only edits, keep chest bytes unchanged. For palette-only edits, retain model documents, trim masks, alpha, and non-trim pixels, then check the complete retained ramp and packed continuation regions. Material-boundary classification needs its own check: a correct lighting formula can still shade the wrong part of a trim.

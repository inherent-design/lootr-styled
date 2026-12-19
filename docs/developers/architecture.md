# Architecture

This reference describes compilation, resource lifetimes, settings, and preview integration. Use [Development](development.md) for build procedures and [Profiles](../profiles.md) for authored file formats.

Styled changes client presentation. Lootr retains registrations, loot, sounds, per-player state, and native materials, while Minecraft retains container gameplay; there is no server style protocol or second settings backend.

## Modules and ownership

The source boundaries are:

- `core/`: loader-independent policy, profiles, geometry, and strict parsing, without Minecraft or optional-mod imports
- `minecraft-common/`: shared settings, compilation, reload, and preview services
- `minecraft-1_21_1/` and `minecraft-26_3/`: game-specific resources, models, rendering, and reload integration
- Fabric/NeoForge modules: thin target entrypoints and metadata

Adapters pass admitted capabilities explicitly; compiler defaults cannot stand in for an unknown native feature. Optional classes must not resolve while their adapter is absent or disabled.

Client rendering must not load on a dedicated server. A foreign renderer subclass needs explicit admission, not an inheritance-based assumption.

## Resource generations

Effective vanilla models/UVs are read-only inputs. Supported adaptation preserves their source geometry and texture coordinates; unusual layouts require a valid mapping or explicit profile. Outputs are Lootr-specific, never vanilla overrides.

No replacement chest geometry is bundled. Modern ordinary-chest adaptation depends on native copper-isolation admission.

One compiler prepares a complete immutable generation from settings, config/resource-pack profiles, and admitted lower resources. Native publication checks freshness and publishes model, texture, and animation output together.

Generated output cannot feed itself. Failed/stale candidates do not publish partially; previous native objects can survive only while their lifecycle remains live.

The core resource envelope copies owned bytes in deterministic identity order and opens independent streams. It retains no live source handles, models, or sprites.

The reload adapter appends one owned generation after a borrowed lower-stack view. Generation and close checks refuse stale suppliers; closing the generated layer never closes borrowed packs.

Namespace discovery prepares the immutable generation once before native listeners consume it. The reload hook admits client resources only, leaving integrated-server data inputs unchanged. [Profiles](../profiles.md#resource-limits) defines compilation bounds; [Barrel rendering](barrels.md) describes generated geometry, UVs, lighting, culling, and caches.

## Editing and application

re:form owns the workspace, retained editing, conflicts, references, commands, and operation views. Home declares stable identity and navigation without opening a document.

Appearance, Fresh Objects, and Profiles share one document and save path. Appearance selects its four fields as a complete composed section; Fresh Objects selects the remaining field, while Profiles borrows the same editor for browsing. Page identities and field selections do not create another owner or alter serialized fields.

The profile task borrows the same generation-bound catalogue used by Models/Artwork, with separate guarded actions for each field. Inspection never stages a value.

Explicit preparation captures the complete draft or attributed read-only audition; an inspected profile cannot silently replace a draft selection. The original subject controls keep looted material independent of physical-open state and the continuous lid position.

Review, results, and Document actions stay inside the original workflow window and use the same editor. One staged file owner reads and writes format 1 settings.

Styled handles discovery, profile compilation, and export. Profile initialization never writes settings. Ordinary rendering and search read cached immutable metadata without file IO or resource analysis.

Reload captures the same store on a bounded worker. Publication binds the consumed file revision to its generated-pack identity.

Save and reload resources retains persistence separately, waits for reload, then verifies the active generation and current source. A native future returning without the matching generation cannot establish application.

Failure/cancellation does not erase a confirmed save; closing an editor/client retires operation authority without rolling back completed effects.

## Preview budgets

Appearance and Profiles share one aggregate workflow allowance:

| Resource                     | Limit      |
| ---------------------------- | ---------- |
| Concurrent preview interests | 2          |
| Encoded input                | 16 MiB     |
| Retained output              | 32 MiB     |
| Decoded pixels               | 16,777,216 |
| Resources                    | 256        |
| Native accounting            | 128 MiB    |

These are admission limits, not measured physical memory. A format-valid resource can exceed preview admission. Refusal remains explicit; geometry is never silently simplified to fit.

The applied generation also retains a bounded CPU snapshot for current-appearance inspection: four chest material subjects and four barrel material/pose subjects, captured from the already compiled result during reload. Together those retained inputs admit at most 256 files and 16 MiB, counting repeated retained copies conservatively.

They contain no settings-file reader, live renderer, or borrowed stream. Closing the generation releases its preparation reference.

If capture is unsupported, runtime application can still succeed and the current-preview limitation is retained explicitly.

A and B have separate source/request ownership inside one host and aggregate allowance. A borrows the applied generation; B requires a validated complete draft or attributed audition. An invalid B cannot withdraw an otherwise current A.

Both use one subject and camera. Complete effective resource identities and captured bytes establish equivalence; requested profile names alone do not.

Equal content hides B after preparation. The current changing-scene implementation does not promise preparation reuse or measured memory savings.

Chest playback retains a charged detached CPU evaluator per admitted branch. Frozen textures and material classifications are prepared once; each sampled mesh has its own reservation.

The caller captures each exact frame port before sampling and submits all members as one stamped group.

A stale sample cannot be relabeled for a replacement request. Closing an evaluator does not release a sample that is still in use; actual sample/native retirement releases its own accounting.

One preview-only four-second clock drives both branches. Reference sampling resets local rig variables, replays bounded 20 Hz steps, and evaluates a fractional final step.

Painting does not advance expression history. Preparation retains a bounded framing envelope rather than every phase mesh; out-of-envelope geometry refuses explicitly.

Two charged, unreferenced vertices extend the displayed bounds without adding faces. These policies describe isolated reference playback, not live world time or shader parity. [Verification](verification.md#development-settings-interface) records current native coverage and limits.

## Isolated preview preparation

Draft and audition preparation begins with the actual READ capture and binds input/reference stamps to the current resource generation.

Guarded lower sources exclude the installed generated layer. Reload and preview use the same complete-settings compiler.

Captured inputs own selected bytes rather than borrowed packs or streams; audition retains its base, role, source, and transformed complete candidate without relabeling it as a draft capture.

The client captures active resource identity; the operation worker compiles frozen inputs and prepares CPU geometry, immutable pixels, and bounded motion data. The shared host owns authorization, request freshness, visibility, upload, and retirement. Results contain copied scene data and capability facts.

Local listing/identity/content checks are read-scoped and cannot outlive closure. Preparation never seeds profiles, saves, installs resources, or reloads the game.

Barrel baking preserves material, tint, shading, emission, and native alpha facts. Modern material bindings can differ while sharing a texture.

Temporary images reserve the shared ledger before decoding and release it only after close; retiring viewport allocations can refuse another bake. Chest preparation uses detached parts and preserves UVs, normals, and winding.

Optional rigs resolve bounded frozen JPM dependencies before using admitted cuboid/data factories, without EMF root registration or a live renderer. The isolated evaluator accepts only its supported expressions and preview inputs; world/entity-dependent behavior refuses explicitly.

Game-version lid and lock transforms, rig-expression capability, and static-first-frame textures are reported separately.

Native lid transforms alone do not establish that arbitrary rig geometry moves. Unsupported behavior is never replaced by an unlabeled native model.

The shared batch decoder turns captured textures into still frames under the same workflow ledger. Domain code has no second decoder, GPU path, or viewport. The still uses nearest sampling, clamp wrapping, and back-face culling. Each face's UV footprint classifies opaque, binary cutout, or translucent pixels while retaining native world-layer facts separately.

Classification uses cached tile summaries and exact boundary samples. Cancellable sampling is capped at eight times the pixel allowance; tile tables have a working-byte ceiling equal to output allowance, and footprint-cache entries are bounded by admitted triangles. These CPU limits do not promise live-atlas, shader, world-AO, animation, or frame-rate parity.

Reference lighting retains the original native AO request, geometry, UVs, normals, directional shading, and emission, but omits world ambient occlusion in the isolated scene. Inspection reports requested and effective policy. Installed models/world rendering are unchanged, and the shared renderer still refuses an unadapted unsupported world-AO request.

## Resolution and diagnostics

Typed compiler results accompany both installed generations and isolated captures. Selected, missing, refused, and disabled profiles remain distinct without parsing diagnostic text.

Requested IDs are preserved. Disabled has no effective profile; missing/refused results name inherited fallback and reason.

These facts describe profile resolution, not every resource slot or proof that an unsaved preview is installed. Older producers without the facts remain unknown.

Preview diagnostics preserve the complete bounded message set in ordered groups that fit shared count/text limits. Diagnostics and metadata use the same final output budget. Grouping cannot drop messages or turn refusal into success.

[Verification](verification.md) records model proofs, Java conformance, native execution, and visual evidence separately. The formal layer checks explicit models; it does not run in Minecraft or prove their Java translation or rendering behavior.

## Texture-only container coverage

`ContainerTargets.artwork()` admits twenty PNG slots per game layout. `defaultArtwork()` retains the twelve bundled chest/barrel mappings; `defaultArtworkContributions()` adds six installed-source trim contributions. `NativeTrimArtwork` recognizes exact native image fingerprints before changing frame palettes or pot/shulker trim lighting. It checks PNG/pixel budgets before decoding, preserves alpha and non-trim pixels, and publishes through the existing immutable resource generation.

Unknown or absent images remain inherited; selected explicit Artwork profiles use the ordinary validated mapping path instead.

No pot, shulker, frame, or brushable model is generated. Default pot/shulker trim lighting is stored as authored UV positions and palette ranks over recognized installed native textures.

Pot textures Auto transfers the compatible effective vanilla base into the original native pot UV regions, retaining trim and broken cut edges; unsupported dimensions, alpha, or animation retain the native body with a diagnostic. Native ownership and effective resource precedence come from the existing source adapter.

The suspicious-block loader continues choosing vanilla brushing-stage models or Lootr's spent model; its block-entity renderer handles the emerging item. Additional texture support does not expand preview subjects or imply compatibility with injections targeting vanilla renderer classes.

The archive integration tests read all four pinned Lootr JARs and, when supplied, the external pot resource pack. They check trim/body/alpha behavior, explicit overrides, unknown-image fallback, and exported-profile reimport; [Verification](verification.md) records executed inputs and limits.

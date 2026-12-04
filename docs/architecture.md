# Architecture

Lootr: Styled contributes client presentation to Lootr. Lootr retains registrations, loot, sounds, per-player opened state, and native materials; Minecraft retains container gameplay. No server style protocol or second settings backend is introduced.

## Modules and ownership

| Area                                   | Responsibility                                                                                          |
| -------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| `core/`                                | Loader-independent policy, profiles, geometry, and strict parsing; no Minecraft or optional-mod imports |
| `minecraft-common/`                    | Shared settings, compilation, reload, and preview services                                              |
| `minecraft-1_21_1/`, `minecraft-26_3/` | Native resource, model, renderer, and reload integration                                                |
| Fabric/NeoForge modules                | Thin target-specific entrypoints and metadata                                                           |

Adapters pass admitted capabilities explicitly; compiler defaults cannot stand in for an unknown native feature. Optional classes must not resolve while their adapter is absent or disabled. Client rendering must not load on a dedicated server. A foreign renderer subclass needs explicit admission, not an inheritance-based assumption.

## Resource generations

Effective vanilla models/UVs are read-only inputs. Supported adaptation preserves their source geometry and texture coordinates; unusual layouts require a valid mapping or explicit profile. Outputs are Lootr-specific, never vanilla overrides. No replacement chest geometry is bundled. Modern ordinary-chest adaptation depends on native copper-isolation admission.

One compiler prepares a complete immutable generation from settings, config/resource-pack profiles, and admitted lower resources. Native publication checks freshness and publishes model, texture, and animation output together. Generated output cannot feed itself. Failed/stale candidates do not publish partially; previous native objects can survive only while their lifecycle remains live.

The core resource envelope copies owned bytes in deterministic identity order and opens independent streams. It retains no live source handles, models, or sprites. The reload adapter appends one owned generation after a borrowed lower-stack view. Generation and close checks refuse stale suppliers; closing the generated layer never closes borrowed packs.

Namespace discovery prepares the immutable generation once before native listeners consume it. The reload hook admits client resources only, leaving integrated-server data inputs unchanged. [Profiles](profiles.md#resource-limits) owns compilation bounds; [Barrel rendering](barrels.md) owns generated geometry, UVs, lighting, culling, and caches.

## Editing and application

re:form owns the workspace, retained editing, conflicts, references, commands, and operation views. Home declares stable identity and navigation without opening a document. Appearance and Profiles share one document and save path; category presentation identities do not create another owner or alter serialized fields.

The profile task borrows the same generation-bound catalogue used by Models/Artwork, with separate guarded actions for each field. Inspection never stages a value. Explicit preparation captures the complete draft or attributed read-only audition; an inspected profile cannot silently replace a draft selection. The twelve subject presets keep looted material independent of physical-open state and lid endpoints.

Known-owner review/results and Document actions compose inside the original workflow window. One staged file owner reads/writes format 1 settings. Discovery, profile compilation, and export remain Styled operations. Profile initialization never writes settings. Ordinary rendering/search reads cached immutable metadata, not files or resource analysis.

Reload captures the same store on a bounded worker. Publication binds the consumed file revision to its generated-pack identity. Save and reload resources retains persistence separately, waits for reload, then verifies the active generation and current source. A native future returning without the matching generation cannot establish application. Failure/cancellation does not erase a confirmed save; closing an editor/client retires operation authority without rolling back completed effects.

## Preview budgets

Appearance and Profiles share one aggregate workflow allowance:

| Resource                    | Limit      |
| --------------------------- | ---------- |
| Concurrent preview interest | 1          |
| Encoded input               | 16 MiB     |
| Retained output             | 32 MiB     |
| Decoded pixels              | 16,777,216 |
| Resources                   | 256        |
| Native accounting           | 128 MiB    |

These are admission limits, not measured physical memory. A format-valid resource can exceed preview admission. Refusal remains explicit; geometry is never silently simplified to fit.

## Isolated preview preparation

Draft and audition preparation begins with the actual READ capture and binds input/reference stamps to the current resource generation. Guarded lower sources exclude the installed generated layer. Reload and preview use the same complete-settings compiler. Captured inputs own selected bytes rather than borrowed packs or streams; audition retains its base, role, source, and transformed complete candidate without relabeling it as a draft capture.

The client captures active resource identity; the operation worker compiles frozen inputs and prepares CPU geometry/still frames. The shared host owns authorization, request freshness, visibility, upload, and retirement. Results contain copied scene data and capability facts. Local listing/identity/content checks are read-scoped and cannot outlive closure. Preparation never seeds profiles, saves, installs resources, or reloads the game.

Barrel baking preserves material, tint, shading, emission, and native alpha facts. Modern material bindings can differ while sharing a texture. Temporary images reserve the shared ledger before decoding and release it only after close; retiring viewport allocations can refuse another bake. Chest preparation uses detached parts and preserves UVs, normals, and winding.

Optional rigs resolve bounded frozen JPM dependencies before using admitted cuboid/data factories, without EMF root registration, renderer, or animation evaluation. Pose facts retain static lid progress, visible attachments, and absent world/animation input. An empty native lid attachment cannot imply an animated lid when a rig places geometry elsewhere. Unsupported behavior is reported, not replaced by an unlabeled native model.

The shared batch decoder turns captured textures into still frames under the same workflow ledger. Domain code has no second decoder, GPU path, or viewport. The still uses nearest sampling, clamp wrapping, and back-face culling. Each face's UV footprint classifies opaque, binary cutout, or translucent pixels while retaining native world-layer facts separately.

Classification uses cached tile summaries and exact boundary samples. Cancellable sampling is capped at eight times the pixel allowance; tile tables have a working-byte ceiling equal to output allowance, and footprint-cache entries are bounded by admitted triangles. These CPU limits do not promise live-atlas, shader, world-AO, animation, or frame-rate parity.

Reference lighting retains the original native AO request, geometry, UVs, normals, directional shading, and emission, but omits world ambient occlusion in the isolated scene. Inspection reports requested and effective policy. Installed models/world rendering are unchanged, and the shared renderer still refuses an unadapted unsupported world-AO request.

## Resolution and diagnostics

Typed compiler results accompany both installed generations and isolated captures. Selected, missing, refused, and disabled profiles remain distinct without parsing diagnostic text. Requested IDs are preserved. Disabled has no effective profile; missing/refused results name inherited fallback and reason. These facts describe profile resolution, not every resource slot or proof that an unsaved preview is installed. Older producers without the facts remain unknown.

Preview diagnostics preserve the complete bounded message set in ordered groups that fit shared count/text limits. Diagnostics and metadata use the same final output budget. Grouping cannot drop messages or turn refusal into success.

[Verification](verification.md) separates model proofs, Java conformance, native execution, and visual evidence. The formal layer checks explicit models; it neither runs in Minecraft nor proves their Java translation or rendering behavior.

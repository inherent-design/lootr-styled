# Dependencies and maintenance

This guide covers engineering inputs and integration points to inspect during dependency updates. For installation, match game/loader builds and each dependency's prerequisites; [runtime admission](runtime-admission.md) explains which installed versions Styled accepts.

## Installation dependencies

| Input                             | Requirement        | Condition                                                            |
| --------------------------------- | ------------------ | -------------------------------------------------------------------- |
| Lootr                             | Required           | Retains gameplay, formats, materials, and its own dependencies       |
| re:form                           | Required           | Settings/preview library, including when styling is Off              |
| Fabric APIs                       | Required on Fabric | Command/render modules listed in loader metadata                     |
| Cloth Config                      | Conditional        | Required by the selected legacy Fabric Lootr build, not modern Lootr |
| EMF/ETF and Fresh packs           | Optional           | Only the supported enabled adapter/resource combination is admitted  |
| Vanilla-layout pot resource packs | Optional           | Pot textures Auto reads compatible installed base artwork            |

The four loader declarations are the installation contract: [Fabric 1.21.1](../../fabric-1_21_1/src/main/resources/fabric.mod.json), [NeoForge 1.21.1](../../neoforge-1_21_1/src/main/resources/META-INF/neoforge.mods.toml), [Fabric 26.3](../../fabric-26_3/src/main/resources/fabric.mod.json), and [NeoForge 26.3](../../neoforge-26_3/src/main/resources/META-INF/neoforge.mods.toml). Read raw metadata rather than deriving versions from filenames; Lootr's two game families use different version formats. External mods, packs, artwork, and rigs are not embedded.

## Settings library updates

[gradle/reform.json](../../gradle/reform.json) records four exact original JAR hashes; [the version catalogue](../../gradle/libs.versions.toml) selects the same build coordinate. Compatible installed patches do not require rebuilding Styled merely to pass admission. New APIs require a coherent build-pin/API-floor update, affected checks, and matching loader prerequisites.

Keep exact engineering inputs separate from a compatible installed family. Prefer supported stable patch/minor updates over unnecessary exact runtime pins, while preserving actual API boundaries, private-hook checks, and known-bad exclusions.

For an unpublished candidate, use an explicit staged Maven repository. Never substitute sibling source, a public predecessor, or changed bytes under an already-consumed candidate identity.

The build resolves the combined archive through its exclusive public coordinate and checksum configuration, then supplies that archive as a file dependency. Loom's project-source metadata resolution remains separate; an artifact-only JAR does not provide project-source metadata.

A remapping consumer can cache an earlier implementation; retain original and actually loaded archive identities separately. Public release builds require public resolution and independent verification.

Review the selected library's metadata even when its API remains compatible. Lootr's transitive prerequisites and Fabric API/loader minimums survive a settings-library replacement. Consumers in the same pack must admit one coherent library tuple through both metadata and early guards; do not install a second library or bypass a private-candidate refusal.

Recheck affected format 1 files, missing/invalid sources, retained drafts, conflicts, save/application results, and retirement. Test application behavior in Styled itself; a library-only fixture does not exercise that integration.

Follow [native procedures](native-checks.md) for asynchronous navigation: an admitted editor can still be waiting for its view to mount. Complete wrapper presentation declarations before lending review/operation/conflict content to the shared workflow; borrowing seals them even if the standalone wrapper never mounted.

## Optional resources and coupled updates

Admit the effective resource and supported adapter together. Installed files, renamed archives, and disabled packs do not establish available capability. Keep foreign class resolution conditional and native fallback for unsupported structures; do not catch entered linkage or injection failures as harmless absence.

The supported EMF 3 boundary accepts metadata from 3.3.12 through 3.x, then validates the actual rig. Only 3.3.12 with the recorded ETF/Fresh inputs has historical native evidence; this does not qualify every admitted version.

Pot textures Auto reads installed static vanilla-layout artwork without importing another mod's classes. Unsupported dimensions, alpha, or animation retain the native pot body; explicit Lootr overrides remain above automatic adaptation.

Isolated preparation uses admitted EMF data/cuboid factories reflectively, without its live renderer or animation evaluator. [Profiles](../profiles.md#chest-rigs) defines Lootr-specific identities and expansion bounds. Empty CEM declarations retain native geometry for Off/unsupported input; no chest boxes are shipped.

For Minecraft, loader, Lootr, or rig updates, inspect parts/pivots, material selection, lookup names, and reload retirement. Check the changed absence/render/reload/profile/artifact boundaries before widening admission. Pack cutover keeps one active Lootr presentation owner while preserving its independently owned vanilla composition.

Retire a patch only after inspecting its runtime readers, generated resources, metadata, mixins, and regressions. Remove obsolete instructions after linking the surviving procedure; retain useful defect evidence. An unused direct API can still be required upstream. Do not rewrite saved selections, remove prerequisites, or broaden an upgrade into unrelated maintenance.

## Toolchains and configured security

The [catalogue](../../gradle/libs.versions.toml), [wrapper](../../gradle/wrapper/gradle-wrapper.properties), [mise tools](../../mise.toml), and [proof toolchain](../../proofs/toolchain.json) record exact tool pins. The catalogue keeps loader engineering versions separate from their `minimum-*` runtime API floors. A newer compile/test loader does not raise an existing floor without a demonstrated API requirement; distribution checks enforce the declared floor.

Java 25 runs Gradle; core/1.21.1 outputs target Java 21, and 26.3 permits Java 25. Legacy Fabric uses official mappings and remapping Loom; unobfuscated 26.3 uses non-remapping Loom and ordinary implementation dependencies.

JUnit 6 and google-java-format 2 are build-only upgrades. The formatter uses its new layout engine with non-whitespace cleanups disabled; no JUnit 5 compatibility layer is kept.

Bend/Lean are build-only. [Proof setup](../../tools/setup_proofs.py) verifies downloaded archives independently of sibling checkouts. [Proof checks](../../tools/check_proofs.py) require separate kernel and bounds verdicts; broken precedence must fail.

Java vectors and native execution have separate evidence. No JVM bridge or proof runtime is shipped.

[The workflow configuration](../../mod-workflows.json) pins the shared checks; [target data](../../gradle/minecraft-targets.json) defines the four game/loader targets used by Gradle and distribution verification. [Verification](verification.md) records actual runs.

Renovate configuration does not establish that the external bot has repository access. Review artifacts and successful builds do not publish automatically.

Trivy covers resolved core/test libraries and source secrets, not the complete game/loader/resource installation. Review actual applicability before adding a narrow, expiring exception; do not copy another repository's exclusions. [Security](../../SECURITY.md) explains private reporting.

## Native resources and renderer hooks

These implementation details are update checkpoints, not installation instructions. Preserve target-specific conditions until replacement behavior is established.

### Resources and reload

Lootr 1.21.1 uses `lootr_barrel_unopened`, `lootr_barrel_unopened_open`, `lootr_opened_barrel`, and `lootr_opened_barrel_open`; 26.3 removes the `lootr_` prefix. Keep target maps. Player-looted material and physical-open state are independent.

The reload mixin targets `ReloadableResourceManager.createReload` for client resources only. Native KnownPack identities are `fabric`/`lootr` on 1.21.1, `vanilla`/`lootr` under 26.3 Fabric resource-loader-v1, and `neoforge`/`mod/lootr`. Unknown or same-name foreign packs keep explicit resources. Recheck overlays, filters, parser behavior, and ownership on updates.

Source runs need core on the runtime classpath as well as embedded in the product.

### Model and lighting adapters

Lootr 26.3 shares a model across ordinary and copper states. Startup inspects the native class-byte shapes without resolving client classes on a server. Ordinary CEM is admitted only for the exact field/constructor/state/context/root-map signatures and all three native model reads.

Non-ordinary states retain independent effective native parts.

Motion, materials, and submission remain Lootr's.

Unknown ABI refuses adaptation rather than modifying copper or accepting foreign renderer subclasses.

NeoForge 1.21.1's physical-open wrapper points its modern branches at closed leaves. When Styled supplies open leaves, only those two parent references are redirected; old/vanilla and foreign wrapper owners remain intact. Fabric 1.21.1 and 26.3 select their open leaves without that rewrite.

Legacy barrel lighting admits the inspected five-child wrappers.

A generated-model marker follows plain cuboids through bake; it grants no gameplay/state authority. NeoForge delegates three-argument AO choice to the selected generated child. Fabric keeps the selected native model/renderer and substitutes only a renderer-owned AO-off material where required.

Foreign/old/vanilla branches retain their lighting. Unknown layouts keep native policy and report unavailable adaptation.

Recheck descriptors, finality, branch order, config conditions, AO extension, and Fabric material storage/local captures on updates. Fabric 1.21.1 needs `fabric-renderer-api-v1`. Modern parts already carry lighting metadata and use no legacy lighting mixin.

Repeat affected native bake/mip, marker/wrapper, scene, item, transition, retirement, and selected Sodium/Iris cases; shared geometry does not eliminate section rebuilds. [Barrel rendering](barrels.md) describes the rendering invariants and cache lifetime.

### External class-file and parser ABI

Minecraft 26.3's JOML 1.10.9 combines a Java 1.2 class header with Java 8 annotations. Java 25 reports an external class-file warning when completing native `VertexConsumer`; modern modules disable only `classfile` lint, retain other lint checks and `-Werror`, and never rewrite the supplied JAR. Reassess the narrow exception when the game changes it.

Gson is compile-only at the 1.21.1 ABI baseline, 2.10.1, and never bundled. Core tests also use each native runtime, including 26.3's Gson 2.14.0. The bounded streaming parser avoids reflective object construction.

A newer test library does not qualify a newer-only API. Error-prone annotations support modern test class-file metadata, not product runtime dependencies.

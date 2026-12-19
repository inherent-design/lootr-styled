# Lootr: Styled

Complete focused changes end to end and preserve unrelated work. Use Lootr: Styled as the display name, `lootr-styled` for the repository/artifact, `lootr_styled` for mod/resource IDs, and `design.inherent.lootr_styled` for Java packages. Code is Apache-2.0; artwork and rigs retain separate terms under [NOTICE](NOTICE).

Start with [Development](docs/developers/development.md) and the relevant guide in the [README index](README.md#further-reading-and-participation).

Avoid competing full explanations of a contract; rare linked reminders can supply context. Preserve the distinct provenance of developer contracts, verification, and checkpoints. Inspect the actual source, metadata, and current state before correcting claims or removing a dependency.

## Product boundaries

Keep loader-independent policy/profile/geometry code in `core/`, shared client services in `minecraft-common/`, version integration in `minecraft-1_21_1/` and `minecraft-26_3/`, and thin Fabric/NeoForge entries. Target only those two game versions on both loaders. Preserve Lootr IDs, native gameplay, per-player material state, and normal lid motion.

Adapt supported effective vanilla models/rigs before explicit Lootr-specific profile overrides. Publish no vanilla model override, and bundle no replacement chest geometry. Models, Artwork, and Auto/Off adaptation remain independent.

Default supplies the selected barrel geometry/artwork; Inherit resource packs retains installed resources, and explicit Lootr pack overrides keep precedence. Follow [Profiles](docs/profiles.md), [Architecture](docs/developers/architecture.md), and [Barrel rendering](docs/developers/barrels.md) for exact contracts and budgets.

Texture-only coverage for item frames, shulkers, pots, and suspicious blocks must preserve Lootr models, decorations, physical animation, and brushing stages. Derive Default palette corrections only from recognized installed native images; retain explicit pack overrides and inherit unknown images. Do not bundle upstream texture pixels or imply new preview subjects or renderer bridges from texture support.

Do not introduce a server style protocol, remote resource fetching, executable profile metadata, or gameplay authority. Preserve foreign namespaces and independently owned pack resources. Do not copy restricted artwork, donor rigs, upstream binaries, or decompiled implementations into the product. Accepted artwork needs provenance and applicable permission.

Keep pending preview inputs out of public/base/source artifacts and public history; retain provenance without claiming a clean-room process.

## Settings and interface

re:form owns controls, navigation, retained drafts, review/conflicts, and persistence infrastructure. Styled owns its file representation, profile validation, compilation, exports, and application timing. Keep one document binding, draft, history, and save path across views; no comparison backend or widget-owned second draft.

Preserve requested IDs, inactive choices, invalid raw values, and declared fallbacks. Missing, empty, unavailable, explicit false, and unknown observations differ. Saved does not imply applied.

Reload must identify its consumed source revision and generated resource identity. Keep costly compilation/export explicit, cancellable, and outside ordinary paint/search; use cached metadata and immutable published runtime data.

Match controls to the complete domain, precision, units, ranges, and sentinels. Do not narrow valid input to fit a layout or silently clamp/truncate it.

Attribute coupled failures through structured primary/related fields. Friendly titles cannot change IDs, enum values, codecs, or field order. Request a shared presentation API for a real gap rather than changing serialization or adding a private renderer.

Follow [Interface writing](docs/developers/interface.md): effect-named actions, consistent captions, quiet routine facts, retained actionable errors, preserved drafts/focus, and text alongside visual cues. Keep typed diagnostic codes and machine output stable. An uncertain write requires inspection before retry; cancellation is not rollback or proof that work stopped. An OS-open receipt does not prove another application displayed anything.

Aim for five or six words per routine help sentence, without cutting necessary conditions or recovery. Use host then feature when settings actually span hosts. For this client-only mod, prefer direct feature/task pages or meaningful concern then feature grouping. Identify named integrations where it helps discovery; do not add singleton mod/host wrappers merely to copy another project. Keep one native route per task and the original settings owner. Keep ordinary help stable and put availability in the original status and Information surfaces.

## Dependencies and checks

Follow [Runtime admission](docs/developers/runtime-admission.md) and [Dependencies](docs/developers/dependencies.md). Exact build hashes, bounded stable admission/qualifiers, and installed pack selections remain separate. Change the manifest, four loader declarations, early guard, tests, and relevant guidance coherently. Future admitted patches remain attempted until tested; never admit an unknown suffix or sibling development build by inference.

re:form is mandatory. Optional fallback must be coherent before effects and cannot hide linkage, injection, VM/resource, persistence, or uncertain-publication failures. Preserve requested/saved choices rather than writing Off to manufacture success. An apparently unused direct API can remain an upstream runtime prerequisite.

Keep shared CI/tooling configuration in `mod-workflows.json` and target definitions in `gradle/minecraft-targets.json`. Upgrade the full tooling SHA explicitly, regenerate wrappers, and retain product-specific verification. Provider delivery promotes existing published GitHub files; it does not change project-page settings. Keep draft preparation separate from publication authority.

Run meaningful checks for changed boundaries. Java parsing, formal models, artifact inventories, native behavior, visual review, and installed-pack evidence are separate. Do not weaken assertions or infer rendering from four-target compilation. Read `bend guide` before editing Bend; no proof runtime/JVM bridge is shipped. [Native checks](docs/developers/native-checks.md) and [Verification](docs/developers/verification.md) own procedures and results.

## Documentation and operations

Keep the main checkout at `~/production/mc/lootr-styled/main`. When a task needs another branch and worktree, place its checkout beside `main` under `~/production/mc/lootr-styled/`, using a descriptive task name. Do not scatter worktrees across other directories; preserve unrelated work and verify completion before pruning finished branches or checkouts.

Write concise, factual, unwrapped Markdown and use the repository formatter. Keep player, creator, and developer contexts clear; introduce technical detail when the reader needs it.

Use one to four sentences per ordinary paragraph, usually about two. Give context and relationships in prose, parallel choices or steps in natural lists, and meaningful requirements or comparisons in tables; do not fill an empty Setup cell with a component description.

Keep current guidance evergreen, preserving versions for actual requirements, pins, migration, and historical evidence. Keep attribution accessible and preserve useful public links.

Put lasting review findings in the relevant guides; keep temporary run status and personal checkpoints out of maintained procedures. Use Moment for the adopted personal intent and one continuation, without creating duplicate manuals or backlogs.

Keep private IDs, machine paths, and accounts out of tracked docs. For a selected multi-document rewrite, maintain a compact checklist and finish each file's rewrite, source/reader assessment, and revision before the next; a source-backed no-change result is valid.

Retain useful commands, exact inputs, failures, results, and limits before removing owned disposable runs. Preserve authored inputs, shared fixtures, Git metadata, worlds, and recovery evidence. Follow conventional commits with proportionate bodies; no mandatory narrative or test-count target applies.

This file grants no publication, push, personal-instance synchronization, or world operation. Coordinate actual overlapping writers and graphical access through re:desktop when available; stop on human pause or lost access. Headless checks need no desktop reservation. Scope documentation-only validation to relevant formatting, links/anchors, examples, and metadata rather than replaying unrelated builds or native matrices.

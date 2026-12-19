# Profiles

Start with the [README](../README.md#choose-and-preview-an-appearance) for first use or [Appearance](appearance.md) for combinations and preview controls. This page covers profile operations, then the file and resource reference.

A profile can supply Models, Artwork, or both. Use Appearance to edit selections, Fresh Objects for the optional chest-model adaptation, and Profiles to browse or try profiles; the [first-profile guide](creators/first-profile.md) walks through an editable copy.

## Choose an appearance

| Field         | Meaning                                                        | Default                          |
| ------------- | -------------------------------------------------------------- | -------------------------------- |
| Enabled       | Enable Styled's resource presentation                          | On                               |
| Models        | Select supported geometry and rig declarations                 | Default (`lootr_styled:default`) |
| Artwork       | Select textures independently of Models                        | Default (`lootr_styled:default`) |
| Fresh Objects | Adapt supported optional chest models                          | Auto (`AUTO`)                    |
| Pot textures  | Adapt compatible installed pot-base artwork under Default trim | Auto (`AUTO`)                    |

Default supplies Styled's barrel shape and artwork. Inherit resource packs follows installed resources; choosing Artwork does not select a model or enable an optional animation adapter.

Missing or invalid Models and Artwork choices fall back independently, retaining their requested IDs. Read Details for the fallback reason.

Changing an Appearance selector changes that field in the draft. In Profiles, **Try for Models** and **Try for Artwork** preview the inspected profile without selecting it.

**Select for Models** and **Select for Artwork** change their corresponding field. Search, focus, and inspection do not select a choice; you can also enter a profile ID that is not currently available.

## Save, apply, and recover

These actions have different effects:

- **Save settings:** writes the draft without applying an appearance
- **Save and reload resources:** saves, requests reload, and checks the resulting resource generation
- **Defaults:** puts declared defaults into the draft
- **Reload saved:** reads the saved file, retaining a dirty draft for conflict review
- **Reload resources:** reads saved settings and current profiles without saving the draft
- **Retry reload:** retries the identified saved revision without another write
- **Inspect resources:** shows selected profiles, fallbacks, sources, and the retained reload result

Saving checks the captured file revision and replaces the file atomically. Invalid on-disk settings remain untouched; external changes require conflict review, and resolving the draft does not save automatically.

A confirmed save survives a later reload failure. If the source changed or the save/application outcome is uncertain, inspect the file and result before retrying; profiles remain browsable while styling is disabled.

### Selection and input ownership

All views share one settings draft and history. Revert restores the values observed when editing began; Defaults uses the declared defaults.

Undo and Redo include fields hidden by the current view. Navigation does not save or apply settings; visible previews prepare when their required inputs are available.

Setting facts show client applicability and the need to reload resources. **Document actions → Setting fact labels** changes re:form's presentation preference, rather than Styled settings.

Information shows the same observations with detail. Unsaved changes refers to a field's draft; saved values, pending reload, and observed running appearance remain distinct.

### Settings imports

**Import…** in Document actions imports a settings draft, not a profile. **Document value JSON** contains the five value fields without the saved file's `format` header; **Versioned JSON document** wraps those values in re:form's schema envelope.

Older imports without `potTextures` use Auto for that added field. The saved format-1 file is not inferred as either import format.

**Preview import** inspects the input; **Stage draft** changes only the draft and can retain invalid values for repair. Undo restores the complete earlier draft.

## Local profiles and exports

This section is for creating or moving profile files. Local descriptors live at `config/lootr_styled/<slug>/profile.json`, with ID `lootr_styled_local:<slug>`.

Referenced resources belong under `<slug>/assets/<namespace>/<path>`; a missing local resource can resolve from installed resources. The `lootr_styled` and `lootr_styled_local` profile namespaces are reserved, while Inherit resource packs has the stable ID `lootr_styled:vanilla`.

The seeded `default/` is an empty editable inherited profile, separate from built-in Default. Seeding does not overwrite existing files, including invalid content, or create a settings file.

Local discovery examines at most 256 root entries and 64 profile candidates. Reload discovers them; containers do not rescan the folder while rendering.

To create a minimal inherited profile, save this as `config/lootr_styled/my_profile/profile.json`:

```json
{
  "format": 1,
  "title": "My inherited profile",
  "models": {},
  "artwork": {}
}
```

Reload resources to discover it. Select `lootr_styled_local:my_profile` for the desired role and save/reload to apply it. Empty mappings inherit lower resources; they do not copy another profile's selection.

**Export barrel model** creates `exported-default/` once, with four complete Default state models, native texture slots, and no artwork. Rename or remove that owned geometry copy before exporting again.

**Export editable artwork** creates `artwork-copy/`, then numbered copies without replacing edits. It captures the twelve chest/barrel images, available additional container images, valid image metadata, and extra barrel textures with flattened model bindings. For auxiliary barrel edits, select the copy under Models as well as Artwork.

Rigs are not exported. `SOURCES.json` retains pack names and original hashes; licenses still apply.

Capture and validation finish before export creates files, and `profile.json` is written last. An interrupted copy may contain files without a usable descriptor; inspect it before retrying.

Export uses the same input/pixel budgets as compilation and captures the active resources, so reload the intended appearance first. **Open profiles folder** locates the copy for editing; export does not distribute it.

## File and resource reference

The following sections describe descriptor formats and developer-facing resource rules. Use the creator guides for the ordinary editing and sharing procedure.

### Metadata format 1

Resource-pack descriptors live at `assets/<namespace>/lootr_styled/profiles/<path>.json` and resolve to `<namespace>:<path>`. The source adapter supplies identity; metadata cannot rename itself. Native overlays and priority still apply, including target-specific overlays.

`format` is required and must be integer 1. `title` is optional and defaults to the source identity; a title does not replace saved IDs. `models` and `artwork` default to empty maps. Mapping keys and values are complete resource IDs, including category and extension.

This descriptor illustrates a **1.21.1 model mapping**. It requires the author to supply the referenced `example:models/barrel.json` model and its resources:

```json
{
  "format": 1,
  "title": "Woodland",
  "models": {
    "lootr:models/block/lootr_barrel_unopened.json": "example:models/barrel.json"
  }
}
```

Unknown/duplicate properties or targets, coercion, trailing JSON, invalid UTF-8, escaping references, and unsupported categories are refused. Metadata references resources rather than embedding images or model documents. Model paths end in `.json`, `.jem`, or `.jpm`; artwork paths end in `.png` or `.png.mcmeta`. Accepted extensions do not establish renderer support.

Metadata allows 256 KiB, 128 mappings across both maps, titles of 160 Unicode code points, and resource IDs of 256 characters. IDs reject empty or traversing segments.

The reader consumes at most the metadata limit plus one byte and leaves the caller's stream open. Parsed values retain immutable ordered maps.

Catalogue counts describe declarations, not validated or applied assets; missing counts remain unknown. Browsing uses cached metadata without compiling a profile.

### Settings file

`config/lootr_styled/settings.json` is a different format 1 document, limited to 16 KiB. Its complete defaults are:

```json
{
  "format": 1,
  "enabled": true,
  "models": "lootr_styled:default",
  "artwork": "lootr_styled:default",
  "freshObjects": "AUTO",
  "potTextures": "AUTO"
}
```

`format` is required; omitted value fields use declared defaults. Fresh Objects and Pot textures each offer `AUTO` and `OFF`.

The known legacy Fresh Objects value `ON` loads/imports as `AUTO` without an automatic file write; other unknown values remain invalid. This saved file is distinct from document-value JSON used by Import….

### Additional artwork targets

Artwork profiles accept these texture-only slots alongside chest/barrel images. Use the exact target for your game; each value points to the profile's PNG resource. A matching `.png.mcmeta` mapping requires its PNG in the same profile and passes the same image/frame validation.

| Appearance               | Minecraft 1.21.1 target                           | Minecraft 26.3 target                                 |
| ------------------------ | ------------------------------------------------- | ----------------------------------------------------- |
| Shulker, unlooted        | `lootr:textures/shulker.png`                      | `lootr:textures/entity/shulker_box/normal.png`        |
| Shulker, looted          | `lootr:textures/shulker_opened.png`               | `lootr:textures/entity/shulker_box/normal_opened.png` |
| Pot, intact              | `lootr:textures/entity/loot_pot.png`              | `lootr:textures/entity/pot/normal.png`                |
| Pot, looted/broken       | `lootr:textures/entity/loot_pot_open.png`         | `lootr:textures/entity/pot/normal_opened.png`         |
| Frame, unlooted          | `lootr:textures/block/gold_planks.png`            | Same                                                  |
| Frame, looted            | `lootr:textures/block/silver_planks.png`          | Same                                                  |
| Suspicious sand, spent   | `lootr:textures/block/suspicious_sand_open.png`   | Same                                                  |
| Suspicious gravel, spent | `lootr:textures/block/suspicious_gravel_open.png` | Same                                                  |

Frame wood textures also supply Lootr particle colors: gold affects chests, shulkers, and copper chests on Minecraft 26.3. These slots add no model mappings; pot decorations and archaeology stages remain inherited.

Partial profiles can replace one image while unspecified targets keep their lower resources. [Container coverage](appearance.md#container-coverage) explains the renderer and state boundaries.

Default corrects recognized native frame palettes and applies the shared trim lighting to both shulker and pot loot states at resource compilation. With Pot textures set to `OFF`, other pixels and alpha remain unchanged. `AUTO` can transfer compatible installed vanilla pot-base artwork beneath the trim; [Pot textures](appearance.md#pot-textures) describes its limits.

Explicit Lootr textures take precedence over these corrections; missing or changed native inputs inherit unchanged with a diagnostic. Inherit resource packs publishes none of them.

### Resource precedence and containment

Explicit selected mappings win their slots. During automatic inheritance and built-in Default, effective Lootr-specific resources outside the native Lootr pack take precedence over generated defaults. Native ownership comes from loader metadata, not filenames or byte equality. Partial profiles retain lower-resource fallback; aggregate input exhaustion refuses the complete generated layer.

Matching Default barrel artwork uses packed maps. An explicit image override, even with equal bytes, selects native side/top/bottom UVs on the same shape. Missing/refused packed artwork must not reveal a hidden Default skin. [Barrel rendering](developers/barrels.md) describes state and UV behavior.

Plain barrel JSON supports bounded parent chains and cuboids. Parents resolve before child texture-variable validation. Executable model loaders are not admitted.

Referenced local textures receive private generated IDs; no vanilla output override is published. PNG bounds and animation metadata must validate before publication.

Local reads reject observed links, traversal, containment changes, and edited input. Anchored directory reads are used where available; the portable path checks compare components and identity before/after capture. Referenced bytes are rehashed before publication.

The game-owned config directory is trusted; these checks are not a sandbox against a hostile process mutating it as the same user.

Server datapack style associations and synchronization, emission, and remote/executable profile metadata are not implemented. Valid metadata does not grant permission to redistribute artwork. [NOTICE](../NOTICE) and the source manifests record bundled sources and terms; local previews awaiting permission must remain out of public artifacts.

### Resource limits

These are Styled's intake/output limits, not Minecraft format maxima. [Preview budgets](developers/architecture.md#preview-budgets) are separate.

| Boundary                       | Maximum      |
| ------------------------------ | ------------ |
| Resource lookups               | 256          |
| Input bytes per resource       | 2 MiB        |
| Total input                    | 16 MiB       |
| Model-parent levels            | 32           |
| Cuboids per model              | 1,024        |
| Texture variables              | 128          |
| PNG width or height            | 4,096 pixels |
| Decoded pixels per compilation | 16,777,216   |
| Generated resources            | 256          |
| Generated output               | 16 MiB       |

### Chest rigs

| Target | Ordinary                                  | Trapped                                           |
| ------ | ----------------------------------------- | ------------------------------------------------- |
| 1.21.1 | `minecraft:emf/cem/lootr_lootr_chest.jem` | `minecraft:emf/cem/lootr_lootr_trapped_chest.jem` |
| 26.3   | `minecraft:emf/cem/lootr_chest.jem`       | `minecraft:emf/cem/lootr_trapped_chest.jem`       |

These are Lootr-specific EMF identities, not vanilla overrides. Explicit selected mappings win their slots, and effective Lootr-specific pack resources stay above automatic adaptation.

Otherwise Auto reads effective vanilla `chest.jem` or `trapped_chest.jem` under `emf/cem/`, then `optifine/cem/`. Unknown layouts or unsupported metadata use native fallback; Off keeps native parts and lid motion without disabling explicit Lootr overrides.

The native 64×64 material contract must qualify. Geometry and UVs stay unchanged; arbitrary texture rebinding or renderer code is not admitted.

Attachment names map `base` to `bottom` and `knob` to `lock`, with matching animation references remapped without renaming arbitrary IDs or text. Relative JPM dependencies become private target-specific resources; missing files, cycles, oversized expanded graphs, and unsupported geometry report fallback.

Rig input permits 64 distinct references, depth 32, 2,048 cuboids, and expanded graph cost 4,096. Repeated edges consume expanded cost even when bytes are memoized. [Dependencies](developers/dependencies.md#optional-resources-and-coupled-updates) lists optional version requirements and update checks.

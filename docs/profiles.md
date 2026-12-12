# Profiles

Start with the [README](../README.md#choose-and-preview-an-appearance) for first use, [appearance guidance](appearance.md) for combinations, and the [first-profile procedure](creators/first-profile.md) for an editable copy. This reference describes formats, limits, precedence, and operations. Use Appearance to edit settings and Profiles to browse or try catalogue entries. A profile can supply model mappings, artwork mappings, or both. Trying an entry does not select or save it.

## Choose an appearance

| Field         | Meaning                                        | Default                          |
| ------------- | ---------------------------------------------- | -------------------------------- |
| Enabled       | Enable Styled's resource presentation          | On                               |
| Models        | Select supported geometry and rig declarations | Default (`lootr_styled:default`) |
| Artwork       | Select textures independently of Models        | Default (`lootr_styled:default`) |
| Fresh Objects | Attempt supported optional resource adaptation | Auto (`AUTO`)                    |

Default contributes complete Lootr-specific barrel geometry and bundled artwork. Inherit resource packs, `lootr_styled:vanilla`, follows installed resources. Artwork alone does not select a model or enable animation adaptation. Missing or invalid Models and Artwork choices fall back independently while retaining the requested IDs; Details explains the fallback.

Appearance's native lists stage only the selected field. Profiles has separate **Try for Models** and **Try for Artwork** actions for previewing the inspected profile without selecting it. **Select for Models** or **Select for Artwork** changes the corresponding field in the retained draft. Search, keyboard focus, and inspection alone do not stage a choice. Manual IDs remain editable even when the catalogue cannot resolve them.

## Save, apply, and recover

| Action                    | Effect                                                                        |
| ------------------------- | ----------------------------------------------------------------------------- |
| Save settings             | Persist the draft without reloading resources                                 |
| Save and reload resources | Persist, request reload, and verify the resulting generation                  |
| Defaults                  | Load declared appearance defaults into the draft                              |
| Reload saved              | Read the saved source; retain a dirty draft for conflict review               |
| Reload resources          | Read saved settings and current profiles without saving the draft             |
| Retry reload              | Retry application of the identified saved revision without another write      |
| Inspect resources         | Inspect selected profiles, fallbacks, sources, and the retained reload result |

Saving checks the captured source revision and uses atomic replacement. Invalid on-disk settings remain untouched. An external edit requires conflict review; resolving the draft does not save automatically. A confirmed save survives a later reload failure. If the saved source changes or an application/write outcome is uncertain, inspect the current file and result before retrying. The catalogue remains available while styling is disabled.

### Selection and input ownership

One document, draft, history, and save path serve all views. Revert restores the editor's observed starting values; Defaults uses the declared defaults. Undo and Redo include fields hidden by the current view. Navigation does not save or apply settings. A visible preview admits its initial preparation automatically when the draft and resources are available.

Quiet facts identify client applicability and Reload resources timing. Document actions → Setting fact labels changes re:form's presentation preference, not Styled settings. Information exposes the same captured observations. Unsaved changes refers to that field's draft; saved, pending reload, and observed running appearance remain distinct. Fact callbacks use cached observations, with no file reads during painting or invented active optional rig.

### Settings imports

Import… in Document actions imports a settings draft, not a profile. Document value JSON reads the four value fields without the native `format` header; Versioned JSON document uses re:form's schema envelope. The saved format 1 file is not inferred as either import format. Preview import inspects the source; Stage draft changes only the draft and can retain invalid input for repair. Undo restores the complete earlier draft.

## Local profiles and exports

Local profiles live at `config/lootr_styled/<slug>/profile.json`. A slug resolves to `lootr_styled_local:<slug>`. Dependencies belong under `<slug>/assets/<namespace>/<path>`; a missing local resource can resolve from installed resources. The `lootr_styled` and `lootr_styled_local` profile namespaces are reserved.

The seeded `default/` is an empty editable inherited profile, separate from built-in Default. Seeding never overwrites an existing file, including an invalid draft, and does not create settings. A local read scope examines at most 256 root entries and 64 profile candidates. Reload discovers profiles without per-frame or per-container analysis.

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

**Export editable artwork** creates `artwork-copy/`, then numbered copies without replacing edits. It captures twelve active Lootr PNGs, valid image metadata, and extra barrel textures with flattened model bindings. For auxiliary barrel edits, select the copy under Models as well as Artwork. Rigs are not exported. `SOURCES.json` retains pack names and original hashes; licenses still apply.

Capture and validation complete before export creates files; `profile.json` is published last. An interrupted copy may contain files but cannot be used as a profile without that descriptor. Inspect it before retrying. Export uses the same input/pixel budgets as compilation and reads the active resource stack, so reload an appearance before exporting it. Open profiles folder locates the copy for editing; exporting does not distribute it.

## Metadata format 1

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

Metadata is limited to 256 KiB, 128 mappings across both maps, readable titles of 160 Unicode code points, and resource IDs of 256 characters. IDs refuse empty/traversing segments. The stream reader consumes at most the metadata limit plus one byte and leaves the caller's stream open; values capture immutable ordered maps. Catalogue counts describe declarations, not valid/applied assets. Missing counts remain unknown rather than zero. Browsing reads cached metadata without compiling a profile.

## Settings file

`config/lootr_styled/settings.json` is a different format 1 document, limited to 16 KiB. Its complete defaults are:

```json
{
  "format": 1,
  "enabled": true,
  "models": "lootr_styled:default",
  "artwork": "lootr_styled:default",
  "freshObjects": "AUTO"
}
```

`format` is required; omitted value fields use declared defaults. Fresh Objects offers `AUTO` and `OFF`. Known legacy `ON` values load/import as `AUTO` without an automatic file write. Unknown values remain invalid. Use the editor for ordinary changes; this file representation is not the import view's document-value JSON.

## Additional artwork targets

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

The frame wood textures also supply Lootr particle colors; the gold slot affects chest/shulker particles and, on 26.3, copper-chest particles. These slots do not admit additional model mappings. Pot decorations and archaeology stage models remain inherited. [Container coverage](appearance.md#container-coverage) describes each renderer and state boundary. Partial profiles can replace one image; unspecified targets keep their lower resources.

Default retains the existing pot and unlooted-shulker artwork. It corrects recognized native frame and looted-shulker palettes at resource compilation, preserving other pixels and alpha. Explicit Lootr-specific textures stay above these corrections; missing or changed native inputs inherit unchanged with a retained diagnostic. Inherit resource packs publishes none of these corrections.

## Resource precedence and containment

Explicit selected mappings win their slots. During automatic inheritance and built-in Default, effective Lootr-specific resources outside the native Lootr pack take precedence over generated defaults. Native ownership comes from loader metadata, not filenames or byte equality. Partial profiles retain lower-resource fallback; aggregate input exhaustion refuses the complete generated layer.

Matching Default barrel artwork uses packed maps. An explicit image override, even with equal bytes, selects native side/top/bottom UVs on the same shape. Missing/refused packed artwork must not reveal a hidden Default skin. [Barrel rendering](developers/barrels.md) describes state and UV behavior.

Plain barrel JSON supports bounded parent chains and cuboids. Parents resolve before child texture-variable validation. Executable model loaders are not admitted. Referenced local textures receive private generated IDs; no vanilla output override is published. PNG bounds and animation metadata must validate before publication.

Local reads reject observed links, traversal, containment changes, and edited input. Anchored directory reads are used where available; the portable path checks compare components and identity before/after capture. Referenced bytes are rehashed before publication. These checks are not a sandbox against a hostile same-user filesystem mutator. The game-owned config directory is trusted.

Server datapack style associations and synchronization, emission, and remote/executable profile metadata are not implemented. Valid metadata does not grant permission to redistribute artwork. [NOTICE](../NOTICE) and the source manifests record bundled sources and terms; local previews awaiting permission must remain out of public artifacts.

## Resource limits

Compilation permits 256 resource lookups, 16 MiB total input, 2 MiB per resource, 32 model-parent levels, 1,024 cuboids per model, and 128 texture variables. PNGs allow 4,096 pixels per axis and 16,777,216 decoded pixels per compilation. Generated output independently permits 256 resources and 16 MiB. These are product intake bounds, not native format maxima. [Preview budgets](developers/architecture.md#preview-budgets) are a separate admission boundary.

## Chest rigs

| Target | Ordinary                                  | Trapped                                           |
| ------ | ----------------------------------------- | ------------------------------------------------- |
| 1.21.1 | `minecraft:emf/cem/lootr_lootr_chest.jem` | `minecraft:emf/cem/lootr_lootr_trapped_chest.jem` |
| 26.3   | `minecraft:emf/cem/lootr_chest.jem`       | `minecraft:emf/cem/lootr_trapped_chest.jem`       |

These are Lootr-specific EMF identities, not vanilla output overrides. Explicit selected mappings win their slots; effective Lootr-specific pack resources stay above automatic adaptation. Otherwise Auto reads effective vanilla `chest.jem` or `trapped_chest.jem` under `emf/cem/`, then `optifine/cem/`. Unknown layouts or unsupported metadata use the declared native fallback; Auto cannot force unavailable support. Off retains native parts and lid motion while leaving explicit Lootr overrides independently owned.

The native 64×64 material contract must qualify. Geometry and UVs remain unchanged; arbitrary texture rebinding or renderer code is not admitted. Native attachment names map `base` to `bottom` and `knob` to `lock`, with matching animation references remapped without renaming arbitrary IDs/text. Relative JPM dependencies become private target-specific resources. Missing files, cycles, oversized expanded graphs, and unsupported geometry report fallback.

Rig input permits 64 distinct references, depth 32, 2,048 cuboids, and expanded graph cost 4,096. Repeated edges consume expanded cost even when bytes are memoized. [Dependencies](developers/dependencies.md#optional-resources-and-coupled-updates) lists optional version requirements and update checks.

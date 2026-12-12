# Install and share a profile

A local editing folder and a profile supplied by a resource pack use different IDs. Neither is a settings-import file.

| Where the descriptor lives                                                       | Profile ID                        |
| -------------------------------------------------------------------------------- | --------------------------------- |
| `config/lootr_styled/example_wood/profile.json`                                  | `lootr_styled_local:example_wood` |
| `assets/example/lootr_styled/profiles/wood.json` inside an enabled resource pack | `example:wood`                    |

Reload resources to discover the profile, then select it for Models or Artwork and use **Save and reload resources**. Installing or enabling its pack does not select it for you.

The `lootr_styled` and `lootr_styled_local` namespaces are reserved for built-in and local profiles. Use your own namespace when publishing a pack.

## Move a local editing copy

Move the complete editing-copy folder, including `profile.json`, `assets/`, and `SOURCES.json`. Choose a new local folder name rather than overwriting another profile.

The receiving game must support the mapped texture/model paths and layouts. Renaming a folder does not convert artwork or geometry between game targets.

An editable export contains the resources captured from the applied appearance. It is a local copy, not a complete resource-pack archive; review the source terms before distributing any included assets.

## Author a selectable resource pack

Use a creator-owned namespace, such as `example`, for source artwork and profile descriptors. For example, put textures under `assets/example/textures/` and map the corresponding Lootr targets to them.

Include every referenced model parent, texture, rig, and other required resource. Add valid pack metadata and any overlays needed by your game target; [Minecraft's pack format](https://minecraft.wiki/w/Resource_pack) and Styled's [profile format](../profiles.md#metadata-format-1) are separate contracts.

This descriptor fragment targets an ordinary unlooted chest on Minecraft 1.21.1. It needs an actual `assets/example/textures/chest/wood.png`, pack metadata, source permission/credits, and mappings for any other appearances you intend to replace.

```json
{
  "format": 1,
  "title": "Wood chest",
  "artwork": {
    "lootr:textures/chest.png": "example:textures/chest/wood.png"
  }
}
```

On Minecraft 26.3, that target is `lootr:textures/entity/chest/normal.png`. Changing the path alone does not make a pack work on both versions; preserve the intended looted/trapped variants and test every target you support.

Avoid unconditional `assets/lootr/` overrides when the appearance should be selectable. First check that enabling the pack without selecting its profile leaves Lootr unchanged, then select it and inspect the result without your local editing folder present.

## Keep credits and permissions

Sharing does not relicense the source artwork or models. Retain notices, modification history, and required attribution; [NOTICE](../../NOTICE) separates code and artwork terms.

Styled exports editing copies, rather than ready-made packs for redistribution. Keep the provenance files with those copies while preparing a pack.

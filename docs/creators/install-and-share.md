# Install and share a profile

A local editing folder and a selectable resource-pack profile use different identities. Neither a profile nor its artwork is a settings-import file.

| Placement                                                                        | Profile ID                        |
| -------------------------------------------------------------------------------- | --------------------------------- |
| `config/lootr_styled/example_wood/profile.json`                                  | `lootr_styled_local:example_wood` |
| `assets/example/lootr_styled/profiles/wood.json` inside an enabled resource pack | `example:wood`                    |

Reload resources to discover a profile, select it for Models or Artwork, then use Save and reload resources to apply it. Installing or enabling resources does not select the profile for you. The built-in `lootr_styled` and local `lootr_styled_local` namespaces are reserved.

## Move a local editing copy

Move the whole copied folder, including `profile.json`, assets, and provenance. Use a new local slug instead of overwriting another profile. The receiving game version must support the mapped target paths and geometry; renaming a folder does not convert an older target's model/texture layout.

An editable export contains the native resource paths captured during export. It is not a complete resource-pack archive. Review all source terms before distributing copied assets, even when export succeeded.

## Author a selectable resource pack

Use a creator-owned source namespace such as `example`. Put source artwork under `assets/example/textures/...` and map the actual Lootr texture target to it in the profile descriptor. Resolve every model parent, texture, rig, and other transitive reference. Add valid pack metadata and any game-specific overlays for the intended target. [Minecraft's resource-pack format](https://minecraft.wiki/w/Resource_pack) and the [profile reference](../profiles.md#metadata-format-1) cover the two separate formats.

The following is only a **1.21.1 descriptor fragment**, not a runnable pack. It requires an actual `assets/example/textures/chest/wood.png`, complete metadata, applicable source credits/permission, and mappings for any other intended states:

```json
{
  "format": 1,
  "title": "Wood chest",
  "artwork": {
    "lootr:textures/chest.png": "example:textures/chest/wood.png"
  }
}
```

For 26.3, the corresponding ordinary target is `lootr:textures/entity/chest/normal.png`; changing that path alone does not make a pack compatible with both versions. Supply every declared source, preserve intended looted/trapped variants, and test on the actual target.

Avoid unconditional `assets/lootr/...` overrides when the appearance is meant to be selectable. Test that enabling the pack while its profile is unselected leaves Lootr unchanged. Then select the profile and verify its result in a clean matching setup without your local editing folder.

Sharing does not relicense source artwork or rigs. Keep notices, modification history, and required attribution; [NOTICE](../../NOTICE) distinguishes code and artwork terms. There is no general shareable-pack exporter in the current mod. Layer customization and its related export remain separate planned work.

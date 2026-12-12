![Styled containers beside a vanilla chest in a shader-lit Minecraft build](https://raw.githubusercontent.com/inherent-design/lootr-styled/main/docs/images/lootr-artwork-showcase.webp)

# Lootr: Styled

Textures and barrel models for Lootr containers.

Styled provides artwork and barrel models for [Lootr](https://modrinth.com/mod/lootr), designed to complement **Fresh Animations + FA+Objects**. Use the bundled Default appearance, combine it with supported resources from your installed packs, or create your own artwork profile. Styled is a client-side addon; Lootr continues to handle the loot and each player's looted state.

**Models** and **Artwork** are independent. Default supplies barrel geometry, chest/barrel artwork, and matching frame/shulker trim colors. Chest geometry comes from the supported native or installed rig, including supported Fresh Objects rigs. Fresh Animations and FA+Objects are optional; Styled also works without them.

Custom Artwork profiles can also replace pot and spent suspicious-block textures while keeping Lootr's models. [Container coverage](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md#container-coverage) explains inherited artwork, physical states, and limits.

## Requirements

Choose the Styled file for your **Minecraft version and loader** on this page. Add the required dependencies from their project pages, using matching game and loader builds. Follow Lootr's own dependency requirements as well.

| Component                                                     | Required? | Purpose and setup                                                                                                                                                                                  |
| ------------------------------------------------------------- | --------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Lootr                                                         | Yes       | Supplies the containers and loot behavior. Follow its own dependency requirements.                                                                                                                 |
| re:form                                                       | Yes       | Supplies the settings interface; use stable `>=0.8.0 <0.9.0`. Available on [Modrinth](https://modrinth.com/project/reform) and [CurseForge](https://www.curseforge.com/minecraft/mc-mods/re-form). |
| Fresh Animations                                              | Optional  | Part of the intended companion setup. Use compatible EMF/ETF versions and enable the pack.                                                                                                         |
| FA+Objects                                                    | Optional  | Adds the supported object rigs. Install and enable it alongside Fresh Animations, following the extension's requirements.                                                                          |
| Entity Model Features (EMF) and Entity Texture Features (ETF) | Optional  | Required for the Fresh Animations + FA+Objects integration; use matching game/loader builds supported by the packs.                                                                                |

| Minecraft | Loader               | Java | Additional client requirements                                                |
| --------- | -------------------- | ---- | ----------------------------------------------------------------------------- |
| 1.21.1    | Fabric 0.20.1+       | 21   | Matching Fabric API; Lootr's selected Fabric build also requires Cloth Config |
| 1.21.1    | NeoForge 21.1.265+   | 21   | Matching NeoForge mods                                                        |
| 26.3      | Fabric 0.20.1+       | 25   | Matching Fabric API                                                           |
| 26.3      | NeoForge 26.3.0.115+ | 25   | Matching NeoForge mods                                                        |

Styled and its visual integrations belong on your **client**, including when joining a server. Styled supplies no server gameplay changes. re:form development builds and release candidates are refused. [Runtime compatibility](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/runtime-admission.md) explains the version rules and startup diagnosis; a compatible future patch is not automatically a tested version.

For Fresh Animations + FA+Objects, follow the packs' EMF/ETF requirements, use compatible releases, and enable the resource packs. Installing a pack file alone does not enable it. Styled's **Auto** setting adapts supported effective Fresh Objects chest rigs; **Off** disables that automatic adaptation. Missing or unsupported rigs cannot be forced into working by choosing Auto. [Appearance options](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md#fresh-objects) covers setup and fallback.

## Choose your appearance

1. Enter a world and run **`/lootrstyled`**, or open Styled's configuration button in the NeoForge Mods menu.
2. Open **Appearance**. Choose **Models** for shapes and rigs, and **Artwork** for textures.
3. Choose **Default** Artwork for Styled's textures. Choose **Inherit resource packs** for Models to keep your supported installed geometry, or **Default** Models to use Styled's barrel shape too.
4. Inspect the previews, then use **Save and reload resources** to save your choices and apply them. Check the result and an ordinary Lootr container in the world.

Changing Artwork can change a container's textures without changing its shape. Default Models changes barrels; it does not replace chest geometry. Explicit Lootr resources supplied by your packs can take precedence. See [Models and Artwork combinations](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md) for the available choices.

## Compare before applying

![Current Default barrel beside an inherited barrel shape, using the same artwork](https://raw.githubusercontent.com/inherent-design/lootr-styled/main/docs/images/appearance-comparison.png)

**A: Current appearance** prepares automatically from available applied resources, even when the draft is invalid. **B: Selected appearance** shows the valid edited selection when it differs from A. Matching results show A alone. Both panes share the same subject and camera. The image above is a static NeoForge 1.21.1 preview with Default Artwork on both sides, without world lighting or shaders.

- Drag to orbit.
- Hold Shift and drag to pan.
- Hold Shift and scroll to zoom.

Ordinary scrolling moves the surrounding page. Camera buttons and keyboard alternatives appear below the preview. For chests, **Play** runs an opening and closing cycle, **Pause** holds the pose, and **Lid position** chooses a manual pose. **Barrel open** controls a barrel's physical state. **Looted appearance** is separate from either container's physical pose.

Previewing does not save or apply settings. The preview uses isolated inputs rather than a live inventory, and its lighting can differ from the world. Animated textures use their first frame. [Preview controls and limits](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md#loot-appearance-and-physical-pose) explains the state controls and playback.

## Try profiles or make your own artwork

Open **Profiles** and select a row to inspect it. **Try for Models** and **Try for Artwork** preview that profile without selecting it. **Select for Models** and **Select for Artwork** change the corresponding setting in your draft. **Preview my selections** returns to the edited settings. Use **Save and reload resources** when you want to apply them.

For artists, **Export editable artwork** creates a numbered local copy of the applied textures and relevant barrel bindings. Follow the [first-profile guide](https://github.com/inherent-design/lootr-styled/blob/main/docs/creators/first-profile.md) to edit a visible detail, discover the copy, preview it, and apply it. Exporting does not select the copy or grant permission to redistribute its contents. [Installing and sharing profiles](https://github.com/inherent-design/lootr-styled/blob/main/docs/creators/install-and-share.md) covers packaging and permissions; the [profile reference](https://github.com/inherent-design/lootr-styled/blob/main/docs/profiles.md) gives the formats and resource rules.

## If the result looks unchanged

**Save settings** only writes settings. To apply them, use **Save and reload resources**, or **Reload resources** after the desired choices have already been saved. Reloading does not save a dirty draft. Undo and Redo affect the draft.

If a shape stays the same, check Models rather than Artwork. If a profile or Fresh rig is unavailable, read the reported reason and check the selected profile, enabled packs, and compatible optional dependencies. After a failed save or reload, keep the draft and inspect the result. If the write outcome is unknown, check the saved file before retrying. [Troubleshooting](https://github.com/inherent-design/lootr-styled/blob/main/docs/troubleshooting.md) covers unchanged appearances, unsupported rigs, malformed files, and recovery.

## Support and credits

Report bugs and feature requests through the [issue tracker](https://github.com/inherent-design/lootr-styled/issues). The [documentation index](https://github.com/inherent-design/lootr-styled/blob/main/README.md#further-reading-and-participation) links to player, artist, and developer guides. [Contributing](https://github.com/inherent-design/lootr-styled/blob/main/CONTRIBUTING.md) and [Security](https://github.com/inherent-design/lootr-styled/blob/main/SECURITY.md) explain contributions and private vulnerability reports.

Code is [Apache-2.0](https://github.com/inherent-design/lootr-styled/blob/main/LICENSE). Artwork and rigs retain separate terms recorded in [NOTICE](https://github.com/inherent-design/lootr-styled/blob/main/NOTICE).

Default artwork uses adjusted [Pixel Perfection Legacy](https://modrinth.com/resourcepack/pixel-perfection-legacy) dark-oak wood by XSSheep, continued by NovaWostra, and adapted [Spectral](https://modrinth.com/resourcepack/spectral) chest framing by Fulmine under CC BY-NC-SA 4.0. The project owner authored the Default barrel geometry and barrel trim pattern. Lootr is by Noobanidus and contributors; its code and asset terms are distinct. The code license does not relicense these contributions.

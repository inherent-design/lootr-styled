[![Styled containers beside a vanilla chest in a shader-lit Minecraft build](docs/images/lootr-artwork-showcase.webp)](docs/images/lootr-artwork-showcase.webp)

Default artwork in a staged, shader-lit scene.

# Lootr: Styled

Choose textures for [Lootr](https://modrinth.com/mod/lootr) containers and shapes for its chests and barrels, or make your own artwork profile. Styled is a client-side addon; Lootr continues to handle the loot and each player's looted state.

Styled's intended companion setup is **Fresh Animations + FA+Objects**. Both are optional; Styled also works without them.

**Models** and **Artwork** are independent. Default supplies barrel geometry, chest/barrel artwork, and matching frame/shulker trim colors. It does not replace chest geometry. You can also inherit supported resources from installed packs, including supported Fresh Objects rigs.

Custom Artwork profiles can also replace pot and spent suspicious-block textures while keeping Lootr's models. [Container coverage](docs/appearance.md#container-coverage) explains inherited artwork, physical states, and limits.

## Install

Install matching **game and loader** builds of Lootr, [re:form](https://github.com/inherent-design/reform/releases), and [Lootr: Styled](https://github.com/inherent-design/lootr-styled/releases). Choose the installable JAR, not a `-sources.jar`. Follow Lootr's own dependency instructions.

| Component                                                     | Required? | Purpose and setup                                                                                                         |
| ------------------------------------------------------------- | --------- | ------------------------------------------------------------------------------------------------------------------------- |
| Lootr                                                         | Yes       | Supplies the containers and loot behavior. Follow its own dependency requirements.                                        |
| re:form                                                       | Yes       | Supplies the settings interface; use stable `>=0.8.0 <0.9.0`.                                                             |
| Fresh Animations                                              | Optional  | Part of the intended companion setup. Use compatible EMF/ETF versions and enable the pack.                                |
| FA+Objects                                                    | Optional  | Adds the supported object rigs. Install and enable it alongside Fresh Animations, following the extension's requirements. |
| Entity Model Features (EMF) and Entity Texture Features (ETF) | Optional  | Required for the Fresh Animations + FA+Objects integration; use matching game/loader builds supported by the packs.       |

| Minecraft | Loader               | Java | Additional client requirements                                                |
| --------- | -------------------- | ---- | ----------------------------------------------------------------------------- |
| 1.21.1    | Fabric 0.20.1+       | 21   | Matching Fabric API; Lootr's selected Fabric build also requires Cloth Config |
| 1.21.1    | NeoForge 21.1.265+   | 21   | Matching NeoForge mods                                                        |
| 26.3      | Fabric 0.20.1+       | 25   | Matching Fabric API                                                           |
| 26.3      | NeoForge 26.3.0.115+ | 25   | Matching NeoForge mods                                                        |

Styled belongs on the **client**, including when you join a server. It supplies no server gameplay changes. It requires stable re:form `>=0.8.0 <0.9.0`; development builds and release candidates are refused. Compatible updates within that range can be tried, but not every later patch has been tested. See [runtime compatibility](docs/developers/runtime-admission.md) for the version rules and startup diagnosis.

For Fresh Animations + FA+Objects, follow the packs' EMF/ETF requirements, use compatible releases, and enable the resource packs; installing a pack file alone does not enable it. These integrations are optional. [Appearance options](docs/appearance.md) explains adaptation and fallback.

## Choose and preview an appearance

1. Enter a world and run **`/lootrstyled`**, or use Styled's configuration button in the NeoForge Mods menu.
2. Open **Appearance**. Choose **Models** for shapes/rigs and **Artwork** for textures.
3. For Default artwork over your installed geometry, choose **Inherit resource packs** for Models and **Default** for Artwork. Default Models is the other option when you want Styled's barrel shape too. Existing installations can already have your desired choices.
4. Open **Profiles** and choose a row to inspect it. **Try for Models** and **Try for Artwork** preview that profile without selecting it. **Select for Models** and **Select for Artwork** change that field in the same draft. **Preview my selections** returns to the edited settings.

When applied resources are available, **A: Current appearance** prepares automatically, even if the draft is invalid. **B: Selected appearance** needs a valid complete draft and appears when its preview differs from A; matching results show A alone. Previewing does not save or reload resources. In wide windows, Models and Artwork sit beside vertically stacked previews. Smaller windows put the selections above the previews.

![Current Default barrel beside an inherited barrel shape, using the same artwork](docs/images/appearance-comparison.png)

NeoForge 1.21.1, with Default Artwork on both panes. B previews Inherit resource packs for Models; the selection has not been saved. This is a static preview without world lighting or shaders.

Use these controls over the preview:

- Drag to orbit.
- Hold Shift and drag to pan.
- Hold Shift and scroll to zoom.

Ordinary scrolling scrolls the surrounding page without zooming the preview. The list below the preview includes keyboard alternatives, Frame subject, Reset view, and Escape cancellation. Container, Looted appearance, Barrel open, and Lid position are preview parameters, not observations of a live inventory. For chests, Play runs an opening and closing cycle; Pause holds the pose. Supported rig expressions use isolated preview inputs, and animated textures use their first frame. Preview lighting differs from the world. [Appearance choices](docs/appearance.md#loot-appearance-and-physical-pose) explains the state controls and playback limits.

## Apply and check the result

Use **Save and reload resources** to save your choices and apply them. Check the result, then inspect an ordinary Lootr chest or barrel in the world. Changing Artwork can change its textures without changing its shape. Default's model selection changes barrels; chest geometry follows the supported installed model/rig.

**Save settings** only writes settings. Trying a profile does not select it, and selecting a profile does not apply it. Undo and Redo affect the draft. If the desired appearance is already applied, there is no need to toggle a setting just to force a difference.

## If it looks unchanged

| What happened                                | What to do                                                                                                                                          |
| -------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------- |
| Only the preview changed                     | Select the profile for the intended role, then Save and reload resources.                                                                           |
| Settings saved, but the world did not change | Check the reload result. Reload resources applies saved choices; it does not save a dirty draft.                                                    |
| The shape stayed the same                    | Artwork changes textures. Default supplies barrel geometry, not a replacement chest shape.                                                          |
| A profile or Fresh rig is unavailable        | Read its retained reason. Check the selected ID, enabled packs, and compatible optional dependencies. Explicit Lootr resources can take precedence. |
| Save or reload failed                        | Keep the draft and inspect the result. If a write outcome is unknown, check the saved file before retrying.                                         |

An unsaved change can be undone. Applying another appearance requires explicit selection and application again. [Troubleshooting](docs/troubleshooting.md) covers malformed files, conflicts, unsupported rigs, and uncertain outcomes.

## Make your own artwork

**Export editable artwork** creates a numbered local copy of the applied textures and relevant barrel bindings. Exporting does not select the copy or grant permission to redistribute it. Follow the [first-profile procedure](docs/creators/first-profile.md) to edit a visible chest detail, discover the copy, preview it, and apply it. [Installing and sharing profiles](docs/creators/install-and-share.md) explains why a local editing copy is not a ready-made resource pack.

## Further reading and participation

### Player and artist guides

| Guide                                                             | Purpose                                                         |
| ----------------------------------------------------------------- | --------------------------------------------------------------- |
| [Appearance](docs/appearance.md)                                  | Models/Artwork combinations, adaptation, and state meanings     |
| [Troubleshooting](docs/troubleshooting.md)                        | Startup, unchanged appearances, failed operations, and recovery |
| [Make an editable artwork copy](docs/creators/first-profile.md)   | Export, edit, preview, and apply your own textures              |
| [Install and share a profile](docs/creators/install-and-share.md) | Local profiles, resource packs, and redistribution              |
| [Profiles reference](docs/profiles.md)                            | Formats, precedence, resource limits, and export contracts      |

### Developer reference

| Guide                                                                                               | Purpose                                             |
| --------------------------------------------------------------------------------------------------- | --------------------------------------------------- |
| [Development](docs/developers/development.md)                                                       | Setup, builds, checks, and disposable fixtures      |
| [Architecture](docs/developers/architecture.md) and [barrel rendering](docs/developers/barrels.md)  | Resource ownership, geometry, lighting, and budgets |
| [Interface writing](docs/developers/interface.md)                                                   | Consistent actions, feedback, and retained drafts   |
| [Dependencies](docs/developers/dependencies.md) and [verification](docs/developers/verification.md) | Engineering inputs, tested combinations, and limits |
| [Publishing](docs/developers/publishing.md)                                                         | Release preparation and verification                |

Report bugs and feature requests through [GitHub issues](https://github.com/inherent-design/lootr-styled/issues). See [Contributing](CONTRIBUTING.md) and [Security](SECURITY.md) for changes and private vulnerability reports.

## Licensing and attribution

Code is [Apache-2.0](LICENSE). Artwork and rigs retain their own terms; [NOTICE](NOTICE) records sources, permissions, and modifications.

Default artwork uses adjusted [Pixel Perfection Legacy](https://modrinth.com/resourcepack/pixel-perfection-legacy) dark-oak wood by XSSheep, continued by NovaWostra, and adapted [Spectral](https://modrinth.com/resourcepack/spectral) chest framing by Fulmine under CC BY-NC-SA 4.0. The project owner authored the Default barrel geometry and barrel trim pattern. Lootr is by Noobanidus and contributors; its code and asset terms are distinct. The code license does not relicense these contributions.

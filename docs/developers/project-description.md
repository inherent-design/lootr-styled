<p align="center">
  <a href="https://raw.githubusercontent.com/inherent-design/lootr-styled/main/docs/images/lootr-artwork-showcase.webp"><img src="https://raw.githubusercontent.com/inherent-design/lootr-styled/main/docs/images/lootr-artwork-showcase.webp" alt="Styled containers beside a vanilla chest in a shader-lit Minecraft build" width="960"></a>
</p>

<p align="center">
  <a href="https://raw.githubusercontent.com/inherent-design/lootr-styled/main/assets/header.png"><img src="https://raw.githubusercontent.com/inherent-design/lootr-styled/main/assets/header.png" alt="Lootr: Styled — a visual overhaul for Lootr chests and barrels" width="960"></a>
</p>

# Lootr: Styled

Lootr: Styled changes the look of [Lootr](https://modrinth.com/mod/lootr) containers. Use the bundled artwork and barrel models, combine them with your resource packs, or make your own artwork profile.

Styled runs on your client. Lootr continues to handle the loot and each player's looted state.

## Requirements

Choose the Styled file for your Minecraft version and loader on this page. Add Lootr and re:form from their project pages, following Lootr's own dependency requirements as well.

| Component                                                     | Requirement                          | Setup                                                                                                                                                  |
| ------------------------------------------------------------- | ------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Lootr                                                         | Required                             | Follow its own dependency instructions as well                                                                                                         |
| re:form                                                       | Required                             | Use stable `0.9.x`; available on [Modrinth](https://modrinth.com/project/reform) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/re-form) |
| Fresh Animations                                              | Optional                             |                                                                                                                                                        |
| FA+Objects                                                    | Optional                             |                                                                                                                                                        |
| Entity Model Features (EMF) and Entity Texture Features (ETF) | Required for the optional pack setup | Use the versions required by Fresh Animations and FA+Objects                                                                                           |

The supported game versions use different Java versions. Choose matching Fabric or NeoForge downloads throughout.

| Minecraft | Mod loaders        | Java |
| --------- | ------------------ | ---- |
| 1.21.1    | Fabric or NeoForge | 21   |
| 26.3      | Fabric or NeoForge | 25   |

Fabric also needs matching Fabric API, and Lootr's selected Fabric build may require Cloth Config. Your launcher reports missing or incompatible dependencies before you enter the game.

Fresh Animations + FA+Objects is the intended companion setup, and both remain optional. Enable the packs in Minecraft's Resource Packs menu; copying their files alone does not enable them. Follow the pack authors' game-version and EMF/ETF requirements.

## Choose and preview an appearance

Enter a world and run **`/lootrstyled`**, or open Styled's configuration button in the NeoForge Mods menu. In **Appearance**, Models changes shapes and Artwork changes textures; you choose them independently.

Start with these choices for Styled's textures over your installed shapes.

- **Models → Inherit resource packs**
- **Artwork → Default**

Choose **Default** for Models instead if you also want Styled's barrel shape. Chest shapes continue to come from supported installed models, and packs that directly replace Lootr textures can take precedence.

### Compare your choices

**A: Current appearance** prepares automatically and shows the applied appearance once it loads. **B: Selected appearance** shows your edited choice when it is valid and looks different; matching appearances show A alone.

![Current Default barrel beside an inherited barrel shape, using the same artwork](https://raw.githubusercontent.com/inherent-design/lootr-styled/main/docs/images/appearance-comparison.png)

Both panes here use the same artwork to compare barrel shapes. The preview has its own lighting, so it will not look exactly like the world or your shaders.

You can move the camera directly over the preview.

- Drag to orbit
- Shift + drag to pan
- Shift + scroll to zoom

Ordinary scrolling moves the page. Camera buttons and keyboard alternatives are listed below the preview.

**Looted appearance** changes the preview's loot-state appearance, independently of whether the container is physically open. Use **Barrel open** for a barrel's pose or **Lid position** for a chest; **Play** and **Pause** run or hold the chest's opening and closing cycle.

The preview offers chests and barrels, rather than every supported container. Check other containers in the world after applying your choices; [container coverage](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md#container-coverage) explains which textures and behaviors follow your selection.

## Apply and check the result

Previewing leaves the world unchanged. Use **Save and reload resources** to save your choices and apply them.

Read the result, then check a Lootr container in the world.

**Save settings** writes the file without applying the appearance. **Reload resources** applies already-saved choices without saving an edited draft; Undo and Redo change the draft itself.

## If it looks unchanged

Read the save or reload result first. A successful save can leave an appearance waiting to be applied.

- **Only the preview changed:** select the profile for Models or Artwork, then use Save and reload resources
- **Textures changed but the shape did not:** check Models; Artwork changes textures, and Default Models changes barrels rather than replacing chest shapes
- **A profile or optional model is unavailable:** read its reported reason, check that the required packs are enabled, and check their dependencies

If saving or reloading fails, keep your draft and inspect the result before trying again. If Styled cannot confirm whether the save finished, [inspect the saved file before trying again](https://github.com/inherent-design/lootr-styled/blob/main/docs/troubleshooting.md#a-failed-or-uncertain-operation).

## Try a profile

Open **Profiles** and choose a row to inspect it. **Try for Models** and **Try for Artwork** show that profile without selecting it for use.

To use the profile, choose **Select for Models** or **Select for Artwork**, then **Save and reload resources**. **Preview my selections** returns the preview to the choices in your draft.

## Make your own artwork

**Export editable artwork** makes a numbered local copy of the applied textures and relevant barrel files. It leaves your selected appearance unchanged.

Follow the [first-profile guide](https://github.com/inherent-design/lootr-styled/blob/main/docs/creators/first-profile.md) to edit one visible detail, discover the copy, preview it, and apply it.

An editing copy is not automatically a resource pack you can share. Keep the original artwork credits and permissions; [installing and sharing profiles](https://github.com/inherent-design/lootr-styled/blob/main/docs/creators/install-and-share.md) explains the difference.

## Further reading and participation

### Player and artist guides

For more appearance choices, read [Appearance](https://github.com/inherent-design/lootr-styled/blob/main/docs/appearance.md). For a problem with installation, saving, or applying a choice, start with [Troubleshooting](https://github.com/inherent-design/lootr-styled/blob/main/docs/troubleshooting.md).

When editing a profile, the [profile reference](https://github.com/inherent-design/lootr-styled/blob/main/docs/profiles.md) explains its files, settings, and resource rules. Report bugs and feature requests through [GitHub issues](https://github.com/inherent-design/lootr-styled/issues).

### Development and contributions

If you want to build or change Styled, start with [Development](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/development.md) and [Contributing](https://github.com/inherent-design/lootr-styled/blob/main/CONTRIBUTING.md). The following references cover implementation and maintenance:

- [Architecture](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/architecture.md) and [barrel rendering](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/barrels.md) for resource handling, shapes, lighting, and limits
- [Interface writing](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/interface.md) for controls, feedback, and documentation
- [Dependencies](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/dependencies.md) and [runtime compatibility](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/runtime-admission.md) for build inputs, accepted updates, and startup failures
- [Native checks](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/native-checks.md) and [verification](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/verification.md) for test procedures, executed results, and remaining limits
- [Publishing](https://github.com/inherent-design/lootr-styled/blob/main/docs/developers/publishing.md) for release preparation and delivery

Use [Security](https://github.com/inherent-design/lootr-styled/blob/main/SECURITY.md) to report vulnerabilities privately. Ordinary bug reports belong in the issue tracker.

## Licensing and attribution

Code is [Apache-2.0](https://github.com/inherent-design/lootr-styled/blob/main/LICENSE). Artwork and models retain their own terms; [NOTICE](https://github.com/inherent-design/lootr-styled/blob/main/NOTICE) records their sources, permissions, and modifications.

Default artwork uses adjusted [Pixel Perfection Legacy](https://modrinth.com/resourcepack/pixel-perfection-legacy) dark-oak wood by XSSheep, continued by NovaWostra, and adapted [Spectral](https://modrinth.com/resourcepack/spectral) chest framing by Fulmine under CC BY-NC-SA 4.0. The project owner authored the Default barrel shape and trim pattern. Lootr is by Noobanidus and contributors, with distinct code and asset terms.

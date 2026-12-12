# Appearance choices

For installation and a first visible result, start with the [README](../README.md#choose-and-preview-an-appearance). This guide explains combinations and resource precedence.

## Models and Artwork

| Models                 | Artwork                | Result                                                                                       |
| ---------------------- | ---------------------- | -------------------------------------------------------------------------------------------- |
| Default                | Default                | Styled barrel geometry and bundled chest/barrel textures; supported installed chest geometry |
| Inherit resource packs | Default                | Installed supported shapes/rigs with Styled textures                                         |
| Default                | Inherit resource packs | Styled barrel geometry with inherited textures; installed supported chest geometry           |
| Inherit resource packs | Inherit resource packs | Installed Lootr resources and supported adaptation without Default's replacements            |

Inherit resource packs retains the stable ID `lootr_styled:vanilla`. It does not disable your resource packs or guarantee bare vanilla graphics. Built-in Default is also different from the seeded empty local `default/` profile, which inherits resources until you author mappings.

Explicit selected mappings and effective Lootr-specific overrides keep their declared precedence. Missing or refused Models and Artwork profiles fall back independently; their requested IDs are retained. Inspect resources and the profile's Details explain which resources were selected and why. Changing textures does not select geometry, and choosing a model does not select its artwork automatically.

## Compare without applying

A shows the applied appearance captured during the last successful resource preparation. B shows the valid edited selection or the inspected profile being tried. They use the same subject and camera; changing a preview control does not change a live container. Models stays above Artwork. Wide windows put selections beside a vertical A/B pair; limited space stacks selections above previews. Profiles arranges its panes automatically. When their prepared appearance matches, B is hidden.

A prepares on entry from available applied resources, even if the draft is invalid. B requires a valid complete draft or a supported profile being tried. Editing a valid choice refreshes the comparison. Undo can return to a matching result and hide B again. **Prepare preview** remains available for an explicit retry. If preparation fails, read the reported reason before trying again.

![A retains the current barrel; B shows the selected shape without saving](images/appearance-comparison.png)

A preview does not confirm what is applied in the world. Save and reload resources, then check the real container. An invalid complete draft makes B unavailable without hiding an available A. Unsupported or withdrawn applied resources can also make A unavailable. Read the reported reason; neither condition changes the settings draft or applied world appearance.

To move the preview:

- Drag to orbit.
- Hold Shift and drag to pan.
- Hold Shift and scroll to zoom.

Ordinary scrolling moves the settings page without zooming. The list below the preview includes keyboard controls and the additional mouse shortcuts. Frame subject fits the subject into view; Reset view restores the preview's starting camera.

![Stacked current and selected previews with the navigation list and camera buttons below](images/preview-controls.png)

## Fresh Objects

Fresh Animations + FA+Objects is the intended companion setup for Styled's visuals. The packs remain optional.

**Auto** adapts supported effective Fresh Objects chest rigs when the compatible optional renderer and enabled resources are available. **Off** disables automatic adaptation. Explicit Lootr model overrides remain independently owned. Auto cannot force missing or unsupported content to work.

Use EMF/ETF versions supported for your game target, enable the Fresh Objects resource pack, and follow that pack's own requirements. See [dependency guidance](developers/dependencies.md#optional-resources-and-coupled-updates) for the tested stack. If a rig is unavailable, check installed modules, enabled packs, selected/effective sources, and the reported reason. A successful texture change does not prove that an animation rig loaded.

Older settings can contain `ON`. It followed the same automatic adaptation path and is read/imported as Auto; it is not another offered mode. Loading never rewrites the file. The native file representation and supported import envelopes are described in [Profiles](profiles.md#settings-file).

## Container coverage

| Container              | Artwork                                                                           | Geometry and behavior                                                                    |
| ---------------------- | --------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| Ordinary/trapped chest | Default textures and custom profiles                                              | Supported native/installed chest rigs; trapped identities remain separate                |
| Barrel                 | Default textures and custom profiles                                              | Default or inherited geometry; looted and physical open/closed states remain independent |
| Chest minecart         | Shared ordinary-chest artwork                                                     | Lootr's cart renderer; no additional rig compatibility promise                           |
| Item frame             | Default frame trim palette and custom profiles                                    | Lootr's frame, backing, displayed item, and rotation                                     |
| Shulker box            | Default looted trim palette and custom profiles; unlooted artwork already matches | Lootr's geometry and lid motion                                                          |
| Decorated pot          | Custom profiles; existing trim already matches Default                            | Lootr's decorated sides, wobble, and distinct broken looted appearance                   |
| Suspicious sand/gravel | Custom spent-texture replacements; Default inherits                               | Vanilla resource-pack brushing stages and Lootr's emerging-item renderer                 |

Default's frame and looted-shulker palette corrections use recognized installed Lootr images. Explicit Lootr-specific pack textures take precedence. If a native image is missing or unrecognized, it stays inherited, with the reason available in Inspect resources. No new upstream textures are bundled. The frame wood images are shared Lootr resources: changing the gold image also changes particle colors for chests, shulkers, and, on 26.3, copper chests. It does not replace those entity textures or models.

Artwork profiles can replace these additional textures without selecting geometry. Pots and shulkers use custom Lootr renderers; sharing vanilla model parts does not automatically provide FA+Objects, Fancy World Animations, or other vanilla-renderer compatibility. New model adapters are not included. Copper chest surfaces and models, and other unlisted renderers, remain inherited.

A looted suspicious block uses a complete Lootr texture, not a transparent overlay on arbitrary installed sand or gravel. Replacing that spent texture does not change the four vanilla brushing-stage models. It will not automatically match every resource pack's sand/gravel artwork.

Mappings address the listed Lootr texture slots. Alternate Lootr artwork modes or pack renderers that use different resources remain inherited.

The in-menu preview offers ordinary chests, trapped chests, and barrels. Check custom frame, pot, shulker, and suspicious-block artwork in the world after saving and reloading resources; those containers are not additional preview subjects.

## Loot appearance and physical pose

Looted appearance simulates Lootr's looted/unlooted material for a player or team. Barrel open changes a barrel's physical state. Lid position chooses a chest pose from closed (0) to open (1); its exact input accepts intermediate values. Neither reads the container's inventory, identifies rarity, or proves that it is empty. Filenames containing `opened` commonly name the looted texture variant; barrel `_top_open` resources separately describe physical pose.

| Simulated loot appearance | Physically closed                                                             | Physically open                                                           |
| ------------------------- | ----------------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| Unlooted                  | ![Gold-trimmed barrel with its lid closed](images/barrel-unlooted-closed.png) | ![Gold-trimmed barrel with its lid open](images/barrel-unlooted-open.png) |
| Looted                    | ![Gray-trimmed barrel with its lid closed](images/barrel-looted-closed.png)   | ![Gray-trimmed barrel with its lid open](images/barrel-looted-open.png)   |

These NeoForge 26.3 captures show Default geometry and artwork in a static verification view. Their labels describe supplied preview states; they do not observe an inventory or demonstrate world lighting. The same looted appearance can accompany either physical pose.

Play runs a preview-only opening and closing cycle; Pause holds its current pose. Both previews use the same clock. Setting a manual Lid position pauses playback. The isolated four-second reference cycle evaluates supported native transforms and admitted rig expressions without world or inventory state. Unsupported rig inputs have a retained reason. Animated textures use their first frame; texture-frame playback is not provided.

[Watch the paired chest preview](images/chest-preview-playback.mp4) (10 seconds; opens on request). This capture uses one supported Fresh Objects rig on NeoForge 1.21.1, with Default Artwork beside inherited Artwork. Both sides share the preview clock; it demonstrates the isolated reference cycle, not world or shader fidelity.

![Current and selected Artwork on synchronized open chest previews](images/chest-preview-pair.png)

Preview lighting and timing can differ from live world behavior and shaders. Check the real container after applying an appearance. The [verification record](developers/verification.md#development-settings-interface) identifies the tested rigs, native controls, and remaining coverage; a successful build does not establish those interactions.

These real world captures show an ordinary chest closing, then closed, with the supported Fresh Objects rig and Default Artwork on NeoForge 1.21.1. The chest has already acquired this player's looted appearance. The scene uses daylight and no shaders; it is a reference for the hinge motion, not the preview's four-second timing.

![A looted chest at an intermediate closing pose in a real Lootr world](images/chest-world-closing.png)

![The same looted chest fully closed, with its gray trim retained](images/chest-world-closed.png)

Use text/state controls as well as color to identify the simulated state. Looted appearance and physical pose are separate even when the material changes after an interaction. The existing trim is not a guaranteed non-color state cue, and the small trapped-chest mark can be difficult to distinguish from some angles. Low light, shaders, and small previews need particular care; the current artwork is not certified for recognition under those conditions. Existing Lootr particle settings remain Lootr behavior. Layer tint controls and new state-pattern artwork belong to separate work; appearance presets are not current features.

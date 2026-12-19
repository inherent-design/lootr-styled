# Appearance choices

Start with the [README](../README.md#choose-and-preview-an-appearance) for installation and a first appearance change. This guide explains combinations, comparisons, and the containers they affect.

## Models and Artwork

Models chooses shapes; Artwork chooses textures. You can combine either selection with supported resources from your installed packs.

| Models                 | Artwork                | Result                                                                              |
| ---------------------- | ---------------------- | ----------------------------------------------------------------------------------- |
| Default                | Default                | Styled's barrel shape and bundled textures, with supported installed chest shapes   |
| Inherit resource packs | Default                | Supported installed shapes with Styled's textures                                   |
| Default                | Inherit resource packs | Styled's barrel shape with inherited textures, and supported installed chest shapes |
| Inherit resource packs | Inherit resource packs | Installed Lootr resources and supported automatic adaptation                        |

Inherit resource packs keeps installed resources; it does not disable packs or promise a bare vanilla appearance. A pack that directly overrides Lootr resources can take precedence over Default.

If a selected Models or Artwork profile is missing or refused, that choice falls back independently and its saved ID is retained. Read the profile's Details or Inspect resources for the reason and selected resources.

Use **Appearance → Inspect resources** for reload results and resource choices. **Profiles** contains the browser and editable exports; both views keep the same appearance draft.

## Compare without applying

**A: Current appearance** uses the available applied appearance. **B: Selected appearance** shows your valid edited selection or a profile you are trying; when the prepared appearances match, B is hidden.

A prepares on entry even when the draft is invalid. B requires a valid complete draft or a supported profile being tried, so an invalid choice can make B unavailable while A stays visible.

Changing a valid selection refreshes the comparison, and Undo can return to a matching result. If preparation fails, read its reason before using **Prepare preview** to try again.

![A retains the current barrel; B shows the selected shape without saving](images/appearance-comparison.png)

Both panes share their subject and camera. Changing their subject or camera does not change a live container. Apply your appearance choice and check it in the world when you are ready.

Models sits above Artwork. Wide windows put the selections beside vertically stacked previews; smaller windows put them above the previews, and Profiles arranges its panes to fit.

Move the camera over either preview:

- Drag to orbit
- Shift + drag to pan
- Shift + scroll to zoom

Ordinary scrolling moves the settings page. **Frame subject** fits the container into view, and **Reset view** restores the starting camera; the list below the preview also gives keyboard controls and other shortcuts.

![Stacked current and selected previews with the navigation list and camera buttons below](images/preview-controls.png)

Applied resources can also become unavailable, making A unavailable. Read the reported reason; this does not discard your draft or change the world appearance.

## Fresh Objects

Open **Fresh Objects** for this integration. The appearance choices remain under **Appearance**.

Fresh Animations + FA+Objects is the intended companion setup for Styled's visuals. Both packs are optional.

**Auto** adapts supported Fresh Objects chest models when the compatible renderer and enabled pack resources are available. **Off** disables that automatic adaptation, while explicit Lootr model overrides stay in effect.

Follow the packs' requirements for your game and EMF/ETF versions, and enable their resource packs. If a model is unavailable, check the reported reason, selected profile, enabled packs, and optional dependencies; Auto cannot force unsupported content to work.

A texture change does not establish that an animation model loaded. The [dependency guide](developers/dependencies.md#optional-resources-and-coupled-updates) records the integration requirements and tested inputs.

Older settings may use `ON`; it loads or imports as Auto without rewriting the file. See the [settings reference](profiles.md#settings-file) for file and import formats.

## Container coverage

| Container              | Artwork choices                                                    | Shape and behavior                                                              |
| ---------------------- | ------------------------------------------------------------------ | ------------------------------------------------------------------------------- |
| Ordinary/trapped chest | Default textures and custom profiles                               | Supported installed models; trapped chests remain distinct                      |
| Barrel                 | Default textures and custom profiles                               | Default or inherited shape; looted appearance is separate from physical opening |
| Chest minecart         | Shared ordinary-chest artwork                                      | Lootr's cart renderer; no additional animation compatibility promised           |
| Item frame             | Default frame palette and custom profiles                          | Lootr's frame, backing, displayed item, and rotation                            |
| Shulker box            | Default trim lighting in both loot states and custom profiles      | Lootr's shape and lid motion                                                    |
| Decorated pot          | Default trim lighting, automatic pot textures, and custom profiles | Lootr's decorated sides, wobble, and broken looted appearance                   |
| Suspicious sand/gravel | Custom spent textures; Default inherits                            | Vanilla brushing-stage models and Lootr's emerging item                         |

Default adjusts frame colors and pot/shulker trim lighting only for recognized installed Lootr images. Explicit Lootr texture overrides win; missing or unrecognized images stay inherited, with a reason in Inspect resources.

Frame wood textures are also used for Lootr particles. Changing the gold image affects chest/shulker particle colors and copper-chest particles on Minecraft 26.3, without replacing their entity textures or models.

Pots and shulkers use Lootr's own renderers. Sharing vanilla model parts does not give them FA+Objects, Fancy World Animations, or other vanilla-renderer compatibility; these texture choices add no model adapters.

Copper-chest surfaces, models, and unlisted renderers remain inherited. Alternate Lootr artwork modes or pack renderers that use different texture slots may also remain inherited; the [target reference](profiles.md#additional-artwork-targets) lists the supported slots.

A spent suspicious block uses a complete Lootr texture, rather than an overlay on your pack's sand or gravel. Replacing it leaves the four vanilla brushing-stage models unchanged and will not automatically match every pack's ground artwork.

The menu preview offers ordinary chests, trapped chests, and barrels. Check frame, pot, shulker, and suspicious-block edits in the world after saving and reloading resources.

## Pot textures

With Default Artwork selected, **Pot textures → Auto** transfers compatible installed vanilla pot-base artwork beneath Styled's gold or gray trim. This includes [Redecorated Pot](https://modrinth.com/resourcepack/redecorated-pot).

**Off** keeps Lootr's body texture while retaining trim lighting. Save, then reload resources to apply either choice.

Lootr already reads vanilla pot sides and pottery patterns independently of this setting. Auto also transfers the base into intact and broken pot textures, keeping native broken cut edges, decorations, wobble, breakage, and per-player state.

Automatic transfer needs the standard static 32×32 pot-base UV layout and compatible alpha. Unsupported textures keep Lootr's body with a reason in Inspect resources; custom models and arbitrary layouts are not adapted.

Explicit Lootr-specific texture overrides keep precedence. Inherit resource packs and custom Artwork profiles do not receive automatic transfers.

## Loot appearance and physical pose

**Looted appearance** chooses the simulated looted/unlooted look. **Barrel open** and **Lid position** control physical pose; none of these controls reads an inventory, identifies rarity, or proves that a container is empty.

Lid position accepts intermediate values between closed (0) and open (1). **Play** runs a preview-only chest opening/closing cycle, **Pause** holds its pose, and changing Lid position pauses playback.

| Simulated loot appearance | Physically closed                                                             | Physically open                                                           |
| ------------------------- | ----------------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| Unlooted                  | ![Gold-trimmed barrel with its lid closed](images/barrel-unlooted-closed.png) | ![Gold-trimmed barrel with its lid open](images/barrel-unlooted-open.png) |
| Looted                    | ![Gray-trimmed barrel with its lid closed](images/barrel-looted-closed.png)   | ![Gray-trimmed barrel with its lid open](images/barrel-looted-open.png)   |

These NeoForge 26.3 captures show Default Models and Artwork in a static preview. Their labels describe supplied states, rather than an observed inventory or world lighting.

Both panes share the same four-second reference cycle, using supported model transforms and isolated animation inputs. Unsupported inputs have a reported reason; animated textures use their first frame rather than playing texture animation.

[Watch the paired chest preview](images/chest-preview-playback.mp4) for a supported Fresh Objects model with Default Artwork beside inherited Artwork. The ten-second NeoForge 1.21.1 capture demonstrates the shared preview clock, rather than world or shader timing.

![Current and selected Artwork on synchronized open chest previews](images/chest-preview-pair.png)

Check the real container after applying an appearance: preview lighting and timing can differ from the world. [Verification](developers/verification.md#development-settings-interface) records the tested models, native controls, and limits.

The following daylight captures show a looted chest closing, then closed, with a supported Fresh Objects model and Default Artwork on NeoForge 1.21.1. They demonstrate world hinge motion without shaders, not the preview cycle's timing.

![A looted chest at an intermediate closing pose in a real Lootr world](images/chest-world-closing.png)

![The same looted chest fully closed, with its gray trim retained](images/chest-world-closed.png)

Use the preview's text and state controls as well as color to identify the simulated appearance. Low light, shaders, and small views can make gold/gray trim or the small trapped-chest mark hard to distinguish; the artwork is not guaranteed to remain recognizable in those conditions.

Lootr's particle settings remain its own behavior. For texture filenames and state mappings, use the [profile reference](profiles.md#additional-artwork-targets).

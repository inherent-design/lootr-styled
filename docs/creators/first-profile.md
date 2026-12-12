# Make an editable artwork copy

Start from an applied appearance and make one visible texture edit in a local copy. [Installing and sharing](install-and-share.md) explains the separate work needed to distribute it.

## Export the applied artwork

Export copies the applied resources, not a profile you are trying or an unsaved choice. If you want a different starting appearance, use **Save and reload resources** and check its result first.

1. Open **Profiles** and choose **Export editable artwork**
2. Read the returned destination; names start with `artwork-copy`, then numbered copies
3. Use **Open profiles folder** to find that copy under `config/lootr_styled/`

Keep the copy's `profile.json`, `assets/`, and `SOURCES.json` together. Existing files and earlier copies remain unchanged; if no folder window opens, use the returned destination directly.

![Export editable artwork appears below the Profiles browser and current preview](../images/editable-artwork-export-action.png)

`SOURCES.json` records the captured origins and hashes, not redistribution permission. If export fails or its outcome is uncertain, inspect the destination before trying again.

## Edit a chest texture

Choose the ordinary unlooted chest first. Open its copied PNG in your image editor:

| Minecraft | Image inside the copy                           |
| --------- | ----------------------------------------------- |
| 1.21.1    | `assets/lootr/textures/chest.png`               |
| 26.3      | `assets/lootr/textures/entity/chest/normal.png` |

Preserve the image's dimensions, transparency, and arrangement of model surfaces. Make a conspicuous mark on a visible wooden front panel so you can recognize the result, then save the PNG.

Leave `profile.json` and its mappings unchanged for this first edit. An empty profile can demonstrate inheritance, but it cannot show whether your recolor worked.

The looted image is a separate file, named `chest_opened.png` or `normal_opened.png`. Those names refer to loot appearance, not the lid's open/closed pose.

## Discover, preview, and apply

Use **Reload resources** to discover the copy and its edited texture. In **Profiles**, search for the title returned by export, such as Artwork copy.

1. Choose **Try for Artwork**
2. Select **Chest**, leave **Looted appearance** off, and inspect the marked face
3. Choose **Select for Artwork**, then **Save and reload resources**
4. Check the operation's result and the same chest appearance in the world

![Profiles finds the editable artwork copy by its local ID and shows that it is available](../images/editable-artwork-profile-inspected.png)

The search capture uses `lootr_styled_local:artwork-copy-5`. Inspecting it makes the role actions available without selecting or applying it.

![Current chest beside a preview of its copied artwork with a magenta mark on the front](../images/editable-artwork-preview.png)

A keeps the applied artwork while B tries the marked copy. If it has not refreshed, read the preview result before changing another parameter.

After saving and reloading succeeds, the copy becomes A and a matching B is hidden. Check the same mark on an unlooted chest in the world, including after restarting Minecraft.

![The marked chest is now the current applied preview, with matching B hidden](../images/editable-artwork-applied.png)

![The edited magenta chest panel appears among ordinary containers in a test world](../images/editable-artwork-world.png)

A looted container uses the separate looted texture. Physical lid motion alone does not select the file you edited.

Models remains independent of Artwork. Undo and Redo affect the settings draft, not edits made in your image editor; keep an external editing history for your PNG work.

## Then edit barrels

A copied barrel model may use a packed texture map rather than the native barrel-side PNG. Follow its binding before painting so you edit a surface that the selected model actually uses.

1. In the copy's `profile.json`, find the unlooted barrel entry under `models`, then open the model file named by its value
2. Read that model's `textures` bindings and locate the PNG used by the visible face
3. Edit a visible wooden region, keeping the PNG's dimensions and transparency
4. Reload resources and try the copy for Models as well as Artwork when its exported bindings are needed
5. Select the intended Models and Artwork, then save and reload resources

For example, `lootr_styled_export:models/block/lootr_barrel_unopened.json` points to `assets/lootr_styled_export/models/block/lootr_barrel_unopened.json` inside the copy. The target on Minecraft 26.3 omits the `lootr_` prefix; follow the descriptor you exported rather than renaming it by guesswork.

A model exported from Default Models can bind `surface` to `lootr_styled:block/default/barrel/unlooted`. That means `assets/lootr_styled/textures/block/default/barrel/unlooted.png`, rather than a native `lootr` side texture.

If you create a new PNG, change the copied model's binding to name it. For example, `lootr_styled_export:block/my_barrel` means `assets/lootr_styled_export/textures/block/my_barrel.png`; leave its other bindings and shape unchanged.

The new binding belongs to the copied Models choice. Selecting Artwork alone does not select a different model file, and export never selects either role for you.

Trying an unedited Artwork copy can also look different: an explicit native texture override makes Default Models use native texture slots, even if the image bytes match Default. Its packed map requires effective Default artwork, while the exported Models copy keeps the binding captured at export.

![The applied barrel beside a preview using the copied model and a new green surface texture](../images/editable-barrel-preview.png)

This Minecraft 1.21.1 example gives the copied model a flat-green texture while retaining its shape. A keeps the applied barrel and B tries the copied Models.

Check looted/unlooted and physically closed/open states separately, including handles and seams. Edit their corresponding images when you want those appearances to match; [Profiles](../profiles.md#local-profiles-and-exports) and [barrel rendering](../developers/barrels.md) explain the export and rendering rules.

## Edit other container textures

The copy also includes available frame, pot, shulker, and spent suspicious-block textures. Use the [target table](../profiles.md#additional-artwork-targets) and change one visible detail, preserving size, transparency, and the placement of surfaces in the texture (its UV layout).

`SOURCES.json` lists additional slots unavailable from the installed Lootr resources. Missing images are not replaced with placeholders.

Save and reload resources, then check the corresponding container in the world; these containers are not menu-preview subjects. Inspect both loot states where applicable: shulker motion, pot decorations and breakage, frame items, and brushing-stage models remain Lootr behavior.

Spent sand/gravel textures are complete images. They do not automatically adapt to another pack's ground artwork.

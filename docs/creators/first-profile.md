# Make an editable artwork copy

This guide starts from the applied appearance and uses the local exporter to make one visible texture edit. The result is a local editing copy; [installation and sharing](install-and-share.md) explains how to turn it into a distributable pack.

## Export the applied artwork

1. Start from the appearance currently applied. To copy different selections, use **Save and reload resources** and check its result first. Export captures that applied stack, not an audition or unsaved selection.
2. Open **Profiles**, then choose **Export editable artwork**. Read the destination in its result. The first available name is `artwork-copy`, followed by numbered copies; check the returned name when a copy already exists.
3. Use **Open profiles folder** and locate the returned copy under `config/lootr_styled/`. Keep its `profile.json`, `assets/`, and `SOURCES.json` together. If the folder does not open, use the retained destination directly.

Original files and earlier copies are kept. `SOURCES.json` records captured origins/hashes; it does not grant redistribution rights. An incomplete or uncertain export needs inspection before another attempt.

![Export editable artwork appears below the Profiles browser and current preview](../images/editable-artwork-export-action.png)

The action copies the applied resources. Read its returned destination after it completes; the name can differ from an earlier export.

## Edit a chest texture

Choose the ordinary, unlooted chest first. Its native target depends on the game:

| Minecraft | Target in the exported copy                     |
| --------- | ----------------------------------------------- |
| 1.21.1    | `assets/lootr/textures/chest.png`               |
| 26.3      | `assets/lootr/textures/entity/chest/normal.png` |

Open that copied PNG in an image editor. Preserve its dimensions, alpha, and UV layout. Make one conspicuous mark on a visible wooden front-face region so the result is easy to recognize; do not start by changing only a tiny trim shade. The looted variants, `chest_opened.png` or `normal_opened.png`, are separate files. Their names refer to loot appearance, not lid animation.

Save the PNG in the copy. Leave the descriptor's existing mappings intact for this first exercise. An empty profile can be a useful inheritance example, but cannot demonstrate a successful recolor.

## Discover, preview, and apply

1. Reload resources to discover the copied profile and new texture contents.
2. In **Profiles**, search for the title returned by export, such as Artwork copy. Try it for Artwork without changing the saved choice.
3. Select **Chest**, leave Looted appearance off, and inspect the marked face. If the preview has not refreshed, check its result and whether its inputs are current before changing another parameter.
4. Choose **Select for Artwork**, then **Save and reload resources**. Check the result and the same chest appearance in the world.

![Profiles finds the editable artwork copy by its local ID and shows that it is available](../images/editable-artwork-profile-inspected.png)

This search example uses the numbered copy `lootr_styled_local:artwork-copy-5`. Inspection makes the role actions available; it has not selected that copy or applied its artwork.

![Current chest beside a preview of its copied artwork with a magenta mark on the front](../images/editable-artwork-preview.png)

Here, the copied PNG has a conspicuous front-panel mark. A keeps the applied artwork while B previews the copy; the saved choice is unchanged.

After **Save and reload resources** succeeds, the copy becomes A, and a matching B is hidden.

![The marked chest is now the current applied preview, with matching B hidden](../images/editable-artwork-applied.png)

Check the same mark on an unlooted chest in the world, including after restarting the game. The looted texture is separate, so opening the chest can change its appearance without showing your mark.

![The edited magenta chest panel appears among ordinary containers in a test world](../images/editable-artwork-world.png)

Models remains independent. Undo/Redo applies to the settings draft, not image-editor changes. Keep a copy of authored PNG work when you want an external editing history.

## Then edit barrels

Barrel exports may contain flattened model bindings and auxiliary/packed textures as well as native texture slots. Editing an unused native slot will not change an atlas-bound face.

1. In the copy's `profile.json`, find the unlooted barrel entry under `models`. Follow its value to the exported model file. For example, `lootr_styled_export:models/block/lootr_barrel_unopened.json` means `assets/lootr_styled_export/models/block/lootr_barrel_unopened.json` inside that copy. The target name on 26.3 omits the `lootr_` prefix; use the descriptor you exported.
2. Read that model's `textures` bindings. A copy exported from Default Models can bind `surface` to `lootr_styled:block/default/barrel/unlooted`. That points to `assets/lootr_styled/textures/block/default/barrel/unlooted.png`, rather than the native `lootr` barrel-side PNG. Keep its dimensions and alpha, and mark a visible wooden region.
3. Reload resources, inspect the copy in Profiles, and try it for Models. Select the copy for **Models** as well as **Artwork** when its exported model bindings are needed. Each selection changes only its named axis; the exporter never selects either one.
4. Save and reload resources, then check looted/unlooted and physically closed/open states separately, including handles and seams. Change the corresponding other exported textures when you want those appearances to match.

If you create a new PNG instead of editing the existing one, update the copied model's texture binding too. For example, `lootr_styled_export:block/my_barrel` points to `assets/lootr_styled_export/textures/block/my_barrel.png`. Keep the model's other bindings and geometry unchanged. That new reference belongs to the copied Models choice; selecting Artwork alone cannot select a different model file.

Trying an exported Artwork copy alone can also look different before any edit. Default Models uses native texture slots when those slots are explicitly overridden, even by identical image bytes; its packed material map requires effective Default artwork. The copied model retains its captured texture binding. Use that Models copy when editing its packed surface rather than assuming the native barrel-side PNG supplies every face.

![The applied barrel beside a preview using the copied model and a new green surface texture](../images/editable-barrel-preview.png)

This 1.21.1 example gives the copied model a new flat-green surface PNG. A keeps the applied barrel while B tries the copied Models; the shape is unchanged. Select the intended Models and Artwork separately before saving and reloading.

[Profiles](../profiles.md#local-profiles-and-exports) and [barrel rendering](../developers/barrels.md) describe the export and rendering rules in detail.

## Edit other container textures

The artwork copy also includes available frame, pot, shulker, and spent suspicious-block images. Follow the [target table](../profiles.md#additional-artwork-targets) and change one visible detail first. Preserve dimensions, alpha, and the renderer's UV layout. `SOURCES.json` lists unavailable additional slots when the installed Lootr resources do not provide them; those omissions do not turn into placeholder textures.

Save and reload resources, then check these edits on the corresponding world container. The menu preview remains chest/barrel-only. Check looted and unlooted appearances separately; shulker opening motion, pot decorations and breakage, frame items, and brushing-stage models remain Lootr behavior. Spent sand/gravel images are complete textures and do not automatically adapt to a different pack's ground artwork.

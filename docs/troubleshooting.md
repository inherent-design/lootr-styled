# Troubleshooting

Start with what you observed and read the operation's result. Keep your edited settings while investigating; replacing an invalid file with defaults discards its contents.

## The game will not start

Check that every mod download matches your Minecraft version and loader, and install Lootr's required dependencies. A file ending in `-sources.jar` contains source code rather than an installable mod.

Styled needs a compatible stable re:form build even when styling or optional adaptation is Off. Follow the launcher's missing-dependency message; the [runtime compatibility guide](developers/runtime-admission.md#startup-failures-and-recovery) explains version refusals and initialization failures.

## Find the settings

Enter a world and run **`/lootrstyled`**. NeoForge also provides a configuration button in its Mods menu.

## The preview changed, but the world did not

Trying a profile does not select it for use. Choose **Select for Models** or **Select for Artwork**, then **Save and reload resources**.

**Save settings** only writes the file. **Reload resources** applies saved choices, rather than an unsaved draft; check its separate result if the save succeeded but the appearance stayed the same.

If only the shape stayed the same, check Models rather than Artwork. Default Models changes barrels; chest shapes come from supported installed models.

A texture change does not establish that Fresh Objects animation loaded. Check compatible EMF/ETF versions, enabled pack resources, and the reported model reason; [Appearance](appearance.md#fresh-objects) explains the supported adaptation.

## A profile or preview is unavailable

Check the profile descriptor, referenced files, and reported reason. Styled keeps the requested profile ID even when it falls back, so repairing the profile does not require replacing the saved choice.

A preview allowance error needs smaller textures or simpler models. Keep the draft; a refused preview does not save settings or apply an appearance.

If automatic pot textures are skipped, inspect the reason in **Inspect resources**. The adapter needs a static 32×32 vanilla pot-base layout with compatible alpha; unsupported inputs retain Lootr's body, as described in [Pot textures](appearance.md#pot-textures).

## An import is refused

**Import…** accepts settings values or a settings envelope. It does not infer a profile descriptor, image, or native settings file as one of those formats; use the [import reference](profiles.md#settings-imports) to choose the correct input.

## Invalid files and conflicts

Before repairing an unavailable settings file, keep a copy of `config/lootr_styled/settings.json` and read the reported error. Use the complete [settings example](profiles.md#settings-file), then **Retry** when available; an empty `{}` does not repair an invalid document.

If another program changed the saved file, review the conflict. Resolving it changes the retained draft and does not save automatically; invalid input remains available for correction.

## A failed or uncertain operation

“Settings saved; resource reload failed” means the save remains on disk. Address the reload's cause, then use the available retry for that saved revision without writing it again; inspect any intervening file change first.

If Styled cannot confirm whether a write succeeded, inspect the file and retained result before retrying. Requesting cancellation does not establish that completed changes were undone or that the operation has stopped.

An export failure can leave useful files at its destination. Inspect the reported folder before deleting or overwriting it; if **Open profiles folder** does not display a window, use the retained path directly.

## Report a problem

A useful report includes:

- Minecraft version and loader, plus Styled and re:form versions
- Selected Models and Artwork, optional mods, and enabled packs
- The exact message, what you tried, and how to reproduce the problem

Remove private information from logs before opening a [GitHub issue](https://github.com/inherent-design/lootr-styled/issues). Use [Security](../SECURITY.md) for private vulnerability reports.

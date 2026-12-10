# Troubleshooting

Start with the observed problem. Keep the edited settings while checking the result; do not replace a malformed file with defaults unless you intend to discard it.

| Symptom                                      | Check or next action                                                                                                                                                                                                            |
| -------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| The game refuses to start                    | Match game and loader for every JAR, install Lootr's dependencies, and check the [re:form admission policy](developers/runtime-admission.md). A sources JAR is not an installable mod.                                          |
| Settings are hard to find                    | In a world, run `/lootrstyled`. NeoForge also provides a configuration button in its Mods menu.                                                                                                                                 |
| The picture changed only in Profiles         | Trying is read-only. Select for Models or Artwork, then Save and reload resources.                                                                                                                                              |
| Settings saved, but appearance did not apply | Inspect the separate reload outcome. Save settings persists without applying; Reload resources reads the saved source, not an unsaved draft.                                                                                    |
| Default did not reshape a chest              | Default replaces barrel geometry and artwork. Chest geometry comes from supported installed/native resources.                                                                                                                   |
| A texture changed but Fresh motion did not   | Check compatible optional EMF/ETF, enabled Fresh Objects resources, and the retained rig reason. Play supports admitted isolated rig inputs; arbitrary world-dependent expressions and texture-frame animation are unavailable. |
| A profile disappeared or fell back           | Check its descriptor, referenced files, and reported diagnostic. Requested IDs are retained even when a profile cannot be resolved.                                                                                             |
| The comparison exceeds its preview allowance | Use smaller textures or simpler models. Keep the draft; preview refusal does not save settings or change the applied appearance.                                                                                                |
| An imported file is refused                  | Import… imports settings values or a versioned settings envelope, not a profile descriptor, image, or the native format-1 file by inference. See [import formats](profiles.md#settings-imports).                                |

## Invalid files and conflicts

If the settings document is unavailable, read its reported error. Keep a copy of `config/lootr_styled/settings.json` before repairing it, then use Retry when available. Use the complete [native settings example](profiles.md#settings-file); an empty `{}` does not repair a malformed document.

If another program changed the saved source, review the conflict. Resolving a conflict updates the retained draft; it does not save automatically. Invalid raw input should stay available for correction. Missing, deliberately disabled, refused, and unobserved values are different states.

## A failed or uncertain operation

“Settings saved; resource reload failed” means the confirmed save remains on disk. Address the reported cause, then use the available retry for that saved revision without writing it again. If the file changed meanwhile, inspect that change first.

If a write may have succeeded, inspect the file and retained result before retrying. Cancellation is not evidence of rollback. Export failures can leave useful partial output; inspect the reported destination rather than deleting or overwriting it blindly. Opening a folder requests an OS action; it does not prove another application displayed it.

For a report, include the game/loader, Styled and re:form versions, selected Models/Artwork, optional modules and enabled packs, exact message, and reproduction steps. Remove private information from logs. [GitHub issues](https://github.com/inherent-design/lootr-styled/issues) handles ordinary bugs; use [Security](../SECURITY.md) for private vulnerability reports.

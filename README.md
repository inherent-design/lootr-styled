# Lootr: Styled

## Features and getting started

Client-side chest and barrel styling for [Lootr](https://modrinth.com/mod/lootr), developed under inherent.design. Supports Minecraft 1.21.1 and 26.3 on Fabric and NeoForge.

- Inherit supported vanilla/resource-pack models or choose custom profiles.
- Select models and artwork independently, with optional Fresh Objects animation support.
- Export artwork or the Default barrel model for editing.

Install Lootr and [re:form 0.5.0](https://github.com/mannie-exe/reform/releases/tag/v0.5.0) for your game and loader, then add the matching [Lootr: Styled artifact](https://github.com/mannie-exe/lootr-styled/releases) to the client. Open `/lootrstyled`, or use the NeoForge Mods configuration button. Choose Models and Artwork, then Save and reload resources. Local profiles live under `config/lootr_styled/`.

## Settings and previews

Version 0.3.0 uses exact re:form 0.5.0. Appearance and Profiles adapt to smaller windows, and profile try-ons remain separate from staging a Models or Artwork choice. Explicit choices keep separate Undo steps. Existing settings, defaults, profile IDs, and independent selections are preserved.

Drag inside either preview to orbit, right-drag to pan, or use the wheel to zoom. Visible help lists the modifier and keyboard alternatives, including Frame, Reset, and Escape to cancel a drag. The taller preview retains its camera without preparing another scene.

Use `/lootrstyled inspect` for an optional read-only developer inspector beside the existing workspace. **Capture** inspects the mounted Appearance or Profiles content without opening another document. Ordinary entry keeps the inspector closed. Container, looted state, and Open controls continue to update previews while retaining rotation.

Default includes the selected chest and barrel artwork. Layered trim, emission, and recoloring remain design work. [Verification](docs/verification.md) records tested behavior and limits.

The unreleased 0.4 development line uses exact re:form `0.6.0-dev.3` for quiet setting facts. Its stable runtime family is `>=0.6.0 <0.7.0`, with only that exact development exception. Public 0.3.0 still requires exact 0.5.0. See [runtime compatibility and recovery](docs/runtime-admission.md).

Development uses [the pinned dependencies](gradle/reform.json) and an explicit staged repository for unpublished candidates. [Verification](docs/verification.md#semantic-integration-checks) distinguishes current interface checks from historical renderer and integration evidence. See [development](docs/development.md) for build and fixture instructions.

## Further reading and participation

| Guide                                  | Owns                                                          |
| -------------------------------------- | ------------------------------------------------------------- |
| [Profiles](docs/profiles.md)           | Settings, selection, precedence, profile formats, and exports |
| [Architecture](docs/architecture.md)   | Module boundaries, resource publication, and lifetimes        |
| [Barrel rendering](docs/barrels.md)    | Geometry, state, lighting, culling, and asset costs           |
| [Interface writing](docs/interface.md) | Labels, feedback, and shared UI ownership                     |
| [Development](docs/development.md)     | Prerequisites, commands, fixtures, and artwork handoffs       |
| [Dependencies](docs/dependencies.md)   | Input pins, adapters, updates, and retirement                 |
| [Verification](docs/verification.md)   | Observed checks and their limits                              |
| [Publishing](docs/publishing.md)       | Release checks and pack cutover                               |

Follow [contributing](CONTRIBUTING.md) and [security reporting](SECURITY.md) for changes and disclosures.

## Licensing and attribution

Project code by inherent.design contributors is licensed under [Apache-2.0](LICENSE). Artwork and rigs retain their own terms; [NOTICE](NOTICE) records source permissions and modifications. The selected artwork combines adjusted Pixel Perfection Legacy dark-oak wood, recolored Spectral chest trims and an owner-authored barrel trim pattern.

| Source                                                                               | Authors                          | Contribution                              | Terms                                                                                   |
| ------------------------------------------------------------------------------------ | -------------------------------- | ----------------------------------------- | --------------------------------------------------------------------------------------- |
| [Lootr](https://github.com/LootrMinecraft/Lootr)                                     | Noobanidus and contributors      | Original mod and native container formats | [MIT code; assets reserved](https://www.curseforge.com/minecraft/mc-mods/lootr/license) |
| [Pixel Perfection Legacy](https://modrinth.com/resourcepack/pixel-perfection-legacy) | XSSheep; continued by NovaWostra | Dark-oak wood                             | [Published permissions](https://modrinth.com/resourcepack/pixel-perfection-legacy)      |
| [Spectral](https://modrinth.com/resourcepack/spectral)                               | Fulmine                          | Chest trim artwork                        | [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/)                   |

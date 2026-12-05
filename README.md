![Lootr: Styled in-game showcase of opened and unopened chests and barrels; no shulkers are present](docs/images/lootr-artwork-showcase.png)

# Lootr: Styled

Client-side model and artwork styling for [Lootr](https://modrinth.com/mod/lootr) chests and barrels, developed under inherent.design.

- Inherit supported resource-pack models or choose custom profiles.
- Select Models and Artwork independently, including the bundled Default barrel geometry and artwork.
- Try profiles in interactive previews before changing the draft.
- Adapt supported Fresh Objects resources, or retain native models and lid motion.
- Export artwork or Default barrel geometry for local editing.

## Installation

Supports Minecraft **1.21.1** and **26.3**, on **Fabric** and **NeoForge**. Install the matching game/loader builds of Lootr, [re:form](https://github.com/mannie-exe/reform/releases), and [Lootr: Styled](https://github.com/mannie-exe/lootr-styled/releases) on the client. Follow Lootr's own dependency requirements as well.

Stable re:form versions `>=0.6.0 <0.7.0` are admitted. Development and prerelease versions require an explicitly qualified build; this release admits none. An admitted future patch is not automatically a tested combination. See [runtime compatibility and recovery](docs/runtime-admission.md).

## Settings and previews

Open `/lootrstyled`, or the NeoForge Mods configuration button. Choose Models and Artwork, then **Save and reload resources** to apply them. **Save settings** persists the draft without applying it. Local profiles live under `config/lootr_styled/`.

Appearance edits the draft. Profiles browses the same catalogue and lets you try a profile without changing either saved selection. **Use for Models** and **Use for Artwork** explicitly stage a choice. Undo and Redo operate on that retained draft.

Drag a preview to orbit, right-drag to pan, and use the wheel to zoom. Visible help provides modifier and keyboard alternatives, Frame, Reset, and Escape cancellation. Container, Looted, and Open select static preview poses; the preview does not play Fresh animations or reproduce world lighting.

The editor adapts to smaller windows. Layered trim, emission, and recoloring are not implemented. [Verification](docs/verification.md) records actual coverage and remaining limits.

## Further reading and participation

| Guide                                              | Purpose                                                                |
| -------------------------------------------------- | ---------------------------------------------------------------------- |
| [Profiles](docs/profiles.md)                       | Use settings, create profiles, resolve fallbacks, and export resources |
| [Runtime compatibility](docs/runtime-admission.md) | Required dependencies, admitted versions, and recovery                 |
| [Development](docs/development.md)                 | Set up a checkout, build, inspect, and choose checks                   |
| [Architecture](docs/architecture.md)               | Module boundaries, resource publication, and preview lifetimes         |
| [Barrel rendering](docs/barrels.md)                | Geometry, lighting, state, and asset costs                             |
| [Interface writing](docs/interface.md)             | Action names, navigation, feedback, and retained results               |
| [Dependencies](docs/dependencies.md)               | Update build inputs and native adapters                                |
| [Verification](docs/verification.md)               | Current checks, historical evidence, and limits                        |
| [Publishing](docs/publishing.md)                   | Prepare and verify a release                                           |

Use [GitHub issues](https://github.com/mannie-exe/lootr-styled/issues) for bugs and feature requests. Follow [Contributing](CONTRIBUTING.md) for changes and [Security](SECURITY.md) for private vulnerability reports.

## Licensing and attribution

Code is [Apache-2.0](LICENSE). Artwork and rigs retain their own terms; [NOTICE](NOTICE) records sources, permissions, and modifications.

Default artwork uses adjusted [Pixel Perfection Legacy](https://modrinth.com/resourcepack/pixel-perfection-legacy) dark-oak wood by XSSheep, continued by NovaWostra, and adapted [Spectral](https://modrinth.com/resourcepack/spectral) chest framing by Fulmine under CC BY-NC-SA 4.0. The project owner authored the Default barrel geometry and barrel trim pattern. Lootr is by Noobanidus and contributors; its code and asset terms are distinct. The code license does not relicense these contributions.

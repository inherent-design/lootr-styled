# Publishing

Check release files, hosted downloads, installed packs, and native behavior separately. This guide describes the release procedure; publishing and personal-instance changes still need authorization.

## Prepare the source

Run the following checks from the repository root.

1. Select a stable product version in `mod_version` in [gradle.properties](../../gradle.properties).
2. Resolve the selected public re:form release for every game/loader target and verify the original hashes in [the manifest](../../gradle/reform.json). A staged repository or public predecessor cannot stand in for public availability.
3. Integrate the selected source into main, coordinating with other writers. Preserve unrelated changes and check the resulting source/artifacts, not only a feature branch. Never force-reset work or rewrite published history to obtain a clean source.
4. Complete affected native acceptance and review retained coverage/limits. A bootstrap or four-target build is not renderer acceptance. Verify changed inheritance, precedence, profiles/reload, optional absence, and target-specific behavior where affected.
5. Run the required build, formatter, docs/workflow checks, relevant Java/tooling/resource tests, configured security, and clean-source reproduction.

```sh
./gradlew --no-daemon --max-workers=2 check build
mise run check:docs
mise run check:ci
```

Record the exact source, dependencies, outputs, commands, results, and checks not run. Compare eight artifacts with a clean source checkout using the same tools/dependencies. Archive ordering, timestamps, line endings, and empty-directory handling must reproduce across hosts.

## Review distributions and attribution

Expect four installable JARs and four source JARs in `build/distributions/`. [The verifier](../../tools/verify_distribution.py) checks safe unique archive paths, LICENSE/NOTICE, target/side/dependency declarations, expected content, and excluded foreign/probe/vanilla outputs.

Source JARs must contain project Java sources, no classes or foreign source namespaces. Legacy Fabric stages intermediary `remapSourcesJar`; other targets stage `sourcesJar`. Mutation tests exercise refusals against actual archives.

Review artwork separately from code. Carry sources, permissions, license links, and modification notices in [NOTICE](../../NOTICE); Apache-2.0 code terms do not clear artwork or rigs. Keep permission-pending local inputs out of all public/base/source artifacts. [Artwork handoffs](development.md#artwork-handoffs) covers changed assets. Recheck a security finding's actual applicability rather than borrowing another project's exceptions.

## Main checks and tag promotion

[The workflow configuration](../../mod-workflows.json) pins the shared `mc-mod-workflows` revision, three runners, commands, eight artifact roles, security scope, and draft policy. [The target data](../../gradle/minecraft-targets.json) supplies the same four targets to Gradle, distribution verification, and the workflow. Keep actual remapping, artwork/namespace checks, Java/tooling tests, docs, and formal proofs product-owned. Shared checks establish only their recorded scope; affected native behavior still needs its own evidence.

The generated [build](../../.github/workflows/build.yml) and [release](../../.github/workflows/release.yml) wrappers must match the configured full tooling SHA. Push checks run for all branches, with PR and manual entry also available. Main push checks retain `check-<runner>` bundles, diagnostic output, the Linux core/test inventory, and the security review for 30 days. PR, local, dirty, maintenance, failed, or incomplete results cannot qualify a release.

Create and push an annotated `v<major>.<minor>.<patch>` tag only for the exact successful main commit, with its stable version matching `mod_version`. The release workflow selects that exact main push and attempt, checks artifact digests and configuration, compares all three runners, and stages their checked files without rebuilding. Missing or expired evidence requires main checks again; manual review artifacts cannot replace it.

Release delivery rescans the retained inventory and source under Styled's own scanner settings and policy.

The generated [weekly/manual security check](../../.github/workflows/security-scan.yml) calls the shared maintenance workflow using the same configuration and current core/test inventory. The `provided-packages-v1` policy keeps Styled's HIGH/CRITICAL threshold, with no advisory exemptions. Maintenance builds no distributions and cannot qualify a release.

Local Gradle distribution names use `lootr-styled-<game>-<loader>-<version>.jar`. Shared release bundles use `lootr-styled-<version>-mc<game>-<loader>.jar` and the corresponding `-sources.jar`. They also contain a source ZIP, `release-manifest.json`, and both checksum files.

Historical releases and URLs keep their original names. Update consumers from the actual published manifest rather than guessing URLs.

The shared [command reference](https://github.com/inherent-design/mc-mod-workflows/blob/main/docs/reference.md) describes staging, exact-source selection, durable receipts, and recovery. [Development](development.md#shared-ci-tooling) gives the local commands. The shared tooling replaces the old project release script.

## Publish and verify downloads

Inspect the draft's exact tag, source, title, generated or reviewed notes, manifest, and files. Verify downloaded bytes, sizes, GitHub digests, both checksum files, archive inventories, and their agreement with the qualified output. Keep release notes about user-visible changes and requirements rather than a private run diary.

`release.mode` remains `draft`; publication requires a separate authorized action. If a write outcome is uncertain, reconcile the existing release and asset IDs through the same tool and inspect its durable receipt before retrying. A conflicting asset is a refusal, not permission to replace it.

After publication, repeat downloads anonymously and record public availability separately from local/native checks. The provider workflow promotes the existing published files through the configured delivery policy below. [Verification](verification.md) records release results; a documentation edit does not turn earlier checks into new results.

### Deliver files to Modrinth and CurseForge

[mod-workflows.json](../../mod-workflows.json) selects the shared `mod-v1` profile, client-only delivery, Modrinth project `DUkSyyuO`, and CurseForge project `1865599`. It declares required Lootr/re:form relationships, Fabric API on Fabric, Cloth Config for the legacy Fabric target, and optional EMF/ETF relationships. CurseForge has separate Lootr projects for Fabric and NeoForge; preserve the target-specific mappings. Resource-pack setup is described in the player guides.

The generated [provider workflow](../../.github/workflows/providers.yml) runs after GitHub publication or through manual dispatch for an existing stable tag. It downloads and verifies that tag's original files, manifest, checksums, and notes without rebuilding.

Publication settings have a separate reviewed source revision, allowing an unchanged older GitHub release to reach newly configured provider pages. Future GitHub drafts do not upload until published.

For initial staging, select the existing tag with `mode=plan`, inspect all target files and dependencies, then run `preflight`, `publish`, and `verify`. The provider and target selectors allow bounded recovery. Upload credentials use the organization secrets `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN`; the explicit `CURSEFORGE_API_TOKEN` role maps to `CURSEFORGE_API_KEY` for catalog reads. Never copy token values into source or reports.

File delivery leaves project visibility, descriptions, logos, and other page settings unchanged. The workflow creates file/version records rather than publishing the project page. Authenticated file verification, moderation approval, and anonymous visibility are separate outcomes. If an accepted file is not anonymously visible, keep its original ID and reconcile it; do not re-upload it or change page visibility to make verification pass.

Keep the `provider-publications` branch and per-target receipts. If an upload may have begun, use reconciliation and inspect the recorded ID before retrying; do not delete the receipt or remove rejected dependency metadata to force success. The [shared provider reference](https://github.com/inherent-design/mc-mod-workflows/blob/v0.2.3/docs/reference.md#optional-mod-provider-delivery) explains the commands and recovery procedure.

## Distribution listings

When Modrinth, CurseForge, or another listing is selected, review that host's current requirements before submission. Use the [project description](project-description.md) as the full Markdown listing copy, adapted from the README with absolute documentation and image URLs. Keep it aligned with the player journey and current behavior when either changes.

Review the summary, requirements, game/loader/side tags, dependency relationships, accurate screenshots/icon, changelog, support/source links, attribution, licenses, and applicable disclosures for the selected host.

Use actual project imagery and preserve human/third-party provenance. Check permissions independently of whether a format parser accepts an asset. Do not claim every admitted future patch is tested, or label all contents Apache-2.0 when artwork has different terms. Useful current policy entry points are [Modrinth content disclosures](https://support.modrinth.com/en/articles/16567675-content-disclosures) and [CurseForge moderation policies](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies).

Creating or changing a provider project is separate from file delivery. Completing documentation does not change project settings; the configured published-release trigger selects uploads only to the existing projects above.

### Logo and header assets

Use **1024×1024 for the square logo master** and **2048×512 for the horizontal header master** as dimension references. These master sizes and the platform-specific export sizes below are project recommendations, not platform requirements.

| Artwork | Editable master                                        | Stable PNG destination |
| ------- | ------------------------------------------------------ | ---------------------- |
| Logo    | [assets/logo.fig](../../assets/logo.fig), 1024×1024    | `assets/logo.png`      |
| Header  | [assets/header.fig](../../assets/header.fig), 2048×512 | `assets/header.png`    |

The masters are OpenPencil/Figma `.fig` documents, each with an Artwork page and one selected design frame. Export that frame to its matching PNG; use another editor or source format if needed, while preserving these dimensions and destinations.

Keep editable originals under `assets/` and the finished PNG destinations stable. The shared Gradle build copies both PNGs unchanged into `assets/lootr_styled/` in every runtime and source JAR; editable FIG files stay out of those JARs.

Fabric uses `logo.png` through its `icon` declaration. NeoForge 1.21.1 uses it through `logoFile`, while NeoForge 26.3 uses `iconFile` for the logo and `bannerFile` for `header.png`. Provider-specific resized uploads can use the recommendations below; exporting a new PNG does not update a project page.

Use relative image paths in repository Markdown. External project descriptions use `https://raw.githubusercontent.com/inherent-design/lootr-styled/main/assets/logo.png` and `https://raw.githubusercontent.com/inherent-design/lootr-styled/main/assets/header.png`. Those direct image URLs become usable after the finished exports are committed and pushed. Keep those names stable when changing the authoring tool or internal source arrangement.

Preserve the editable originals and applicable artwork credits. PNG supports transparent backgrounds; check the result against both light and dark surfaces, and keep the icon recognizable at small menu sizes.

| Destination              | Recommended export           | Published requirements and limits                                                                                                                                                                                                                                                                                                        |
| ------------------------ | ---------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Modrinth project icon    | 512×512 PNG, at most 256 KiB | The [platform changelog](https://modrinth.com/news/changelog/web/1790155862) raises the upload limit to 512 KiB, while the [API reference](https://docs.modrinth.com/api/operations/changeprojecticon/) still specifies 256 KiB. The smaller export budget accommodates both. Neither source specifies pixel minimum/maximum dimensions. |
| CurseForge project logo  | 400×400 PNG                  | The [submission guide](https://support.curseforge.com/support/solutions/articles/9000199552-overview-of-the-project-submission-page) specifies a square PNG of at least 400×400; larger images are downscaled. It does not specify a maximum pixel dimension or file size.                                                               |
| Fabric / Mod Menu icon   | 256×256 PNG                  | The [Fabric specification](https://docs.fabricmc.net/develop/loader/fabric-mod-json#icon) requires a square PNG and recommends power-of-two dimensions. It mentions 128×128 as common, not mandatory, and gives no fixed pixel minimum/maximum.                                                                                          |
| NeoForge 26.3+ list icon | 256×256 PNG                  | The [new mod-list fields](https://github.com/neoforged/Documentation/issues/372) use `iconFile`, displayed at 24×24 GUI pixels. That display size is not a required source size; the linked documentation gives no source pixel minimum/maximum.                                                                                         |
| NeoForge 26.3+ header    | 512×128 PNG                  | `bannerFile` is recommended to be rectangular and is displayed with a height constrained to 50 GUI pixels. Source pixel bounds and a required aspect ratio are not specified; 4:1 is our export choice.                                                                                                                                  |

NeoForge 1.21.1 uses the older [`logoFile` field](https://docs.neoforged.net/docs/1.21.1/gettingstarted/modfiles/) rather than the separate modern icon/banner fields. Check the chosen image in that menu as well. On modern NeoForge, `logoFile` is deprecated and falls back to the banner; use `iconFile` and `bannerFile` for their respective roles.

Recheck the linked host requirements before onboarding or replacing an asset; an unspecified limit does not imply unlimited uploads. Review actual menu scaling and provider crops before accepting an export.

## Pack integration

Pack maintainers select a compatible set of public runtime artifacts, preserve settings, worlds, and independently owned resources, and check effective resource order in the installed pack. Remove only duplicate Lootr-specific contributions; do not discard pack-owned vanilla composition, Atlas, or relighting tools as part of this addon release.

Source/lock updates, derived exports, installed files, a running client, and a running server are different states. Follow the pack's installation/recovery procedure and obtain authorization before changing a personal instance. The [historical pack procedure](https://github.com/inherent-design/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/publishing.md) preserves the earlier Prism ledger/release-identity checks.

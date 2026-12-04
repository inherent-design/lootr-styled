# Publishing

Release artifacts, hosted availability, installed packs, and native behavior need separate evidence. This guide describes an authorized release; it does not grant publication or instance-operation authority.

## Prepare the source

Run the following checks from the repository root.

1. Select a stable product version in `mod_version` in [gradle.properties](../gradle.properties).
2. Resolve the selected public re:form release for every game/loader target and verify the original hashes in [the manifest](../gradle/reform.json). A staged repository or public predecessor cannot stand in for public availability.
3. Integrate/reconcile the selected source into main with other writers. Preserve unrelated changes; qualify the resulting source/artifacts, not only a feature branch. Never force-reset work or rewrite published history to obtain a clean source.
4. Complete affected native acceptance and review retained coverage/limits. A bootstrap or four-target build is not renderer acceptance. Verify changed inheritance, precedence, profiles/reload, optional absence, and target-specific behavior where affected.
5. Run the required build, formatter, docs/workflow checks, relevant Java/tooling/resource tests, configured security, and clean-source reproduction.

```sh
./gradlew --no-daemon --max-workers=2 check build
mise run check:docs
mise run check:ci
```

Retain exact source, dependency and output identities, commands, outcomes, and omissions. Compare eight artifacts with a clean source checkout using the same tools/dependencies. Archive ordering, timestamps, line endings, and empty-directory handling must reproduce across hosts.

## Review distributions and attribution

Expect four installable JARs and four source JARs in `build/distributions/`. [The verifier](../tools/verify_distribution.py) checks safe unique archive paths, LICENSE/NOTICE, target/side/dependency declarations, expected content, and excluded foreign/probe/vanilla outputs. Source JARs must contain own Java sources, no classes or foreign source namespaces. Legacy Fabric stages intermediary `remapSourcesJar`; other targets stage `sourcesJar`. Mutation tests exercise refusals against actual archives.

Review artwork separately from code. Carry sources, permissions, license links, and modification notices in [NOTICE](../NOTICE); Apache-2.0 code terms do not clear artwork or rigs. Keep permission-pending local inputs out of all public/base/source artifacts. [Artwork handoffs](development.md#artwork-handoffs) covers changed assets. Recheck a security finding's actual applicability rather than borrowing another project's exceptions.

## Main checks and tag promotion

[Main CI](../.github/workflows/build.yml) checks all targets on Linux, Windows, and macOS, alongside docs, formal checks, and configured security. Main push runs retain three artifact sets and the resolved core/test inventory for three days. Download and compare the actual runner files with each other and the retained qualified outputs.

Create and push an annotated `v<major>.<minor>.<patch>` tag only for the exact successful main commit, with its stable version matching `mod_version`. [The tag workflow](../.github/workflows/release.yml) requires that exact main push run and unexpired artifacts. Manual review artifacts cannot replace it. If checks or retention are missing, finish/rerun main checks, then rerun the tag workflow; do not substitute another commit.

The tag scans the retained inventory and source again without rebuilding. [release.py](../tools/release.py) validates a clean tagged source, stable version, all three identical eight-file sets, and archive inventories. It creates a draft containing the eight JARs and SHA256SUMS/SHA512SUMS. A failed/interrupted upload requires inspection of the existing draft/assets before retry, not overwriting an existing release.

## Publish and verify downloads

Inspect the draft's exact tag, source, title, changelog, and ten assets. Keep release notes about actual user-visible changes and requirements; do not paste a private run diary. Verify downloaded draft bytes, sizes, GitHub digests, both manifests, and archive contents against the qualified outputs.

After explicit publication, repeat downloads anonymously. Verify public release state, final URLs, both manifests, all eight archive CRCs/content, and exact first-output hashes. Record that public handoff separately from local/native qualification. Workflows prepare drafts; they never publish automatically.

[Verification](verification.md) records executed releases. A newly edited description or guide does not retroactively change a published artifact or refresh its tests.

## Distribution listings

When Modrinth, CurseForge, or another listing is selected, review that host's current requirements before submission. Adapt the player-facing summary, installation, game/loader/side tags, dependency relationships, accurate screenshots/icon, changelog, support/source links, attribution, licenses, and applicable disclosures. A repository README is not automatically a suitable store description.

Use actual project imagery and preserve human/third-party provenance. Check permissions independently of whether a format parser accepts an asset. Do not claim every admitted future patch is tested, or label all contents Apache-2.0 when artwork has different terms. Useful current policy entry points are [Modrinth content disclosures](https://support.modrinth.com/en/articles/16567675-content-disclosures) and [CurseForge moderation policies](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies).

No provider project/account, upload, or publication follows automatically from completing the documentation or GitHub release.

## Pack integration

Pack maintainers select one coherent public runtime tuple, preserve existing settings/worlds and independent resource owners, and verify effective resource order in their selected installed context. Remove only duplicate Lootr-specific contributions; do not discard pack-owned vanilla composition, Atlas, or relighting tools as part of this addon release.

Source/lock updates, derived exports, installed files, a running client, and a running server are different states. Follow the pack's own installation/recovery procedure before separately authorized instance changes. The [historical pack procedure](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/publishing.md) retains the earlier Prism ledger/release-identity checks; it grants no authority to operate a personal instance.

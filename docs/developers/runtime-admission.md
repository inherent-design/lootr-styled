# Runtime dependency admission

The exact version used to build Styled, the versions it accepts at runtime, and the version selected by a pack are separate. Admission allows a compatible update to be tried; it does not install it, update a pack, restart Minecraft, or test a future release.

## Required re:form library

The [manifest](../../gradle/reform.json) records original four-target JAR hashes, the API floor/ceiling, and exact development exceptions. Stable admission is `>=0.8.0 <0.9.0` on Fabric and `[0.8.0,0.9.0)` on NeoForge. A reviewed floor RC adds a disjoint exact singleton to the NeoForge envelope because Maven orders it below the stable floor; the early guard still rejects every unlisted candidate. The build generates loader declarations and the early policy from the same facts. Published artifacts keep their own metadata.

Both entrypoints check raw installed metadata before settings, owners, workers, or listeners register. The guard rejects beta, snapshot, unknown schemes, and unlisted prereleases. An exact reviewed `x.y.z-dev.N` or `x.y.z-rc.N` needs its own manifest exception. The exact build baseline is public `0.8.0`, with no private exceptions. Development builds, release candidates, and the private 0.7 series are refused. Public 0.7 libraries do not supply the explicit preview-presentation APIs used here. Published Styled releases retain their own requirements. SemVer build metadata such as the suffix `+build.2` does not make a stable version a prerelease; the version must still satisfy the bounds. Arbitrary game/loader suffixes are not stripped. The next family's prerelease remains refused even if a loader orders it below the final upper bound.

re:form is mandatory when Enabled is false or Fresh Objects is Off as well. Optional rendering fallback cannot replace a missing settings library.

## Startup failures and recovery

| Code                     | Meaning and recovery                                                                                                                                                                                                                                                                             |
| ------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `reform.runtime_refused` | Installed version is outside policy. The report names the installed value, family, baseline, and pre-registration refusal. Install the matching game/loader library or restore the previous compatible mod pair. Disabling Fresh Objects is not a workaround.                                    |
| `reform.policy_invalid`  | Packaged policy is absent or inconsistent. Reinstall the correct Styled artifact.                                                                                                                                                                                                                |
| `reform.linkage_failed`  | An original linkage failure occurred after initialization entered. Startup stops with its cause retained. Registration may have begun; inspect the original error and restore the coherent dependency set before restarting. No rollback, unloaded hook, or safe same-process retry is promised. |

A later failure may come from another dependency; passing admission does not attribute every error to re:form. VM/resource failures and errors after initialization begins must not be hidden by optional fallback. Keep diagnostics in loader/log output when the settings UI cannot open, without repeated per-frame warnings.

## Optional resources and native fallback

EMF/ETF/Fresh adaptation has its own [version/resource prerequisites](dependencies.md#optional-resources-and-coupled-updates) and [rig contract](../profiles.md#chest-rigs). Off never enters the optional adapter. Missing optional content is unavailable, not an invented error. Unsupported metadata/rigs retain the requested choice and use declared native fallback. Auto does not force an unavailable or unsupported rig to load.

Do not add an unconditional optional-mod predicate that blocks an installation whose adapter is inactive. Lootr's own required upstream dependencies still apply. A fallback is safe only where the complete affected unit can remain inactive before effects. Failed injection, entered native work, persistence failure, or uncertain publication cannot be hidden by catching and continuing. Admission never rewrites saved settings to Off or grants automatic quarantine/relaunch.

## Reporting and maintenance

[Settings/application behavior](../profiles.md#save-apply-and-recover) distinguishes edited, saved, pending reload, and observed running appearance. A failed reload preserves a confirmed save; an uncertain write needs inspection before retry. Human feedback, Details, commands, and logs use the same typed facts rather than parsing captions.

Report the affected unit, installed raw version, build baseline, attempted family, side/context, effective state, failed boundary/cause, fallback consequence, related prerequisites, and available recovery where observed. Leave missing facts unknown. An admission log records an attempt; it does not confirm correct runtime behavior.

A reviewed private exception must fall inside its declared family and use an explicit engineering repository. It admits no sibling candidate and does not replace four exact hashes. Keep loader envelopes and guards consistent, without overlapping Maven unions. A private pin advance does not automatically raise the API floor.

Review bounds/exclusions when APIs, target prerequisites, known-bad releases, or private hooks change. Check baseline/minimum, newer synthetic stable values, upper/older bounds, missing providers, qualifiers, exact exceptions, refusal before callbacks, and retained entered-error causes on every target. Use real artifacts before claiming newer behavior. Batch affected checks instead of replaying unrelated world/render matrices. [Verification](verification.md) owns results; [Publishing](publishing.md) owns public dependency/delivery gates. Policy maintenance grants no instance update or publication authority.

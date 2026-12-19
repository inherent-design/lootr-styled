# Runtime dependency admission

Engineering inputs, accepted installed versions, and pack selections are separate. An admission range allows an update attempt; it does not install the update or establish that every release in the range was tested.

## Required re:form library

[gradle/reform.json](../../gradle/reform.json) records the exact four-target build hashes, API bounds, and any reviewed development exceptions. The build generates loader declarations and the early guard policy from those facts.

The stable API family is `>=0.9.0 <0.10.0` on Fabric and `[0.9.0,0.10.0)` on NeoForge. Compatible patches within that family do not require an engineering-pin update just to start; the exact build baseline remains in the manifest.

Both entrypoints inspect raw installed metadata before registering settings, workers, owners, or listeners. Beta, snapshot, unknown version schemes, and unlisted prereleases are refused; the current development build admits only the exact candidate recorded in the manifest.

re:form is mandatory even when Enabled, Fresh Objects, or Pot textures is Off. Optional rendering fallback cannot replace the settings library.

## Startup failures and recovery

The loader/log report remains available when the settings UI cannot open. Use its code and installed version to choose recovery, without attributing unrelated dependency failures to re:form.

- **`reform.runtime_refused`:** the installed value is outside the declared policy. Install the matching game/loader library or restore the previous compatible mod pair; disabling Fresh Objects does not bypass the requirement.
- **`reform.policy_invalid`:** the packaged policy is absent or inconsistent. Reinstall the correct Styled artifact.
- **`reform.linkage_failed`:** initialization entered and encountered an original linkage failure. Registration may have begun; retain the cause and restore a coherent dependency set before restarting.

A linkage failure does not promise rollback, unloaded hooks, or safe same-process retry. VM/resource errors and failures after initialization begins must not be hidden as optional absence or repeated per-frame warnings.

## Optional resources and native fallback

EMF/ETF/Fresh adaptation has its own [version/resource requirements](dependencies.md#optional-resources-and-coupled-updates) and [rig contract](../profiles.md#chest-rigs). Off does not enter the automatic adapter; unsupported or absent content retains the requested choice and uses the declared native fallback.

Pot textures Auto reads compatible installed artwork rather than another mod's classes. Unsupported image size, alpha, or animation keeps Lootr's body with a diagnostic; Off disables that transfer; an unavailable Auto request is not silently rewritten to Off.

Do not make an inactive optional adapter's dependency a universal startup requirement. Lootr's own mandatory dependencies still apply, and Auto cannot force an unsupported resource or model to load.

Fallback is safe only where the complete affected unit can remain inactive before effects. Failed injection, entered native work, persistence failure, and uncertain publication must not be hidden by catching and continuing.

Admission never rewrites a choice to Off or grants automatic quarantine or relaunch. [Settings/application behavior](../profiles.md#save-apply-and-recover) keeps edited, saved, pending reload, and running appearance distinct.

## Private candidates and version parsing

A reviewed candidate needs an exact `x.y.z-dev.N` or `x.y.z-rc.N` exception inside the declared API family, plus an explicit engineering repository. It admits no sibling candidate and does not replace the four original build hashes.

When a floor candidate sorts below the stable minimum in Maven, the NeoForge envelope uses a disjoint exact singleton. Keep that envelope and the early guard consistent without overlapping unions; a private build-pin advance does not automatically raise the API floor.

Stable SemVer build metadata, such as `+build.2`, is not a prerelease and must still satisfy the family bounds. Arbitrary game/loader suffixes are not stripped, and the next family's prerelease stays refused even if a loader sorts it below the final upper bound.

Published artifacts retain their own metadata. Changing current source policy does not alter an already-published mod's requirements.

## Reporting and maintenance

Human feedback, Details, commands, and logs use the same typed observations rather than parsing captions. A failed reload retains a confirmed save; an uncertain write requires inspection before retry.

Reports retain the affected unit, installed raw version, build baseline, attempted family, side/context, effective state, cause, fallback consequence, prerequisites, and available recovery where observed. Missing facts remain unknown; an admission log confirms an attempt, not correct runtime behavior.

Review bounds when APIs, native hooks, target prerequisites, or known-bad releases change. Keep reproducible build pins separate from a supported update family, and qualify real artifacts before claiming newer behavior.

Check the affected cases on every target:

- Baseline/minimum and newer synthetic stable versions
- Upper/older bounds, missing providers, and qualifiers
- Exact exceptions and refusal before callbacks
- Original causes retained after initialization enters

Synthetic strings test policy, not a future library's behavior. [Verification](verification.md) records executed results, and [Publishing](publishing.md) covers delivery requirements; this maintenance policy grants no instance or release authority.

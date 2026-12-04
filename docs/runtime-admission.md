# Runtime dependency admission

Keep three contracts separate: exact build/test inputs, admitted runtime versions, and the exact versions selected for an installation. A runtime range permits compatible updates to be attempted; it does not update a pack, install a dependency, restart Minecraft, or verify a future release.

## Required re:form library

The [manifest](../gradle/reform.json) records exact four-target build/test artifacts and hashes, separately from the checked API floor and runtime ceiling. Stable runtime admission is `>=0.6.0 <0.7.0`: Fabric declares that predicate, and NeoForge declares `[0.6.0,0.7.0)`. The build generates loader declarations and the early qualifier policy from these same facts. Published artifacts retain their own metadata; changing source never changes an existing release.

Both loader entrypoints check the raw installed re:form metadata before registering settings, owners, workers, or listeners. The early guard rejects beta, RC, snapshot, unknown schemes, and development versions unless the exact `x.y.z-dev.N` candidate is explicitly listed in `runtimeDevelopmentVersions`. The current development-exception list is empty. Semantic version build metadata such as `0.6.1+build.2` is stable; arbitrary game or loader suffixes are not silently removed. The guard also rejects the next family's prerelease even if a loader's version ordering includes it below the final ceiling.

A reviewed development exception must belong to the declared API family and resolve from an explicit repository for engineering checks. It never admits sibling candidates or replaces the four exact artifact hashes. Loader envelopes and the early guard must agree; do not create overlapping Maven unions. A development pin advance does not automatically raise the minimum supported API.

Development candidates are engineering inputs, not public releases. Synthetic newer stable version strings test admission decisions, not future provider behavior. A sibling candidate, beta, RC, or the next minor requires its own review. New APIs, changed target/loader requirements, known-bad releases, or private hook changes require a reviewed floor, ceiling, exclusion, or exact exception and affected checks. Do not describe every admitted release as tested.

re:form is mandatory, even when Enabled is false or Fresh Objects is Off. A missing or incompatible library prevents startup; it cannot safely be treated as an optional rendering adapter. `[reform.runtime_refused]` names the installed version, admitted family, build baseline, and recovery before settings registration. Install the compatible library for the same game and loader, or restore the previous compatible mod pair. Do not suggest disabling Fresh Objects as a workaround for a missing settings library.

`[reform.linkage_failed]` preserves an original linkage error after initialization entered and stops startup. Its original failed contract may belong to another dependency; admission does not attribute every later error to re:form. Registration may have begun; no rollback, unloaded hook, or safe retry in that process is promised. Stop the failed launch, inspect the original error, and restore the compatible dependency set before restarting. Other failures, including VM/resource errors, are not converted to optional success. `[reform.policy_invalid]` identifies a missing or inconsistent packaged policy and directs reinstalling the correct Styled artifact.

The quiet setting facts use the original Styled document, its cached editor observations, and the existing resource reload result. They add no configuration field, writer, or automatic application. [Profiles](profiles.md#selection-and-input-ownership) describes the captions and timing. [Verification](verification.md#semantic-integration-checks) distinguishes historical native results from the current candidate's actual checks.

## Optional resources and native fallback

The existing EMF/ETF/Fresh resource path remains a separate conditional adaptation. [Dependencies](dependencies.md#optional-resources-and-coupled-updates) owns its version/resource prerequisites; [profiles](profiles.md#chest-rigs) owns rig admission and native fallback. This policy adds no new optional provider, automatic quarantine, restart override, or UI.

Fresh Objects Off must not enter the optional adapter. Missing optional content is unavailable, not an invented error. Unsupported metadata or an unsupported effective rig retains the requested choice and uses the declared native fallback at its existing bounded boundary. Requested On does not bypass readiness. Do not add an unconditional optional-mod loader predicate that blocks an installation whose adapter is inactive. An upstream dependency required by Lootr remains required by that upstream contract.

Do not catch and continue after a failed required injection, partially executed native operation, persistence failure, or uncertain resource publication. A fallback is safe only where the complete affected unit can remain inactive before its effects. The settings owner, compiler generation, native publication, and operation receipts retain their existing authorities; an admission failure never rewrites saved settings to Off.

## Reporting and maintenance

Keep edited, saved, pending reload, and observed running appearance separate. Save persists; Save and reload resources additionally requests and verifies resource application. A failed reload does not erase a confirmed save. A failed or uncertain write requires inspection before retry. No generic automatic disable or relaunch is implemented.

Use existing typed profile, resource, and operation facts for UI, Details, commands, and logs. Retain the affected dependency/unit, raw installed version, engineering baseline, attempted family, side/context, effective state, reason, failed boundary, fallback consequence, related prerequisites, and safe recovery wherever that boundary supplies them. Do not fabricate observations that the current report cannot provide. Keep startup failures usable in loader/log output when the settings UI cannot open; avoid repeated per-frame warnings. A single admission log describes an attempt, not a runtime verification certificate.

For the next patch or development successor, preserve exact engineering and pack pins, inspect actual loader declarations and the early qualifier guard on every supported target, and check baseline/minimum, newer synthetic stable values, upper and older bounds, missing providers, qualifiers, and exact candidate exceptions. Exercise refusal before callbacks and preserve entered-error causes. Use real artifacts before claiming newer behavior; batch changed seams rather than replaying unrelated render/world/editor matrices. [Publishing](publishing.md) owns normal release and provider-first gates. Admission alone does not authorize publication or instance updates.

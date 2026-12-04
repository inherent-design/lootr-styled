# Verification

This page separates current release checks, retained historical results, and unverified behavior. Procedures live in [Development](development.md) and [Native checks](native-checks.md); contracts live in their owning guides. A source review, successful build, native callback, and viewed image establish different things.

## Current release

[Release 0.4.0](https://github.com/mannie-exe/lootr-styled/releases/tag/v0.4.0) was published on 4 December 2026 from `d7110475a3e51633ae023ef9d66390cea29d193b`. It builds against public re:form 0.6.0. [Runtime admission](runtime-admission.md) owns the admitted stable family; synthetic newer-version tests do not qualify future provider behavior.

| Check                     | Observed result                                                                                                                         |
| ------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| Required Java checks      | 937 JUnit results; no failures, errors, or skips                                                                                        |
| Repository tools          | 138 tests and 84 local documentation links                                                                                              |
| Public library resolution | Four exact game/loader JARs resolved without a staged/local fallback; anonymous provider downloads and both checksum manifests verified |
| Clean-source assembly     | Eight files and 1,144 ordered archive entries reproduce the retained release outputs                                                    |
| Hosted main checks        | Linux, Windows, macOS, docs, formal checks, and configured security pass                                                                |
| Runner agreement          | All 24 downloaded runner archives equal the qualified eight-file set                                                                    |
| Tag delivery              | Promotes that exact main run's artifacts without rebuilding; fresh configured security passes                                           |
| Public assets             | Ten anonymous downloads match GitHub digests, both manifests, archive CRCs, and the qualified eight JARs                                |

The [main run](https://github.com/mannie-exe/lootr-styled/actions/runs/47350965795) and [tag run](https://github.com/mannie-exe/lootr-styled/actions/runs/47351545258) retain their actual source identities. The code and native checks ran on `91197b850f0e6b47ba6247aaac7b55852e8945d4`; the final source adds only LF checkout handling for `.properties`. The three final runners reproduce those exact archives. The earlier Windows directory-change failure and source-JAR CRLF mismatch remain separate negatives, followed by the portable listing check and LF correction.

## Development settings interface

The packaged-client cases below use the release pair above. They exercise mounted controls through the independent development consumer.

### Semantic integration checks

The release runs four initial editor/preview clients on macOS, one for each advertised game/loader target. Each loads packaged Styled and public re:form archives through the independent consumer, with loader-remapped runtime copies distinguished from original inputs.

| Scope                   | Result and limit                                                                                                                                                                                                                 |
| ----------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Original settings owner | Appearance and Profiles retain the same document, draft, history, source file, and preparation ownership                                                                                                                         |
| Field facts             | Four original fields report client applicability and Reload resources timing                                                                                                                                                     |
| Footer geometry         | Four generated Enabled/Fresh Objects footer rectangles lie below their controls; they are offscreen at capture, so this is not optical alignment evidence                                                                        |
| Preview input           | Both eight-action camera journeys, root mouse action admission, outside capture/Escape, and same-capture parent reflow pass                                                                                                      |
| Home and retirement     | Header/history/Home and source-preservation checks pass; tracked input, output, and native preview ledgers end at zero                                                                                                           |
| File repair and Retry   | A separate NeoForge 1.21.1 case retains malformed-file refusal, retries it without opening an editor, then opens one original editor after explicit fixture-file repair, removes stale unavailable feedback, and closes normally |

All five launchers return zero; each exact owned native PID is independently absent. Child exit codes are not separately exported. Desktop access is released before result retention. Seven original images were viewed, including real profile previews and unavailable/recovered editor bodies.

These cases do not open worlds or qualify a full pack, Fresh animation playback, every field's optical layout, or new save/reopen behavior. Recovery runs only on NeoForge 1.21.1. The current screenshots and reports retain those limits.

## Historical coverage

The [immutable pre-rewrite verification record](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md) preserves the detailed candidate pairs, failures, measurements, and test chronology. It describes those inputs, not new executions on this documentation revision. Its references to pending work and earlier current versions remain historical statements.

The same historical record is available offline with `git show d7110475a3e51633ae023ef9d66390cea29d193b:docs/verification.md`.

| Record                                                                                                                                                                               | Useful evidence retained there                                                                                                                                                                       |
| ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [Earlier packaged checks](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#earlier-packaged-checks)                     | Four-target settings/navigation, unopened Home, unavailable files, title pixels, full-document history, source conflicts/import, profile search/completion, preparation cancellation, and retirement |
| [Targeted checks](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#retained-targeted-checks)                            | Real window reflow, invalid input, language/font changes, retained operations, and exact target-specific limits                                                                                      |
| [Barrel and artwork checks](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#barrel-geometry-and-artwork)               | Native bake/mips, packed/native-slot variants, six-way lighting/state selection, unchanged model/alpha/non-trim pixels, and asset comparisons                                                        |
| [Original client matrix](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#native-clients)                               | World container scenes, optional Fresh AUTO/OFF/absent cases, resource generations, and independent copper parts on the stated older pairs                                                           |
| [Installed projection checks](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#release-010-pack-and-publication-checks) | The selected NeoForge 1.21.1 Prism shader-off/on scenes, actual resources, settings/reload/export, and neighbor cases; not general pack acceptance                                                   |
| [Measurements](https://github.com/mannie-exe/lootr-styled/blob/d7110475a3e51633ae023ef9d66390cea29d193b/docs/verification.md#measurements-and-evidence-limits)                       | Host-specific callback/preparation observations, capture timing, retained runtime witnesses, and limitations                                                                                         |

Follow the actual candidate row when reusing evidence. Old partial-GPU-failure, language, shader, accessibility, and world limits do not disappear because a newer editor or library passes. A successful source-only pack intake does not establish an installed or running tuple.

## Evidence limits

Native handlers and key/window events are driven programmatically. These checks do not qualify physical mouse/keyboard/IME behavior, spoken narration, every language/font, uninterrupted OS focus, other operating systems' rendering, device loss, or arbitrary shader/resource combinations.

Widget bounds, completed draws, image writes, GPU consumption, and display presentation are separate observations. Logical reflow within one tick is not an OS window-resize test. An offscreen field rectangle is not a visible screenshot of that field.

Callback timings and tracked allocation peaks describe their measured host and selected workload. They are not portable frame-time thresholds, exact heap/driver allocations, long-duration leak tests, or a guarantee that Minecraft/Sodium avoids rebuilding a section. Current preview budgets remain admission limits, not physical-memory measurements.

A failed reload future does not simulate a partially completed renderer or uncertain filesystem write. A cancellation request is not rollback. Save and reload are separate operations; a confirmed save survives later application failure, and backend busy/source checks remain authoritative.

## Formal and security checks

[Model laws](../proofs/LAWS.bend) and [Bend proofs](../proofs/PROOF.bend) cover explicit policy/publication models; [Lean bounds](../proofs/Bounds.lean) cover subtraction-first admission and stale publication. Thirty-two compiled vectors exercise the Java compiler in every test lane, with deliberately broken precedence and disagreement controls. These are separate kernel/Java receipts, not proofs of the complete implementation, filesystem, or renderer.

Configured Trivy checks report no HIGH/CRITICAL vulnerabilities in the resolved core/test inventory and no HIGH/CRITICAL source secrets for the release. That scope excludes many game, loader, mod, and resource dependencies. It is not whole-installation security certification.

Retain compact exact inputs, source and archive identities, commands, outcomes, representative images, and limits before removing owned disposable output. A failing report remains useful evidence even when its later correction passes.

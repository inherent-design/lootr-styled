# Interface writing

Write for the person using the control, then put developer detail in a clearly separate context. Use familiar words and established captions, without marketing, dramatic fragments, or implementation-first labels.

Aim for five or six words per routine sentence when meaning permits. Use another short sentence for a needed condition; keep exact units, placeholders, action names, and safe recovery even when they need more words. Labels can be shorter than sentences.

## Prose, lists, and tables

Use one to four sentences per ordinary prose paragraph, usually about two. Paragraphs introduce context, explain a relationship, or mark a context switch; do not pad them to hit a count.

Lists can use short, natural phrases for choices or steps. Keep their grammar consistent and supply context in prose rather than turning a dense paragraph into a dense list.

Use tables for meaningful requirements, quantities, changing values, or qualitative comparisons. A Setup cell describes an extra action or condition; leave it empty when no additional setup is needed, rather than filling it with the component's purpose.

Avoid competing full explanations. Rare short references or preambles can connect distant material, but developer contracts, verification records, and checkpoints retain their distinct provenance even when they discuss the same behavior.

Keep current guidance independent of release narration. Versions belong in actual requirements, API floors, migration instructions, exact inputs, and historical verification; attribution belongs in credits and notices.

## Actions and values

Name actions for their effects: Save settings, Reload resources, Open profiles folder, and Export editable artwork. Save alone must not imply application. Defaults loads declared appearance defaults; Revert restores the editor's observed starting values. Explain a less obvious effect in a tooltip.

Readable captions do not change data. Fresh Objects and Pot textures each offer `AUTO` and `OFF`, with the same captions in editing and review. The Fresh Objects migration reads legacy `ON` as `AUTO`; changing that value is separate from renaming a caption and does not write the file automatically. Invalid/unknown input stays visible and repairable.

Request a shared presentation API rather than renaming enums, changing codecs, or reordering fields to obtain a label.

Selectors show a profile's optional `title`, falling back to its ID. Keep the exact ID in saved settings, tooltips, and Details. Built-in titles are Default and Inherit resource packs; custom profiles follow the same rule.

## Navigation and responsive layout

Use re:form's public layout declarations. Appearance groups Enabled and Pot textures under Styling, and Models/Artwork under Profile selection. Fresh Objects contains the automatic chest-model integration.

The Appearance row stacks in authored order when width no longer fits. Tall content scrolls within the wide columns. Values and validation stay independent.

Below a control's declared minimum, show the shared layout limit rather than clipped controls. Widening the window restores access without changing values.

Navigation follows that rendered order. re:form owns chooser structure, manual-ID containment, and action presentation; Styled supplies grouping, metadata, wording, and effects.

Choose navigation depth from the actual tasks. Styled is client-only, so Client is not a useful split: prefer direct feature pages or a meaningful concern → feature grouping. Use mod → feature for integrations only when that grouping helps discovery, and add host distinctions only for real client, server, or world differences. Keep integration participants in help, search, or Information; a navigation label is not a dependency requirement.

Keep one native navigation route per task and reuse the original document, draft, and history. Do not add a parallel single-page selector or another document inventory. Profiles remains a browsing, trying, selecting, and export task; saving, reload, retry, and Inspect resources stay with appearance settings. A menu change must retain complete custom sections and their canonical field controls, status, and Information.

Keep field help to its purpose. Put source precedence, fallback rules, application detail, and adapter diagnostics in contextual information. Quiet setting facts and labeled alternatives describe the same observations; labels must not substitute for actual applicability, readiness, or running state.

Keep ordinary help stable when a choice is unavailable. Describe availability through the original guard, status, Information, and narration rather than appending repeated inactive notices to help. A navigation label does not create a dependency or permission; Fresh Objects and pot adaptation keep their own requirements and fallbacks.

When wording changes layout, check affected wrapping, narrow windows, text scale, keyboard focus, and narration. Preserve translation keys and arguments where meaning is unchanged, including plurals, units, sentinels, and fallback meanings. Use text alongside color/icons. [Verification](verification.md#development-settings-interface) records the checks performed; it does not promise accessibility in every language.

## Selection and previews

Appearance's inline lists edit one field in the original complete draft. Manual IDs and completion use that field's original input buffer. Collapsing the labeled ID group retains the draft and returns focus to the live disclosure. Search and keyboard focus do not stage a choice.

Profiles browses the same catalogue with an explicit Models/Artwork audition role. Inspecting a row does not select or apply it.

Try for Models and Try for Artwork request a read-only candidate; Select for Models and Select for Artwork edit the corresponding field in the same draft.

Preview my selections returns to that draft. Keep inspected, auditioned, draft, saved, and applied selections distinct.

Keep the trying-versus-selecting explanation near the profile browser. Avoid repeating the same explanation above every action. The shared browser places list and preview beside each other when they fit, otherwise stacking them while retaining query, inspected ID, caret, and focus.

A: Current appearance names the available applied resource snapshot. B: Selected appearance names the edited choice or active audition and appears only when it differs. When valid inputs and space are available, prepare A automatically through the original owner's guarded preparation path. A saved file alone does not update A.

Container, Looted appearance, and physical pose are independent preview parameters. Offer Barrel open only for barrels, and Lid position only for chests.

The lid slider has adjacent exact input; pointer steps must not narrow the accepted numeric domain.

Accepted subject changes use the shared bounded automatic lane; camera gestures redraw without another scene preparation.

Keep static-pose limits visible, including rigs without a movable lid. The viewport is keyboard reachable and has no separate Show preview action.

Present camera controls as a readable list below the preview, without repeating it in a hover tooltip. Ordinary drag orbits, Shift-drag pans, and Shift-scroll zooms. An unmodified wheel event stays available to the surrounding page. Preserve keyboard alternatives and narration; the visible guide and actual input policy must agree.

Hiding a view retires its graphic interest while retaining local subject/camera state. Returning may admit the initial current preview again when valid inputs become available; it must not repeat a settings edit, export, save, or reload.

Explicitly discarding the owner retires its task views; reopening binds a fresh owner. Keep the existing design system rather than adding another renderer, draft, or save path for presentation convenience.

## Document actions and closing

Document actions stays in the workspace with the same document, draft, and history. Defaults, Undo, and Redo include hidden fields and do not change the file until Save.

Dirty Reload saved retains the draft for conflict review. Resolve draft edits the draft; saving remains separate. Returning restores the actual editor.

Review and operation results stay in the settings window. Navigation history restores a previous view; a task return names its parent, such as Back to settings. Neither should silently repeat an operation.

Closing with unsaved changes keeps the decision in the workspace. Review changes opens the guarded review chooser on the same draft; canceling returns to the original view.

Keep editing retains the draft, while Discard draft ends the session and preserves saved settings.

A retired graphic cannot draw again. Re-entry must obtain a fresh admitted preparation from current inputs.

## Outcomes, failures, and Details

Lead with the outcome and affected target. “Settings saved; resource reload failed” preserves a confirmed save and a separate failed application. State the useful cause and an available recovery action.

Saved, requested reload, applied resources, and verified result are different facts. Cancellation is not rollback or proof of completed shutdown.

If a write is uncertain, guide inspection before retrying.

Routine success can be brief: Saved or Reloaded. Keep actionable errors beside their controls and available after notifications disappear. Preserve the draft, invalid raw text, selected profile, caret, and focus.

Missing, invalid, unavailable, stale, unknown, and deliberately disabled inputs need distinct readings. Do not label an unobserved value as verified or replace unavailable input with an enabled default.

Field status distinguishes Unsaved changes from Saved; reload needed. The latter requires a captured valid saved revision that differs from the applied resource revision. A newly observed saved source that differs from the editor invalidates its quiet success; missing or invalid observations remain unconfirmed. These labels use cached owner observations, with no file reads during rendering.

Inspect result opens the existing result without repeating the operation.

Editing and review share field captions; raw IDs, revisions, backend status codes, and resource generations belong in Details unless needed to act. “No effective value was reported for this capture” describes a missing observation more clearly than “No qualified value details.” Expanding a disclosure changes presentation, not domain values or operation state.

Use the same typed facts for controls, Details, commands, and logs. Keep diagnostic codes stable as human wording changes. Reports retain expected/observed state, cause, confirmed effects, and safe recovery where known. Keep final results independently of progress or an open view; a late result cannot replace newer edits.

While reload is pending, Reload resources, Retry reload, and Save and reload resources use the same application state for admission. Do not show an earlier success as the pending request's current outcome.

Routine reload traces stay under technical details; an explicit Inspect resources request presents that trace directly. Export destinations and editing instructions remain ordinary details. Declare their roles where the result is created, without classifying strings by wording.

## Writing references

These rules adapt the [inherent.design prose reference](https://github.com/inherent-design/inherent.design/blob/main/packages/docs/knowledge/process-notes/prose-and-communication-reference.md), [Empack outcomes](https://github.com/inherent-design/empack/blob/main/docs/design/api.md#outcomes-and-diagnostics), [inspection](https://github.com/inherent-design/empack/blob/main/docs/design/status.md), and [retained results](https://github.com/inherent-design/empack/blob/main/docs/design/runtime.md#status-is-not-a-queue-of-indispensable-events). [Compat's configuration contract](https://github.com/inherent-design/skyweave-compat/blob/main/docs/developers/configuration.md) informs ownership and application timing; its server/terrain policies do not apply to this client addon.

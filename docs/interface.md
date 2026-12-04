# Interface writing

Write for the person using the control. Use familiar words, sentence case, complete sentences, and consistent captions. Say each fact once and keep technical detail available without making it the ordinary path. Avoid marketing, dramatic fragments, repeated caveats, and implementation-first labels.

## Actions and values

Name actions for their effects: Save settings, Reload resources, Open profiles folder, and Export artwork. Save alone must not imply application. Defaults loads declared appearance defaults; Revert restores the editor's observed starting values. Explain a less obvious effect in a tooltip.

Readable captions do not change data. Preserve `AUTO`, `ON`, and `OFF` in saved Fresh Objects values and use one caption declaration in editing and review. Invalid/unknown input stays visible and repairable. Request a shared presentation API rather than renaming enums, changing codecs, or reordering fields to obtain a label.

Selectors show a profile's optional `title`, falling back to its ID. Keep the exact ID in saved settings, tooltips, and Details. Built-in titles are Default and Vanilla (Inherited); custom profiles follow the same rule.

## Navigation and responsive layout

Use re:form's public layout declarations. Appearance groups Enabled/Fresh Objects under Styling and Models/Artwork under Profile selection. Shared rows stack in authored order when measured content does not fit; values and validation stay independent. Navigation follows that rendered order. re:form owns chooser structure, manual-ID containment, and action presentation; Styled supplies grouping, metadata, wording, and effects.

Keep field help to its purpose. Put source precedence, fallback rules, application detail, and adapter diagnostics in contextual information. Quiet setting facts and labeled alternatives describe the same observations; labels must not substitute for actual applicability, readiness, or running state.

When wording changes geometry, check affected wrapping, narrow windows, text scale, keyboard focus, and narration. Preserve translation keys and arguments where meaning is unchanged, including plurals, units, sentinels, and fallback meanings. Use text alongside color/icons. [Verification](verification.md#semantic-integration-checks) records what actually ran rather than promising all-language accessibility.

## Selection and previews

Appearance's inline lists edit one field in the original complete draft. Manual IDs and completion use that field's original input buffer. Collapsing the labeled ID group retains the draft and returns focus to the live disclosure. Search and keyboard focus do not stage a choice.

Profiles browses the same catalogue with an explicit Models/Artwork audition role. Inspection tries a read-only candidate; Use for Models and Use for Artwork are separate draft edits. Keep inspected, auditioned, draft, saved, and effective selections distinct. The preview names its basis as Current draft or Trying a profile for the selected role.

Give the catalogue one heading and one explanation of trying versus staging. Do not repeat it above every action. The shared browser places list and preview beside each other when they fit, otherwise stacking them while retaining query, inspected ID, caret, and focus.

Container, Looted, and Open are independent preview parameters. Accepted subject changes use the shared bounded automatic lane; camera gestures redraw without another scene preparation. Keep static-pose limits visible, including rigs without a movable lid. The viewport is keyboard reachable and has no separate Show preview action.

Hiding a view retires its graphic interest while retaining local subject/camera state. Returning alone does not prepare. Explicitly discarding the owner retires its task views; reopening binds a fresh owner. Keep the existing design system rather than adding another renderer, draft, or save path for presentation convenience.

## Document actions and closing

Document actions stays in the workspace with the same document, draft, and history. Defaults, Undo, and Redo include hidden fields and do not change the file until Save. Dirty Reload saved retains the draft for conflict review. Resolve draft edits the draft; saving remains separate. Returning restores the actual editor.

Review and operation results stay in the settings window. Navigation history restores a previous view; a task return names its parent, such as Back to settings. Neither should silently repeat an operation.

Closing with unsaved changes keeps the decision in the workspace. Review changes opens the guarded review chooser on the same draft; canceling returns to the original view. Keep editing retains the draft, while Discard draft ends the session and preserves saved settings. A retired graphic needs explicit preparation or another admitted preview gesture, not navigation alone.

## Outcomes, failures, and Details

Lead with the outcome and affected target. “Settings saved; resource reload failed” preserves a confirmed save and a separate failed application. State the useful cause and an available recovery action. Saved, requested reload, applied resources, and verified result are different facts. Cancellation is not rollback or proof of completed shutdown. If a write is uncertain, guide inspection before retrying.

Routine success can be brief: Saved or Reloaded. Keep actionable errors beside their controls and available after notifications disappear. Preserve the draft, invalid raw text, selected profile, caret, and focus. Missing, invalid, unavailable, stale, unknown, and deliberately disabled inputs need distinct readings. Do not label an unobserved value as verified or replace unavailable input with an enabled default.

Inspect result opens the retained result without repeating its effect. Editing and review share field captions; raw IDs, revisions, backend status codes, and resource generations belong in Details unless needed to act. “No effective value was reported for this capture” describes missing evidence more clearly than “No qualified value details.” Disclosure changes presentation, not domain values or operation state.

Use the same typed facts for controls, Details, commands, and logs. Keep diagnostic codes stable as human wording changes. Reports retain expected/observed state, cause, confirmed effects, and safe recovery where known. Keep final results independently of progress or an open view; a late result cannot replace newer edits.

While reload is pending, Reload resources, Retry reload, and Save and reload resources use the same application state for admission. Do not show an earlier success as the pending request's current outcome. Routine reload traces stay under technical details; an explicit Inspect resources request presents that trace directly. Export destinations and editing instructions remain ordinary details. Declare their roles where the result is created, without classifying strings by wording.

## Writing references

These rules adapt the [inherent.design prose reference](https://github.com/inherent-design/inherent.design/blob/main/packages/docs/knowledge/process-notes/prose-and-communication-reference.md), [Empack outcomes](https://github.com/inherent-design/empack/blob/main/docs/design/api.md#outcomes-and-diagnostics), [inspection](https://github.com/inherent-design/empack/blob/main/docs/design/status.md), and [retained results](https://github.com/inherent-design/empack/blob/main/docs/design/runtime.md#status-is-not-a-queue-of-indispensable-events). [Compat's configuration contract](https://github.com/mannie-exe/skyweave-compat/blob/main/docs/development/configuration.md) informs ownership and application timing; its server/terrain policies do not apply to this client addon.

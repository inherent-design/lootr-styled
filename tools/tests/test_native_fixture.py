"""Fixture preparation must not rewrite a running client's input files."""

import os
import copy
import contextlib
import io
import json
import hashlib
import math
import zipfile
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import native_probe


def document_result():
    keys = ('conflictSameOwnerRoot', 'comparedModelsAndArtwork', 'resolutionDoesNotSave',
            'importNoImplicitPreview', 'importValueFormatDistinctFromNativeFile',
            'staleImportTargetRefused', 'wholeDraftInvalidImportRetained',
            'undoRestoresCompleteDraft', 'originalSavedValuesRestored',
            'resourceGenerationUnchanged', 'closedCleanly', 'nativeChoiceUndoStepsPreserved')
    result = dict.fromkeys(keys, True)
    values = ('AUTO', 'OFF', 'AUTO', 'OFF', 'AUTO')
    events = ('before', 'first-choice', 'second-choice', 'first-undo', 'second-undo')
    result['nativeChoiceHistory'] = [
        dict(event=event, rawFreshObjects=value, sameEditor=True, savedBytesUnchanged=True,
             rootDraw=4*(i+1), revision=dict(document='lootr_styled:settings', context='context-a',
                 session='session-a', generation=0, version=i, sourceRevision='fixture-source'))
        for i, (event, value) in enumerate(zip(events, values))]
    result['choicePointerDispatches'] = [dict(event=event, x=10.0, y=10.0, root=1,
        rawBefore=value, downHandled=True, upHandled=True)
        for event, value in zip(('CHOICE_FIRST', 'CHOICE_SECOND'), values)]
    return result


class TextureCoverageTest(unittest.TestCase):
    def test_both_observations_and_all_changed_and_inherited_slots_are_required(self):
        rows=[dict(resource=f'lootr:textures/test{i}.png',
                   owner='lootr_styled/generated' if count else 'mod/lootr',
                   changedPixels=count) for i,count in enumerate([0,0,94,108,165,208,256,256])]
        data=dict(checkScope='texture-coverage', nativeSettingsUiExcluded=True, resourcePassesBeforeExplicit=1, resourcePassesAfterExplicit=2, snapshots=[dict(textureCoverage=copy.deepcopy(rows)),dict(textureCoverage=copy.deepcopy(rows))])
        native_probe.require_texture_coverage(data)
        for mutate in [lambda d:d.pop('checkScope'),
                       lambda d:d.update(resourcePassesBeforeExplicit=2),
                       lambda d:d.update(resourcePassesAfterExplicit=3),
                       lambda d:d.update(nativeSettingsUiExcluded=False),
                       lambda d:d['snapshots'].pop(),
                       lambda d:d['snapshots'][1]['textureCoverage'].pop(),
                       lambda d:d['snapshots'][0]['textureCoverage'][5].update(changedPixels=0),
                       lambda d:d['snapshots'][1]['textureCoverage'][6].update(owner='mod/lootr')]:
            broken=copy.deepcopy(data);mutate(broken)
            with self.assertRaises(RuntimeError): native_probe.require_texture_coverage(broken)


    def test_resource_only_case_refuses_ui_or_world_scope_before_input_work(self):
        with patch.object(native_probe, 'reform_dependency', side_effect=AssertionError('Input work began')):
            for options in (dict(mode='fresh'), dict(mode='native', scene=True),
                            dict(mode='native', saved_status=True),
                            dict(mode='native', semantic_profiles=True)):
                with self.assertRaises(ValueError):
                    native_probe.prepare('neoforge-1_21_1', texture_coverage=True, **options)


class NativeFixtureTest(unittest.TestCase):
    def test_new_comparison_and_motion_scopes_refuse_conflicting_fixtures_before_preparation(self):
        with patch.object(native_probe, 'reform_dependency', side_effect=AssertionError('Input work began before scope validation')):
            for options in (
                dict(mode='native', creator_barrel=True),
                dict(mode='fresh', saved_status=True),
                dict(mode='native', saved_status=True, creator_journey=True),
                dict(mode='native', saved_status=True, workflow_cleanup=True),
                dict(mode='fresh', creator_journey=True),
                dict(mode='native', creator_journey=True, workflow_cleanup=True),
                dict(mode='native', creator_journey=True, graphics_only=True),
                dict(mode='fresh', semantic_comparison=True),
                dict(mode='native', semantic_comparison=True, preview_host=True),
                dict(mode='native', semantic_comparison=True, workflow_cleanup=True),
                dict(mode='fresh', motion_geometry=True),
                dict(mode='native', graphics_only=True, motion_geometry=True, local_profile=Path('local')),
                dict(mode='native', state_grid=True),
                dict(mode='fresh', graphics_only=True, state_grid=True),
                dict(mode='native', graphics_only=True, state_grid=True, motion_geometry=True),
                dict(mode='native', graphics_only=True, state_grid=True, local_profile=Path('local')),
            ):
                with self.subTest(options=options), self.assertRaises(ValueError):
                    native_probe.prepare('neoforge-1_21_1', **options)
            with self.assertRaises(ValueError):
                native_probe.prepare('fabric-unknown', 'native', creator_journey=True)

    def test_state_grid_has_its_own_fixture_without_rewriting_the_existing_native_input(self):
        before = self.settings.read_bytes()
        fixture, _, command = native_probe.prepare(
            'neoforge-1_21_1', 'native', graphics_only=True, state_grid=True)
        self.assertEqual('native-state-grid', fixture.name)
        self.assertTrue((fixture / '.lootr-styled-state-grid').is_file())
        self.assertTrue((fixture / '.lootr-styled-graphic-probe').is_file())
        self.assertFalse((fixture / '.lootr-styled-motion-geometry').exists())
        self.assertIn('-PstateGrid=true', command)
        self.assertIn('-PpreparedFixture=native-state-grid', command)
        self.assertEqual(before, self.settings.read_bytes())

    def test_state_grid_checker_refuses_missing_conflated_unretired_and_unlabelled_subjects(self):
        subjects = []
        for container in ('chest', 'trapped_chest', 'barrel'):
            for looted in (False, True):
                for opened in (False, True):
                    label = {'chest': 'Chest', 'trapped_chest': 'Trapped chest', 'barrel': 'Barrel'}[container]
                    caption = f'{label} / {"Looted" if looted else "Unlooted"} appearance / {"Open" if opened else "Closed"}{" barrel" if container == "barrel" else " lid"}'
                    name = f'isolated-preview-{len(subjects)}.png'
                    (self.fixture / name).write_bytes(b'Checker fixture only, not a rendered image')
                    subjects.append(dict(container=container, looted=looted, requestedOpen=opened,
                        evaluatedMotion=False, nativeUseObserved=True, actualReleaseConfirmed=True,
                        triangles=12, textures=1, geometrySha256='a'*64, textureSha256='b'*64,
                        caption=caption, narration=caption, capture=name))
        data = dict(isolatedGraphic=dict(stateGrid=True, motionGeometry=False, settingsUnchanged=True,
                    remainingKnownNativeBytes=0, remainingNativeObjects=0, subjects=subjects))
        native_probe.require_state_grid(data, self.fixture)
        for key, value in (('looted', True), ('requestedOpen', 0), ('container', 'barrel'),
                           ('actualReleaseConfirmed', False), ('nativeUseObserved', False),
                           ('geometrySha256', 'unknown'), ('textureSha256', 'g'*64),
                           ('caption', 'Open'), ('narration', 'Another state'), ('capture', '../other.png')):
            bad = copy.deepcopy(data)
            bad['isolatedGraphic']['subjects'][0][key] = value
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_state_grid(bad, self.fixture)
        for key, value in (('settingsUnchanged', False), ('motionGeometry', True),
                           ('remainingNativeObjects', 1), ('stateGrid', False)):
            bad = copy.deepcopy(data)
            bad['isolatedGraphic'][key] = value
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_state_grid(bad, self.fixture)
        bad = copy.deepcopy(data)
        bad['isolatedGraphic']['subjects'].pop()
        with self.assertRaises(RuntimeError):
            native_probe.require_state_grid(bad, self.fixture)
        (self.fixture / 'isolated-preview-11.png').unlink()
        with self.assertRaises(RuntimeError):
            native_probe.require_state_grid(data, self.fixture)

    def test_parent_reflow_requires_explicit_geometry_and_same_capture_continuation(self):
        camera = dict(yaw=120, pitch=30, zoom=0.8, panX=0, panY=0)
        geometry = dict(x=242, y=293, width=570, height=96, rasterWidth=570, rasterHeight=96,
                        renderSequence=5)
        reflow = dict.fromkeys(('complete', 'downHandled', 'parentWheelHandled', 'firstDragHandled',
            'continuationDragHandled', 'sameCaptureNoReleaseOrRepress', 'escapeHandled', 'cancelRestored'), True)
        reflow.update(before=camera, after=camera, ignoredFirstDeltaCamera=camera,
            pressGeometry=geometry, dragGeometry={**geometry, 'y': 310, 'renderSequence': 6},
            postGeometry={**geometry, 'y': 310, 'renderSequence': 7},
            settledGeometry={**geometry, 'y': 310, 'renderSequence': 8},
            continuationDx=12, continuationDy=6, gestureCamera={**camera, 'yaw': 165, 'pitch': 52.5})
        data = dict(semanticProfiles=dict(viewportNavigation=[dict(location=location,
                    originalCamera=camera, reflowCapture=copy.deepcopy(reflow)) for location in ('appearance', 'profiles')]))
        native_probe.require_captured_parent_reflow(data)
        for key, value in (('complete', False), ('parentWheelHandled', False),
                           ('sameCaptureNoReleaseOrRepress', False), ('continuationDx', 0),
                           ('gestureCamera', camera), ('after', {**camera, 'panX': 1})):
            bad = copy.deepcopy(data)
            bad['semanticProfiles']['viewportNavigation'][0]['reflowCapture'][key] = value
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_captured_parent_reflow(bad)

    def test_capture_rebase_requires_same_capture_and_fresh_settled_geometry(self):
        camera = dict(yaw=120, pitch=30, zoom=0.8, panX=0, panY=0)
        before = dict(x=242, y=293, width=570, height=96, rasterWidth=570, rasterHeight=96,
                      renderSequence=5)
        step = dict(before=camera, pressGeometry=before,
                    dragGeometry={**before, 'y': 310, 'renderSequence': 6},
                    firstPostDispatchGeometry={**before, 'y': 310, 'renderSequence': 7},
                    captureRebaseContinuation=dict(sameCaptureNoReleaseOrRepress=True,
                        dragHandled=True, dx=12, dy=6, ignoredFirstDeltaCamera=camera,
                        settledGeometry={**before, 'y': 310, 'renderSequence': 8}))
        native_probe.require_capture_rebase(step)
        for mutate in (
            lambda v: v['captureRebaseContinuation'].update(sameCaptureNoReleaseOrRepress=False),
            lambda v: v['captureRebaseContinuation'].update(dragHandled=False),
            lambda v: v['captureRebaseContinuation'].update(dx=24),
            lambda v: v['captureRebaseContinuation']['settledGeometry'].update(renderSequence=7),
            lambda v: v['captureRebaseContinuation']['settledGeometry'].update(y=311),
            lambda v: v['captureRebaseContinuation'].update(ignoredFirstDeltaCamera={**camera, 'yaw': 130}),
            lambda v: v['pressGeometry'].update(y=310),
        ):
            bad = copy.deepcopy(step)
            mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_capture_rebase(bad)

    def test_persistent_home_requires_sidebar_history_and_retired_owner_checks(self):
        header = dict(complete=True, homeEvents=[
            dict(event='sidebar-home-press', handled=True, x=12, y=80, width=100,
                 height=20, headerX=140, headerBottom=48),
            dict(event='retired-home-refused', sameEditor=True, preparations=0)],
            observations=[dict(location='home-after-sidebar'), dict(location='appearance-after-home-back')],
            retiredCallbacks=[dict(label='Home', attached=False)])
        data = dict(semanticProfiles=dict(header=header))
        self.assertEqual('SIDEBAR_HOME_BACK_AND_RETIRED_CALLBACK',
                         native_probe.require_persistent_home(data)['coverage'])
        for path, value in ((('homeEvents', 0, 'x'), 150),
                            (('homeEvents', 0, 'y'), 20),
                            (('homeEvents', 0, 'handled'), False),
                            (('homeEvents', 0, 'width'), float('nan')),
                            (('homeEvents', 1, 'sameEditor'), False),
                            (('homeEvents', 1, 'preparations'), 1),
                            (('retiredCallbacks', 0, 'attached'), True),
                            (('observations', 1, 'location'), 'unrelated')):
            changed = copy.deepcopy(data)
            selected = changed['semanticProfiles']['header']
            for key in path[:-1]:
                selected = selected[key]
            selected[path[-1]] = value
            with self.subTest(path=path), self.assertRaises(RuntimeError):
                native_probe.require_persistent_home(changed)

    def test_viewport_modifier_isolated_and_preserves_existing_native_fixture(self):
        for options in ({}, {'semantic_profiles': True, 'mode': 'off'},
                        {'semantic_profiles': True, 'semantic_journey': True},
                        {'semantic_profiles': True, 'semantic_layout': True},
                        {'semantic_profiles': True, 'semantic_keyboard': True},
                        {'semantic_profiles': True, 'semantic_cancellation': True},
                        {'semantic_profiles': True, 'local_profile': Path('foreign')}):
            selected = {'mode': 'native', **options}
            with self.subTest(options=options), self.assertRaisesRegex(ValueError, 'semantic-viewport'):
                native_probe.prepare('neoforge-1_21_1', semantic_viewport=True, **selected)
        fixture, _, command = native_probe.prepare(
            'neoforge-1_21_1', 'native', semantic_profiles=True, semantic_viewport=True)
        self.assertEqual(fixture.name, 'native-viewport')
        self.assertIn('-PviewportProbe=true', command)
        self.assertIn('-PpreparedFixture=' + fixture.name, command)
        self.assertTrue((fixture / '.lootr-styled-semantic-viewport').is_file())
        self.assertEqual(self.settings.read_text(), 'Preserve running client input')

    def test_viewport_receipts_reject_incoherent_native_and_camera_results(self):
        value = dict(complete=True, capturedInputs=[{} for _ in range(4)],
                     retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0, viewportNavigation=[])
        mouse = dict(downHandled=True, upHandled=False, attachedBefore=True, x=120, y=200)
        value['rootMouseActions'] = [dict(mouse, label='Try for Artwork')]
        for location, preparations, yaw in (('appearance', 2, 120), ('profiles', 4, 150)):
            original = dict(yaw=yaw, pitch=30, zoom=0.8, panX=0, panY=0)
            previous = original
            steps = []
            for index, action in enumerate(('orbit', 'pan', 'dolly', 'wheel', 'cancel', 'frame', 'reset', 'restore')):
                after = dict(previous)
                step = dict(action=action, before=dict(previous), width=240, height=120,
                            preparations=preparations, sameGraphic=True,
                            navigationHelpObserved=True,
                            nativeAdmission=dict.fromkeys(('windowActive', 'rootRetained', 'widgetPresent',
                                'widgetActive', 'widgetVisible', 'focusedPath', 'pointerInsideViewport'), True),
                            narration='Left-drag orbits; wheel zooms; Escape cancels a drag.',
                            drawBefore=index*10+1, drawAfter=index*10+5)
                if action in ('orbit', 'pan', 'dolly', 'cancel'):
                    step.update(downHandled=True, dragHandled=True, focusedPath=True)
                    if action == 'cancel':
                        step.update(escapeHandled=True, cancelRestored=True, rootRetained=True,
                                    gestureCamera={**previous, 'yaw': previous['yaw']+36})
                    else:
                        step['upHandled'] = True
                else:
                    step['wheelHandled' if action == 'wheel' else 'buttonHandled' if action == 'restore' else 'keyHandled'] = True
                if action == 'orbit':
                    after.update(yaw=previous['yaw']+36, pitch=previous['pitch']+18)
                elif action == 'pan':
                    after.update(panX=previous['panX']+0.1, panY=previous['panY']-0.1)
                    step['capture'] = dict(name=f'semantic-viewport-{location}',
                        expectedRootDrawn=True,
                        expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                        baselineRootDraw=1, requestedRootDraw=5, requestedLoop=6, completedLoop=7)
                elif action in ('dolly', 'wheel'):
                    x, y, factor = (0.1, -0.1, 1.2**-0.3) if action == 'dolly' else (1/6, 0, math.sqrt(1.2))
                    after.update(zoom=previous['zoom']*factor,
                                 panX=x-(x-previous['panX'])*factor,
                                 panY=y-(y-previous['panY'])*factor)
                    if action == 'wheel':
                        step.update(anchorX=x, anchorY=y, wheelDelta=0.5, wheelViewportPositionRetained=True)
                elif action == 'frame':
                    after.update(zoom=0.8, panX=0, panY=0)
                elif action == 'reset':
                    after = dict(yaw=135, pitch=30, zoom=0.8, panX=0, panY=0)
                elif action == 'restore':
                    after = dict(original)
                    step['rootMouseAction'] = dict(mouse, label='Rotate left' if location == 'appearance' else 'Rotate right')
                step['after'] = after
                steps.append(step)
                previous = after
            value['viewportNavigation'].append(dict(
                location=location, preparations=preparations, complete=True,
                sameEditor=True, draftUnchanged=True, preparationsUnchanged=True,
                restoredOriginal=True, revisionUnchanged=True,
                originalRevision=dict(document='lootr_styled:settings', context='context', session='owner', generation=0, version=3, sourceRevision='file1'),
                observedRevision=dict(document='lootr_styled:settings', context='context', session='owner', generation=0, version=3, sourceRevision='file1'),
                originalCamera=original, steps=steps,
                captureBoundary=dict(complete=True, insideAtPress=True, outsideAtDrag=True,
                    downHandled=True, focusedPath=True, dragHandled=True, escapeHandled=True,
                    cancelRestored=True, rootRetained=True, sameGraphic=True,
                    preparations=preparations, viewportX=100, viewportY=100,
                    viewportWidth=240, viewportHeight=120, pressX=220, pressY=160,
                    dragX=364, dragY=166, before=dict(original), after=dict(original),
                    gestureCamera={**original, 'yaw': original['yaw']+36})))
        native_probe.require_semantic_viewport(dict(semanticProfiles=value))
        for mutate in (
            lambda v: v.pop('rootMouseActions'),
            lambda v: v['rootMouseActions'][0].update(downHandled=False),
            lambda v: v['rootMouseActions'][0].update(attachedBefore=False),
            lambda v: v['viewportNavigation'][0]['steps'][-1].pop('rootMouseAction'),
            lambda v: v['viewportNavigation'][0]['steps'][-1]['rootMouseAction'].update(x=float('nan')),
            lambda v: v['capturedInputs'].append({}),
            lambda v: v.update(nativeBytes=1),
            lambda v: v['viewportNavigation'][0].update(draftUnchanged=False),
            lambda v: v['viewportNavigation'][0].pop('captureBoundary'),
            lambda v: v['viewportNavigation'][0]['captureBoundary'].update(outsideAtDrag=False),
            lambda v: v['viewportNavigation'][0]['captureBoundary'].update(dragX=200),
            lambda v: v['viewportNavigation'][0]['captureBoundary'].update(dragHandled=False),
            lambda v: v['viewportNavigation'][0]['captureBoundary']['after'].update(yaw=99),
            lambda v: v['viewportNavigation'][0]['observedRevision'].update(version=4),
            lambda v: v['viewportNavigation'][0].update(revisionUnchanged=False),
            lambda v: v['viewportNavigation'][0]['steps'][0].update(narration='Read-only preview'),
            lambda v: v['viewportNavigation'][0]['steps'][0]['nativeAdmission'].update(windowActive=False),
            lambda v: v['viewportNavigation'][0]['steps'][0]['nativeAdmission'].update(widgetActive=False),
            lambda v: v['viewportNavigation'][0]['steps'][1].update(upHandled=False),
            lambda v: v['viewportNavigation'][0]['steps'][2]['after'].update(panX=1),
            lambda v: v['viewportNavigation'][0]['steps'][3].update(wheelDelta=1),
            lambda v: v['viewportNavigation'][0]['steps'][3].update(wheelViewportPositionRetained=False),
            lambda v: v['viewportNavigation'][0]['steps'][4].update(rootRetained=False),
            lambda v: v['viewportNavigation'][0]['steps'][5]['after'].update(yaw=99),
            lambda v: v['viewportNavigation'][0]['steps'][6]['after'].update(zoom=float('nan')),
            lambda v: v['viewportNavigation'][1]['steps'][-1]['after'].update(yaw=135),
            lambda v: v['viewportNavigation'][0]['steps'][1]['capture'].update(expectedRootDrawn=False),
        ):
            bad = copy.deepcopy(value)
            mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_viewport(dict(semanticProfiles=bad))

    def test_workflow_cleanup_rejects_other_scopes_before_preparation(self):
        for options in ({'mode': 'off'}, {'mode': 'native', 'semantic_profiles': True},
                        {'mode': 'native', 'local_profile': Path('foreign')}):
            with self.subTest(options=options), self.assertRaisesRegex(ValueError, 'independent native'):
                native_probe.prepare('fabric-26_3', workflow_cleanup=True, **options)

    def test_search_fixture_preserves_changed_catalogue_before_clearing_evidence(self):
        for options in ({'mode': 'fresh'}, {'mode': 'native', 'local_profile': Path('foreign')},
                        {'mode': 'native', 'semantic_completion': True}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', semantic_search=True, **options)
        fixture, _, command = native_probe.prepare('neoforge-1_21_1', 'native', semantic_search=True)
        self.assertEqual(self.fixture.with_name('native-search2'), fixture)
        self.assertIn('-PsearchProbe=true', command)
        sources = list((fixture / 'config/lootr_styled').glob('search_fixture_*/profile.json'))
        self.assertEqual(63, len(sources))
        report = fixture / 'lootr-styled-probe-report.json'
        report.write_bytes(b'Keep causal evidence')
        source = sources[0]
        original = source.read_bytes()
        source.write_bytes(b'User-modified owned fixture')
        with self.assertRaisesRegex(ValueError, 'Preserve unexpected search source'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_search=True)
        self.assertEqual(b'Keep causal evidence', report.read_bytes())
        self.assertEqual(b'User-modified owned fixture', source.read_bytes())
        source.write_bytes(original)
        source.unlink()
        source.symlink_to(sources[1])
        with self.assertRaisesRegex(ValueError, 'Preserve unexpected search source'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_search=True)
        self.assertEqual(b'Keep causal evidence', report.read_bytes())

    def test_search_evidence_refuses_early_debounce_unpaged_and_stale_results(self):
        kinds = ('debounced-latest', 'paged-final', 'enter-flush', 'latest-explicit', 'resolved-empty', 'reset')
        titles = ('', 'Search fixture 062', 'Inherit resource packs', 'Available profiles. Default', 'No choices in this window', '')
        rows = [dict(kind=k, elapsedNanos=250_000_000 if i == 0 else 10_000_000,
                     sameEditor=True, providerCount=0, listNarration=title)
                for i, (k, title) in enumerate(zip(kinds, titles))]
        def event(kind, text, **kw):
            return dict(kind=kind, filter=text, match='TEXT', nanos=1, **kw)
        keys = ['lootr_styled:default', 'lootr_styled:vanilla', 'lootr_styled_local:default'] + [f'lootr_styled_local:search_fixture_{i:03d}' for i in range(63)]
        pages = [event('backendReturn', '', offset=offset, next=offset == 0,
                       exhausted=offset != 0, snapshot='actual', availability='READY',
                       choices=[dict(key=key) for key in keys[offset:offset+64]])
                 for offset in (0, 64)]
        for page in pages:
            page['nanos'] = page['offset'] + 2
        events = pages + [event('submit', 'Search fixture 0')] + [event('submit', text) for text in ('Vanilla', 'Search fixture 06', 'Default', 'zzzz_no_profile')]
        events.append(event('backendReturn', 'zzzz_no_profile', choices=[], next=False, exhausted=True, availability='READY'))
        edits = [dict(text=text, beforeNanos=100, afterNanos=200, focused=True, caret=len(text), highlighted='')
                 for text in ('Search', 'Search fixture', 'Search fixture 0', '', 'Vanilla', 'Search fixture 06', 'Default', 'zzzz_no_profile', '')]
        for e in events:
            if e['kind'] == 'submit':
                e['nanos'] = 250_000_100 if e['filter'] == 'Search fixture 0' else 10_000_100
        frames = [dict(name=name, expectedRootDrawn=True,
                       expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                       baselineRootDraw=1, requestedRootDraw=5, requestedLoop=6, completedLoop=7)
                  for name in native_probe.SEARCH_CAPTURES]
        value = dict(complete=True, catalogueProfiles=66, generatedProfiles=63, debounceNanos=200_000_000, identityChecks=10,
                     providerCount=0, retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0,
                     observations=rows, events=events, captures=frames, edits=edits, pagingStartNanos=1, pagingEndNanos=100,
                     navigation=[dict(key=key, active=True, visible=True, actualFocusLeaf=True, handled=True)
                                 for key in ('key.keyboard.home', 'key.keyboard.end')])
        native_probe.require_semantic_search(dict(semanticSearch=value))
        for mutate in (lambda v: v['observations'][0].update(elapsedNanos=1),
                       lambda v: v['observations'][2].update(elapsedNanos=200_000_000),
                       lambda v: v['observations'][3].update(listNarration='Available profiles. Old result'),
                       lambda v: v['events'][1].update(offset=0),
                       lambda v: v['events'][1]['choices'].pop(),
                       lambda v: v['events'].append(event('submit', 'Search')),
                       lambda v: v.update(providerCount=1),
                       lambda v: v['navigation'][0].update(active=False),
                       lambda v: v['navigation'][0].update(actualFocusLeaf=False)):
            bad = copy.deepcopy(value)
            mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_search(dict(semanticSearch=bad))

    def test_pointer_list_has_own_fixture_and_excludes_search_scope(self):
        for options in ({'mode': 'fresh'}, {'mode': 'native', 'semantic_search': True}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', semantic_list=True, **options)
        fixture, _, command = native_probe.prepare('neoforge-1_21_1', 'native', semantic_list=True)
        self.assertEqual(self.fixture.with_name('native-search2-list'), fixture)
        self.assertIn('-PsearchProbe=true', command)
        self.assertIn('-PlistProbe=true', command)
        self.assertTrue((fixture / '.lootr-styled-semantic-list').is_file())
        self.assertFalse((fixture / '.lootr-styled-semantic-search').exists())
        self.assertEqual(63, len(list((fixture / 'config/lootr_styled').glob('search_fixture_*/profile.json'))))

    def test_pointer_cli_prepares_the_selected_scope(self):
        import contextlib
        import io
        output = io.StringIO()
        with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--semantic-list']), contextlib.redirect_stdout(output):
            native_probe.main()
        value = json.loads(output.getvalue())
        self.assertEqual('native-search2-list', Path(value['prepared']).name)
        fixture = self.root / value['prepared']
        self.assertTrue((fixture / '.lootr-styled-semantic-list').is_file())
        self.assertFalse((fixture / '.lootr-styled-semantic-search').exists())

    def test_pointer_list_refuses_stale_rows_wrong_routes_and_duplicate_search(self):
        texts = [
            ['Default', 'Inherit resource packs', 'Local inherited profile', 'Search fixture 000'],
            ['Inherit resource packs', 'Local inherited profile', 'Search fixture 000', 'Search fixture 001'],
            [f'Search fixture {i:03d}' for i in range(59, 63)],
            ['Default', 'Inherit resource packs', 'Local inherited profile', 'Search fixture 000'],
        ]
        samples = [dict(name=name, sequence=i+1, x=10, y=10, width=100, height=80,
                        sameList=True, sameQuery=True, sameEditor=True,
                        rows=[dict(text=text, x=15, y=15+20*j) for j, text in enumerate(t)])
                   for i, (name, t) in enumerate(zip(('first','wheel','bar','restored'), texts))]
        gestures = [dict(name=name, handled=True, active=True, visible=True, focusedPath=True)
                    for name in ('wheel','thumb-down','thumb-drag','thumb-up','home')]
        pages = [dict(kind='backendReturn', filter='', availability='READY', offset=offset,
                      choices=[{}]*count, next=offset==0) for offset,count in ((0,64),(64,2))]
        frames = [dict(name=name, expectedRootDrawn=True,
                       expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                       baselineRootDraw=1, requestedRootDraw=5, requestedLoop=6, completedLoop=7)
                  for name in native_probe.LIST_CAPTURES]
        value = dict(complete=True, identityChecks=10, providerCount=0, retainedInputBytes=0,
                     retainedOutputBytes=0, nativeBytes=0, samples=samples, gestures=gestures,
                     searchEvents=pages, captures=frames)
        native_probe.require_semantic_list(dict(semanticList=value))
        for mutate in (lambda v: v['samples'][1].update(sequence=1),
                       lambda v: v['samples'][1]['rows'][0].update(text='Default'),
                       lambda v: v['samples'][2].update(sameList=False),
                       lambda v: v['samples'][1].update(y=11),
                       lambda v: v['gestures'][1].update(focusedPath=False),
                       lambda v: v['gestures'][2].update(handled=False),
                       lambda v: v['searchEvents'].append(dict(v['searchEvents'][0]))):
            bad=copy.deepcopy(value);mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_list(dict(semanticList=bad))

    def test_layout_modifier_requires_isolated_native_semantic_scope(self):
        for options in ({}, {'semantic_profiles': True, 'semantic_subjects': True},
                        {'semantic_profiles': True, 'local_profile': Path('foreign')}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', 'native', semantic_layout=True, **options)
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True, semantic_layout=True)
        marker = self.fixture / '.lootr-styled-semantic-layout'
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True)
        self.assertFalse(marker.exists())

    def test_keyboard_modifier_requires_isolated_native_semantic_scope(self):
        for options in ({}, {'semantic_profiles': True, 'semantic_subjects': True},
                        {'semantic_profiles': True, 'semantic_layout': True},
                        {'semantic_profiles': True, 'local_profile': Path('foreign')}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', 'native', semantic_keyboard=True, **options)
        fixture, _, command = native_probe.prepare(
            'neoforge-1_21_1', 'native', semantic_profiles=True, semantic_keyboard=True)
        self.assertEqual(fixture.name, 'native-keyboard')
        self.assertTrue((fixture / '.lootr-styled-semantic-keyboard').is_file())
        self.assertIn('-PkeyboardProbe=true', command)

    def test_keyboard_receipt_rejects_false_traversal_and_reveal(self):
        value = dict(complete=True, retainedInputBytes=0, retainedOutputBytes=0,
                     nativeBytes=0, keyboard=[])
        for location, count in (('appearance', 2), ('profiles', 4)):
            value['keyboard'].append(dict(
                location=location, complete=True, visits=2, leftViewport=True, preparations=count,
                narration=('Appearance preview' if location == 'appearance' else 'Profile preview') + '. Ready. Read-only preview.',
                visibleCorners=[True] * 4,
                keys=[dict(focusChanged=True, viewport=v) for v in (True, False, True)],
                capture=dict(name=f'semantic-keyboard-{location}',
                             expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                             expectedRootDrawn=True, baselineRootDraw=1, requestedRootDraw=5,
                             requestedLoop=5, completedLoop=5)))
        native_probe.require_semantic_keyboard(dict(semanticProfiles=value))
        for mutate in (lambda v: v['keyboard'].pop(),
                       lambda v: v['keyboard'][0].update(leftViewport=False),
                       lambda v: v['keyboard'][0]['keys'][0].update(focusChanged=False),
                       lambda v: v['keyboard'][0].update(visibleCorners=[True, True, True, False]),
                       lambda v: v['keyboard'][1].update(preparations=5),
                       lambda v: v['keyboard'][0].update(narration='Appearance preview'),
                       lambda v: v.update(nativeBytes=1)):
            bad = copy.deepcopy(value)
            mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_keyboard(dict(semanticProfiles=bad))

    def test_cancellation_modifier_requires_isolated_semantic_native_scope(self):
        for options in ({}, {'semantic_profiles': True, 'semantic_subjects': True},
                        {'semantic_profiles': True, 'semantic_layout': True},
                        {'semantic_profiles': True, 'semantic_keyboard': True}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', 'native', semantic_cancellation=True, **options)
        fixture, _, command = native_probe.prepare(
            'neoforge-1_21_1', 'native', semantic_profiles=True, semantic_cancellation=True)
        self.assertEqual(fixture.name, 'native-cancellation')
        self.assertTrue((fixture / '.lootr-styled-semantic-cancellation').is_file())
        self.assertIn('-PcancellationProbe=true', command)

    def test_connected_journey_is_explicit_and_isolated(self):
        for options in ({}, {'semantic_profiles': True, 'semantic_cancellation': True},
                        {'semantic_profiles': True, 'local_profile': Path('foreign')}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', 'native', semantic_journey=True, **options)
        fixture, _, command = native_probe.prepare(
            'neoforge-1_21_1', 'native', semantic_profiles=True, semantic_journey=True)
        self.assertEqual(fixture.name, 'native-keyboard-journey')
        for name in ('journey', 'layout', 'keyboard', 'subjects'):
            self.assertTrue((fixture / f'.lootr-styled-semantic-{name}').is_file())
        self.assertIn('-PjourneyProbe=true', command)
        self.assertIn('-PkeyboardProbe=true', command)

    def test_cancellation_rejects_false_completion_premature_refund_and_missing_basis(self):
        value = dict(complete=True, retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0,
                     capturedInputs=[{} for _ in range(13)],
                     entryAvailability=[dict(location='appearance', cancelDisabled=True, providerEntries=0),
                                        dict(location='profiles', cancelDisabled=True, providerEntries=2)],
                     cancellation=dict(complete=True, sameEditor=True, cases=[]))
        for index, basis in enumerate(('AUDITION', 'DRAFT')):
            row = dict(basis=basis, pendingFeedback=True, pendingNoEntry=True, queuedBeforeCancel=True,
                       queuedNoEntry=True, queuedDrainZero=True, firstRecoveryDrawn=True,
                       enteredCancellationRequested=True, enteredDrainZero=True, finalRecoveryDrawn=True,
                       readyCancelDisabled=True, cancelledFeedbackBeforeRecovery=True, queuedOutcome='CANCELLED', enteredOutcome='CANCELLED',
                       pendingQuietMillis=270, oldInputChargedUntilDrain=600,
                       enteredInputChargedUntilDrain=600, workerThread='domain worker')
            for phase in ('queued', 'entered'):
                row[phase + 'Capture'] = dict(name=f'semantic-cancel-{index}-{phase}',
                    expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                    expectedRootDrawn=True, baselineRootDraw=1, requestedRootDraw=5,
                    requestedLoop=5, completedLoop=5)
            value['cancellation']['cases'].append(row)
        native_probe.require_semantic_cancellation(dict(semanticProfiles=value))
        mutations = (lambda v: v['cancellation']['cases'].pop(),
                     lambda v: v['cancellation']['cases'][0].update(queuedOutcome='STALE'),
                     lambda v: v['cancellation']['cases'][1].update(enteredInputChargedUntilDrain=0),
                     lambda v: v['cancellation']['cases'][1].update(readyCancelDisabled=False),
                     lambda v: v['cancellation']['cases'][0].update(pendingQuietMillis=100),
                     lambda v: v['cancellation']['cases'][0].update(queuedNoEntry=False),
                     lambda v: v.update(nativeBytes=12))
        for mutate in mutations:
            bad = copy.deepcopy(value); mutate(bad)
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_cancellation(dict(semanticProfiles=bad))

    def test_action_help_requires_one_cause_and_all_action_names(self):
        labels = ['Rotate left', 'Rotate right', 'Zoom in', 'Zoom out', 'Frame subject', 'Reset view']
        purposes = ['Frame subject: Center and fit the subject, keeping the current viewing angle.',
                    'Reset view: Restore the camera supplied with this preview.']
        summary = '\n'.join([', '.join(labels) + ': Prepare a preview first.', *purposes])
        value = dict(groups=[dict(text=summary)],
                     entries=[dict(location=location,
                                   group=dict(location=location, text=summary), controls=[
                         dict(label=label, active=False, narration=label) for label in labels])
                         for location in ('appearance', 'profiles')])
        result = native_probe.require_semantic_action_help(dict(semanticProfiles=dict(actionHelp=value)))
        self.assertEqual(2, result['unpreparedLocations'])
        self.assertEqual(purposes, result['purposeLines'])
        self.assertEqual('mounted-text-and-control-flags-not-pixels', result['scope'])
        for text in ('Rotate left: Prepare a preview first.',
                     ', '.join(label for label in labels if label != 'Frame subject') + ': Prepare a preview first.',
                     ', '.join(labels) + ': Prepare a preview first.',
                     summary.replace(purposes[0], ''),
                     summary.replace(purposes[1], ''),
                     '\n'.join([', '.join(labels) + ': Prepare a preview first.', *reversed(purposes)]),
                     summary + '\nPrepare a preview first.'):
            bad = copy.deepcopy(value)
            bad['groups'][0]['text'] = text
            with self.subTest(text=text), self.assertRaisesRegex(RuntimeError, 'shared cause'):
                native_probe.require_semantic_action_help(dict(semanticProfiles=dict(actionHelp=bad)))
        bad = copy.deepcopy(value)
        bad['entries'][1]['controls'].pop(4)
        with self.assertRaisesRegex(RuntimeError, 'availability'):
            native_probe.require_semantic_action_help(dict(semanticProfiles=dict(actionHelp=bad)))
        bad = copy.deepcopy(value)
        bad['entries'][1]['controls'][0]['active'] = True
        with self.assertRaisesRegex(RuntimeError, 'availability'):
            native_probe.require_semantic_action_help(dict(semanticProfiles=dict(actionHelp=bad)))

    def test_action_help_refuses_absent_or_unbounded_observations(self):
        for value in (None, [], {}, dict(groups=[]), dict(groups=[dict(text='x' * 4097)]),
                      dict(groups=[dict(text='x')] * 33), dict(groups=[None])):
            with self.subTest(value=str(value)[:80]), self.assertRaises(RuntimeError):
                native_probe.require_semantic_action_help(dict(semanticProfiles=dict(actionHelp=value)))

    def test_pending_inspection_reading_distinguishes_waiting_from_refusal(self):
        row = dict(phase='audition-models', stage=12,
                   reading='Inspection\nInspecting this choice…\nProfile preview\nWaiting for profile inspection…',
                   controls=[dict(label='Prepare preview', active=False)])
        result = native_probe.require_semantic_inspection_feedback(
            dict(semanticProfiles=dict(publicStates=[row])))
        self.assertEqual(dict(pendingObservations=1, prepareActiveObservations=0,
                              coverage='OBSERVED'), result)
        for text in ('Profile audition unavailable', 'Preview preparation refused.',
                     'Inspect a resolved profile before preparing it.', 'prepare it again'):
            bad = dict(row, reading=row['reading'] + '\n' + text)
            with self.subTest(text=text), self.assertRaisesRegex(RuntimeError, 'contradictory'):
                native_probe.require_semantic_inspection_feedback(
                    dict(semanticProfiles=dict(publicStates=[bad])))

    def test_pending_inspection_reading_does_not_invent_coverage_or_admission(self):
        for rows in ([], [dict(phase='audition-models', stage=12,
                              reading='Preview preparation refused.\nReference unavailable.')]):
            result = native_probe.require_semantic_inspection_feedback(
                dict(semanticProfiles=dict(publicStates=rows)))
            self.assertEqual('NOT_OBSERVED', result['coverage'])
        row = dict(phase='audition-models', stage=12,
                   reading='Inspection\nInspecting this choice…\nWaiting for profile inspection…',
                   controls=[dict(label='Prepare preview', active=True)])
        result = native_probe.require_semantic_inspection_feedback(
            dict(semanticProfiles=dict(publicStates=[row])))
        self.assertEqual(1, result['prepareActiveObservations'])

    def test_pending_inspection_reading_refuses_malformed_observations(self):
        for rows in (None, [{}], [dict(reading='x' * 16385)], [dict(reading='')] * 33,
                     [dict(phase='audition-models', stage=12,
                           reading='Inspecting this choice…', controls=None)]):
            with self.subTest(rows=str(rows)[:80]), self.assertRaises(RuntimeError):
                native_probe.require_semantic_inspection_feedback(
                    dict(semanticProfiles=dict(publicStates=rows)))

    def test_layout_receipt_refuses_missing_reflow_and_false_retention(self):
        value = dict(complete=True, capturedInputs=[{}] * 4, retainedInputBytes=0,
                     retainedOutputBytes=0, nativeBytes=0, layouts=[])
        for location, count in (('appearance', 2), ('profiles', 4)):
            rows = []
            for index, name in enumerate(('wide', 'short', 'height-return', 'narrow', 'width-return', 'original')):
                rows.append(dict(name=name, preparations=count, focused=True, sameControls=True,
                                 sameGraphic=True, caret=2, highlighted='De', camera='edited',
                                 viewportFocused=True, viewportFullyVisible=True,
                                 previewDrawBaseline=8, previewDrawSequence=10,
                                 adjacent=index not in (1, 3), viewport=dict(height=220),
                                 capture=dict(name=f'semantic-layout-{location}-{name}',
                                              expectedRootDrawn=True,
                                              expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                                              baselineRootDraw=1, requestedRootDraw=5,
                                              requestedLoop=6, completedLoop=7)))
                rows[-1]['previewCapture'] = dict(rows[-1]['capture'], name=f'semantic-layout-{location}-{name}-viewport')
            value['layouts'].append(dict(location=location, preparations=count, complete=True, samples=rows))
        native_probe.require_semantic_layout(dict(semanticProfiles=value))
        for key, replacement in (('adjacent', True), ('sameControls', False), ('sameGraphic', False),
                                 ('preparations', 3), ('focused', False), ('caret', 0),
                                 ('viewportFullyVisible', False), ('previewDrawSequence', 8)):
            bad = copy.deepcopy(value)
            bad['layouts'][0]['samples'][1][key] = replacement
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_semantic_layout(dict(semanticProfiles=bad))

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        (self.root / 'gradle.properties').write_text('mod_version=fixture\n')
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        product.parent.mkdir(parents=True)
        product.write_bytes(b'Fixture product input')
        self.fixture = self.root / 'verification/neoforge-1_21_1/runs/native'
        self.fixture.mkdir(parents=True)
        (self.fixture / '.lootr-styled-fixture').write_text('lootr-styled-native-verification-v1\n')
        self.settings = self.fixture / 'config/lootr_styled/settings.json'
        self.settings.parent.mkdir(parents=True)
        self.settings.write_text('Preserve running client input')
        for name, replacement in [('ROOT', self.root), ('reform_dependency', lambda *_: {'sha256': 'fixture'})]:
            mocked = patch.object(native_probe, name, replacement)
            mocked.start()
            self.addCleanup(mocked.stop)


    def runtime_artifact_facts(self, viewport=False):
        facts = {}
        for mod, members in {
            'lootr_styled': ('design/inherent/lootr_styled/ResourceId.class',
                             'design/inherent/lootr_styled/client/ClientRuntime.class',
                             'design/inherent/lootr_styled/client/StylePreferences.class'),
            'reform': ('design/inherent/reform/minecraft/client/ClientFileSettings.class',
                       'design/inherent/reform/minecraft/client/ClientEditingWorkflow.class',
                       'design/inherent/reform/minecraft/client/ClientGraphicHost.class')
                      + (native_probe.VIEWPORT_REFORM_WITNESSES if viewport else ()),
        }.items():
            relative = f'runtime-artifacts/{mod}.jar'
            path = self.fixture / relative
            path.parent.mkdir(exist_ok=True)
            witnesses = []
            with zipfile.ZipFile(path, 'w') as archive:
                for member in members:
                    # Symbolic class bytes exercise the receipt verifier, not JVM class loading.
                    content = ('Fixture class resource: ' + member).encode()
                    archive.writestr(member, content)
                    witnesses.append(dict(member=member, sha256=hashlib.sha256(content).hexdigest(),
                                          resource='jar:' + path.as_uri() + '!/' + member,
                                          resourceMatchesArchive=True))
            facts[mod] = dict(copy=relative, path=str(path), bytes=path.stat().st_size,
                              sha256=native_probe.digest(path), witnesses=witnesses)
        return facts

    def test_viewport_runtime_requires_its_actual_navigation_class_resources(self):
        facts = self.runtime_artifact_facts()
        with self.assertRaisesRegex(RuntimeError, 'class-resource'):
            native_probe.require_runtime_artifacts({'runtimeArtifacts': facts}, self.fixture, True)
        facts = self.runtime_artifact_facts(viewport=True)
        native_probe.require_runtime_artifacts({'runtimeArtifacts': facts}, self.fixture, True)
        with self.assertRaisesRegex(RuntimeError, 'class-resource'):
            native_probe.require_runtime_artifacts({'runtimeArtifacts': facts}, self.fixture)
        bad = copy.deepcopy(facts)
        bad['reform']['witnesses'][-1]['resourceMatchesArchive'] = False
        with self.assertRaisesRegex(RuntimeError, 'class-resource'):
            native_probe.require_runtime_artifacts({'runtimeArtifacts': bad}, self.fixture, True)

    def test_runtime_archives_keep_loaded_bytes_distinct_from_original_inputs(self):
        facts = self.runtime_artifact_facts()
        native_probe.require_runtime_artifacts(dict(runtimeArtifacts=facts,
            artifactSha256='expected-original-before-remap', libraryInputSha256='expected-library'), self.fixture)

    def test_runtime_archives_refuse_missing_or_misidentified_copies_and_classes(self):
        facts = self.runtime_artifact_facts()
        for bad in (None, {}, {'reform': facts['reform']}, {**facts, 'foreign': facts['reform']}):
            with self.subTest(value=bad), self.assertRaisesRegex(RuntimeError, 'Loaded runtime'):
                native_probe.require_runtime_artifacts({'runtimeArtifacts': bad}, self.fixture)
        for key, bad in [('copy', '../outside.jar'), ('bytes', True), ('bytes', 0),
                         ('bytes', 64 * 1024 * 1024 + 1), ('sha256', 'other'), ('path', ''),
                         ('witnesses', []), ('witnesses', [facts['reform']['witnesses'][0]] * 3)]:
            broken = copy.deepcopy(facts)
            broken['reform'][key] = bad
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Loaded runtime'):
                native_probe.require_runtime_artifacts({'runtimeArtifacts': broken}, self.fixture)
        for key, bad in [('sha256', 'other'), ('resourceMatchesArchive', False),
                         ('member', 'foreign.class'), ('resource', '')]:
            broken = copy.deepcopy(facts)
            broken['reform']['witnesses'][0][key] = bad
            with self.subTest(witness=key), self.assertRaisesRegex(RuntimeError, 'Loaded runtime'):
                native_probe.require_runtime_artifacts({'runtimeArtifacts': broken}, self.fixture)

    def test_runtime_archive_copy_corruption_cannot_reuse_a_good_receipt(self):
        facts = self.runtime_artifact_facts()
        path = self.fixture / facts['reform']['copy']
        path.write_bytes(b'Corrupt archive')
        with self.assertRaisesRegex(RuntimeError, 'copy/hash'):
            native_probe.require_runtime_artifacts({'runtimeArtifacts': facts}, self.fixture)
        facts['reform'].update(bytes=path.stat().st_size, sha256=native_probe.digest(path))
        with self.assertRaisesRegex(RuntimeError, 'cannot supply'):
            native_probe.require_runtime_artifacts({'runtimeArtifacts': facts}, self.fixture)

    def test_expected_hash_markers_cannot_replace_loaded_archive_evidence_in_main(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        report = dict(passed=True, artifactSha256=native_probe.digest(product),
                      libraryInputSha256='fixture', snapshots=[{}, {}], sharedGraphicHost={})
        (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps(report))
        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.return_value = 0
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run', '--preview-host']):
                    with self.assertRaisesRegex(RuntimeError, 'Loaded runtime artifacts'):
                        native_probe.main()

    def test_preparation_removes_only_stopped_fixture_runtime_copies(self):
        directory = self.fixture / 'runtime-artifacts'
        directory.mkdir()
        saved = directory / 'reform.jar'
        saved.write_bytes(b'Keep while live')
        (self.fixture / '.lootr-styled-probe-pid').write_text(str(os.getpid()))
        with self.assertRaisesRegex(ValueError, 'before preparing'):
            native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertEqual(saved.read_bytes(), b'Keep while live')
        (self.fixture / '.lootr-styled-probe-pid').unlink()
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(directory.exists())


    def test_a_live_fixture_pid_refuses_before_inputs_or_marker_are_replaced(self):
        marker = self.fixture / '.lootr-styled-probe-pid'
        marker.write_text(str(os.getpid()))
        report = self.fixture / 'lootr-styled-probe-report.json'
        report.write_text('Preserve live report')
        capture = self.fixture / 'reform-home.png'
        capture.write_bytes(b'Preserve live capture')
        with self.assertRaisesRegex(ValueError, 'before preparing'):
            native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertEqual('Preserve running client input', self.settings.read_text())
        self.assertEqual(str(os.getpid()), marker.read_text())
        self.assertEqual('Preserve live report', report.read_text())
        self.assertEqual(b'Preserve live capture', capture.read_bytes())

    def test_a_stopped_fixture_cannot_reuse_a_previous_success_receipt(self):
        receipts = ('lootr-styled-probe-report.json', 'lootr-styled-probe-state.txt',
                    'lootr-styled-shutdown-report.json', 'lootr-styled-cleanup-failure-report.json',
                    'lootr-styled-selection-states-report.json',
                    'lootr-styled-cleanup-failure-synchronous-report.json',
                    'lootr-styled-cleanup-failure-replaced-report.json')
        for name in receipts:
            (self.fixture / name).write_text('Previous run')
        native_probe.prepare('neoforge-1_21_1', 'native')
        for name in receipts:
            self.assertFalse((self.fixture / name).exists(), name)

    def test_stopped_preparation_clears_owned_captures_but_keeps_other_files(self):
        for name in ('reform-home.png', 'reform-navigation.png', 'shared-host-3.png', 'production-inspection-comparison.png', 'production-inspection-comparison-3.png',
                     'lootr-styled-entry-controls.json', 'lootr-styled-ui-observations.json'):
            (self.fixture / name).write_bytes(b'Previous capture')
        (self.fixture / 'operator-reference.png').write_bytes(b'Keep reference')
        native_probe.prepare('neoforge-1_21_1', 'native')
        for name in ('reform-home.png', 'reform-navigation.png', 'shared-host-3.png', 'production-inspection-comparison.png', 'production-inspection-comparison-3.png',
                     'lootr-styled-entry-controls.json', 'lootr-styled-ui-observations.json'):
            self.assertFalse((self.fixture / name).exists(), name)
        self.assertEqual(b'Keep reference', (self.fixture / 'operator-reference.png').read_bytes())

    def test_graphics_scope_is_explicit_and_cleared_by_ordinary_preparation(self):
        marker = self.fixture / '.lootr-styled-graphic-probe'
        native_probe.prepare('neoforge-1_21_1', 'native', graphics_only=True)
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())
        host = self.fixture / '.lootr-styled-host-probe'
        native_probe.prepare('neoforge-1_21_1', 'native', preview_host=True)
        self.assertTrue(host.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(host.exists())
        production = self.fixture / '.lootr-styled-production-shutdown'
        native_probe.prepare('neoforge-1_21_1', 'native', production_shutdown=True)
        self.assertTrue(production.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(production.exists())
        viewport = self.fixture / '.lootr-styled-production-viewport'
        native_probe.prepare('neoforge-1_21_1', 'native', production_viewport=True)
        self.assertTrue(viewport.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(viewport.exists())

    def test_production_close_scope_preserves_other_selected_inputs(self):
        for scope in ('scene', 'graphics_only', 'preview_host', 'production_shutdown', 'production_viewport'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', production_close=True, **{scope: True})
        self.assertEqual('Preserve running client input', self.settings.read_text())
        marker = self.fixture / '.lootr-styled-production-close'
        native_probe.prepare('neoforge-1_21_1', 'native', production_close=True)
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_production_document_scope_and_complete_guarded_result(self):
        for scope in ('scene', 'graphics_only', 'preview_host', 'production_shutdown',
                      'production_viewport', 'production_close', 'production_effects'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', production_document=True, **{scope: True})
        self.assertEqual('Preserve running client input', self.settings.read_text())
        marker = self.fixture / '.lootr-styled-production-document'
        native_probe.prepare('neoforge-1_21_1', 'native', production_document=True)
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())
        keys = ('conflictSameOwnerRoot', 'comparedModelsAndArtwork', 'resolutionDoesNotSave',
                'importNoImplicitPreview', 'importValueFormatDistinctFromNativeFile',
                'staleImportTargetRefused', 'wholeDraftInvalidImportRetained',
                'undoRestoresCompleteDraft', 'originalSavedValuesRestored',
                'resourceGenerationUnchanged', 'closedCleanly')
        value = document_result()
        native_probe.require_production_document({'productionDocument': value})
        for key in keys:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production document'):
                native_probe.require_production_document({'productionDocument': {**value, key: False}})

    def test_production_document_rejects_missing_or_inconsistent_native_history(self):
        good = document_result()
        native_probe.require_production_document({'productionDocument': good})
        mutations = (
            lambda v: v.pop('nativeChoiceHistory'),
            lambda v: v.pop('nativeChoiceUndoStepsPreserved'),
            lambda v: v.update(nativeChoiceUndoStepsPreserved=False),
            lambda v: v['nativeChoiceHistory'].pop(),
            lambda v: v['nativeChoiceHistory'][3].update(rawFreshObjects='AUTO'),
            lambda v: v['nativeChoiceHistory'][4].update(rawFreshObjects='ON'),
            lambda v: v['nativeChoiceHistory'][1].update(rawFreshObjects='UNKNOWN'),
            lambda v: v['nativeChoiceHistory'][0].update(rootDraw=-1),
            lambda v: v['nativeChoiceHistory'][1].update(rootDraw=4),
            lambda v: v['nativeChoiceHistory'][2].update(sameEditor=False),
            lambda v: v['nativeChoiceHistory'][3].update(savedBytesUnchanged=False),
            lambda v: v['nativeChoiceHistory'][2].pop('revision'),
            lambda v: v['nativeChoiceHistory'][2]['revision'].update(context='foreign'),
            lambda v: v['nativeChoiceHistory'][2]['revision'].update(session='foreign'),
            lambda v: v['nativeChoiceHistory'][3]['revision'].update(sourceRevision='changed'),
            lambda v: v['nativeChoiceHistory'][3]['revision'].update(version=2),
            lambda v: v['nativeChoiceHistory'][0]['revision'].update(generation=-1),
            lambda v: v.pop('choicePointerDispatches'),
            lambda v: v['choicePointerDispatches'].pop(),
            lambda v: v['choicePointerDispatches'][0].update(downHandled=False),
            lambda v: v['choicePointerDispatches'][0].update(upHandled=None),
            lambda v: v['choicePointerDispatches'][0].update(event='wrong'),
            lambda v: v['choicePointerDispatches'][1].update(rawBefore='AUTO'),
            lambda v: v['choicePointerDispatches'][1].update(root=2),
            lambda v: v['choicePointerDispatches'][1].update(x=float('nan')),
            lambda v: v['choicePointerDispatches'][1].update(y=10**500),
        )
        for i, mutate in enumerate(mutations):
            bad = copy.deepcopy(good)
            mutate(bad)
            with self.subTest(mutation=i), self.assertRaisesRegex(RuntimeError, 'Production document'):
                native_probe.require_production_document({'productionDocument': bad})
        # The initial saved enum is independent of the direction/history invariant.
        other = document_result()
        for row, value in zip(other['nativeChoiceHistory'], ('OFF', 'AUTO', 'OFF', 'AUTO', 'OFF')):
            row['rawFreshObjects'] = value
        for row, value in zip(other['choicePointerDispatches'], ('OFF', 'AUTO')):
            row['rawBefore'] = value
        native_probe.require_production_document({'productionDocument': other})

    def test_production_effects_scope_preserves_inputs_and_clears_its_marker(self):
        for scope in ('scene', 'graphics_only', 'preview_host', 'production_shutdown', 'production_viewport', 'production_close'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', production_effects=True, **{scope: True})
        self.assertEqual('Preserve running client input', self.settings.read_text())
        marker = self.fixture / '.lootr-styled-production-effects'
        native_probe.prepare('neoforge-1_21_1', 'native', production_effects=True)
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_filtered_document_actions_cover_all_fields_without_write(self):
        defaults = dict(enabled='true',models='lootr_styled:default',artwork='lootr_styled:default',freshObjects='AUTO')
        staged = dict(enabled='false',models='lootr_styled:vanilla',artwork='lootr_styled:vanilla',freshObjects='OFF')
        facts = dict(query='Vanilla',hiddenModelAndArtworkControls=True,wholeDocumentDefaultsAndUndo=True,
                     sameOwnerAndNoWrite=True,searchRemovedDefaultChoice=True,stagedWholeDraft=staged,undoneWholeDraft=staged,
                     defaultWholeDraft=defaults,restoredWholeDraft=defaults,redoneWholeDraft=defaults,
                     redoUndoneWholeDraft=staged,setupRedoneWholeDraft=staged,reloadedWholeDraft=defaults,
                     wholeDocumentRedoAndReloadSaved=True,reloadSavedAdditionalStoreReads=1,
                     dirtyReloadRetainedWholeDraft=staged,dirtyReloadRequiresReview=True,resolvedSavedSourceWithoutSave=True,
                     nativeReloadChoices={key:'Observed saved value' for key in defaults})
        value = dict(baselineWholeDraft=defaults,filteredActions=facts)
        native_probe.require_filtered_actions({'productionInput':value})
        for key,replacement in [('query',''),('hiddenModelAndArtworkControls',False),
                                ('sameOwnerAndNoWrite',False),('undoneWholeDraft',defaults),
                                ('defaultWholeDraft',staged),('restoredWholeDraft',staged),
                                ('redoneWholeDraft',staged),('redoUndoneWholeDraft',defaults),
                                ('setupRedoneWholeDraft',defaults),('reloadedWholeDraft',staged),
                                ('wholeDocumentRedoAndReloadSaved',False),
                                ('dirtyReloadRetainedWholeDraft',defaults),('dirtyReloadRequiresReview',False),
                                ('resolvedSavedSourceWithoutSave',False),('nativeReloadChoices',{}),
                                ('nativeReloadChoices',{key:'Your draft' for key in defaults}),
                                ('reloadSavedAdditionalStoreReads',0),('reloadSavedAdditionalStoreReads',True)]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Filtered document actions'):
                native_probe.require_filtered_actions({'productionInput':{**value,'filteredActions':{**facts,key:replacement}}})

    def test_production_locale_scope_is_exclusive_and_isolated(self):
        fixture, _, command = native_probe.prepare('neoforge-1_21_1','native',production_locale=True)
        self.assertEqual(fixture.name, 'native-locale')
        self.assertNotEqual(fixture, self.fixture)
        self.assertIn('-PlocaleProbe=true', command)
        marker = fixture / '.lootr-styled-production-locale'
        self.assertTrue(marker.is_file())
        with self.assertRaisesRegex(ValueError,'Choose one'):
            native_probe.prepare('neoforge-1_21_1','native',production_locale=True,production_input=True)
        native_probe.prepare('neoforge-1_21_1','native')
        self.assertTrue(marker.is_file())
        self.assertFalse((self.fixture / '.lootr-styled-production-locale').exists())

    def test_production_locale_requires_native_witness_and_complete_retained_input(self):
        baseline=dict(enabled='true',models='lootr_styled:default',artwork='lootr_styled:default',freshObjects='AUTO')
        invalid={**baseline,'enabled':'false','models':'bad id'}
        def state(phase,lang,unicode,done,widths,generation):
            return dict(phase=phase,language=lang,unicode=unicode,doneLabel=done,fontWidths=widths,
                        generation=generation,draft=invalid,canSubmit=False,text='bad id',caret=3,
                        selection='ad',modelFocus=True)
        states=[state('original','en_us',False,'Done',[8,16,20,8],'a'),
                state('changed','de_de',True,'Fertig',[16,24,28,10],'b'),
                state('restored','en_us',False,'Done',[8,16,20,8],'c')]
        value=dict(states=states,baselineWholeDraft=baseline,invalidWholeDraft=invalid,
                   restoredWholeDraft=baseline,localeRoundTripRetainsWholeDraft=True,
                   caretSelectionFocusAndSaveGuardRetained=True,originalLocaleRestored=True,
                   settingsUnchanged=True,sameOwnerUntilClose=True,closedCleanly=True)
        native_probe.require_production_locale({'productionLocale':value})
        for key,replacement in [('modelFocus',False),('caret',0),('language','en_us'),('unicode',False),
                                ('doneLabel','Done'),('fontWidths',[8,16,20,8]),('generation','a'),('draft',baseline)]:
            bad=copy.deepcopy(value);bad['states'][1][key]=replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production locale'):
                native_probe.require_production_locale({'productionLocale':bad})
        for states in [[],[None]*3]:
            with self.assertRaisesRegex(RuntimeError,'Production locale'):
                native_probe.require_production_locale({'productionLocale':{**value,'states':states}})

    def test_production_operation_scope_is_exclusive_and_cleared(self):
        marker = self.fixture / '.lootr-styled-production-operation'
        native_probe.prepare('neoforge-1_21_1', 'native', production_operation=True)
        self.assertTrue(marker.is_file())
        with self.assertRaisesRegex(ValueError, 'Choose one'):
            native_probe.prepare('neoforge-1_21_1', 'native', production_operation=True, production_effects=True)
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_production_operation_requires_same_running_handle_and_actual_application(self):
        def state(phase, size):
            return dict(phase=phase, window=size, gui=size, handle='original-handle',
                        operation='lootr_styled:reload', state='RUNNING', holding=True,
                        requests=1, releases=0, nativeEntryAttempts=0, technicalExpanded=True)
        value = dict(runningHandleAndDisclosureRetained=True, oneActualReloadAfterRelease=True,
                     sourceFileUnchanged=True, sameDraftAndOwner=True, closedCleanly=True,
                     savedRevision='saved', oldGeneration='old',
                     states=[state('running','854x480'),state('narrow','320x240'),state('returned','854x480')],
                     completedReload=dict(handle='original-handle',operation='lootr_styled:reload',
                                          hasPersistenceReceipt=False,application='APPLIED',
                                          sourceRevision='saved',generation='new'))
        native_probe.require_production_operation({'productionOperation': value})
        for key, replacement in [('handle','replacement'),('state','COMPLETED'),('holding',False),
                                 ('nativeEntryAttempts',1),('technicalExpanded',False),('window','854x480')]:
            bad = copy.deepcopy(value)
            bad['states'][1][key] = replacement
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError,'Production operation'):
                native_probe.require_production_operation({'productionOperation':bad})
        for key, replacement in [('handle','replacement'),('hasPersistenceReceipt',True),
                                 ('application','FAILED'),('sourceRevision','different'),('generation','old')]:
            bad = copy.deepcopy(value)
            bad['completedReload'][key] = replacement
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError,'Production operation'):
                native_probe.require_production_operation({'productionOperation':bad})
        for states in [[],[None]*3]:
            with self.assertRaisesRegex(RuntimeError,'Production operation'):
                native_probe.require_production_operation({'productionOperation':{**value,'states':states}})

    def test_semantic_profile_scope_is_exclusive_and_cleared(self):
        marker = self.fixture / '.lootr-styled-semantic-profiles'
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True)
        self.assertTrue(marker.is_file())
        for scope in ('scene', 'graphics_only', 'production_chooser', 'production_viewport'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True, **{scope: True})
            self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_semantic_completion_has_isolated_source_and_refuses_unreconciled_retirement(self):
        for options in ({'mode': 'fresh'}, {'mode': 'native', 'semantic_profiles': True}):
            with self.assertRaises(ValueError):
                native_probe.prepare('neoforge-1_21_1', semantic_completion=True, **options)
        fixture, _, command = native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion=True)
        self.assertEqual(self.fixture.with_name('native-completion'), fixture)
        self.assertIn('-PcompletionProbe=true', command)
        self.assertTrue((fixture / '.lootr-styled-semantic-completion').is_file())
        source = fixture / 'config/lootr_styled/completion_fixture/profile.json'
        self.assertEqual({'format': 1, 'title': 'Completion source marker'}, json.loads(source.read_text()))
        self.assertEqual('Preserve running client input', self.settings.read_text())
        expected = source.read_bytes()
        report = fixture / 'lootr-styled-probe-report.json'
        report.write_bytes(b'Preserve consequential report')
        runtime = fixture / 'runtime-artifacts'
        runtime.mkdir()
        archive = runtime / 'previous.jar'
        archive.write_bytes(b'Preserve exact runtime copy')
        source.write_bytes(b'{"format":1,"title":"Preserve changed source"}')
        with self.assertRaisesRegex(ValueError, 'Preserve unexpected'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion=True)
        self.assertIn(b'Preserve changed source', source.read_bytes())
        self.assertEqual(b'Preserve consequential report', report.read_bytes())
        self.assertEqual(b'Preserve exact runtime copy', archive.read_bytes())
        source.write_bytes(expected)
        held = source.parent.with_name('completion_fixture.retired')
        source.parent.rename(held)
        settings = source.parent.parent / 'settings.json'
        before = settings.read_bytes()
        with self.assertRaisesRegex(ValueError, 'Retain and reconcile'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion=True)
        self.assertEqual(before, settings.read_bytes())
        self.assertTrue((held / 'profile.json').is_file())
        self.assertEqual(b'Preserve consequential report', report.read_bytes())
        self.assertEqual(b'Preserve exact runtime copy', archive.read_bytes())

    def completion_evidence(self):
        names = ('offer does not edit', 'highlight only', 'dismiss retains raw',
                 'explicit acceptance', 'custom raw and selection', 'blur and refocus',
                 'malformed with valid sibling', 'disclosure retains input',
                 'repair restores complete draft', 'source offer before withdrawal',
                 'withdrawn source cannot accept or narrate old offer',
                 'explicit recovery after source restoration')
        rows = [dict(check=name) for name in names]
        for i in (4, 5):
            rows[i].update(raw='fixture:retained_id', draft='fixture:retained_id', caret=7, highlighted='xture')
        for i in (6, 7):
            rows[i].update(raw='bad id', draft='bad id', caret=3, highlighted='ad', canSubmit=False, saveActive=False)
        rows[10].update(raw='lootr_styled_local:completion_f', draft='lootr_styled_local:completion_f', inputNarration='', rootNarration='')
        for i, generation in zip((9, 10, 11), ('before', 'withdrawn', 'restored')):
            rows[i]['sourceGeneration'] = generation
        value = dict(complete=True, sourceRestored=True, sourceReloads=2, initialGeneration='before', observations=rows, providerEntries=0,
                     retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0)
        return value

    def test_semantic_completion_rejects_lost_input_guard_or_private_source(self):
        value = self.completion_evidence()
        native_probe.require_semantic_completion(dict(semanticCompletion=value))
        bad = []
        for index, key, replacement in ((4, 'raw', 'normalized'), (5, 'caret', 0),
                                        (6, 'saveActive', True), (7, 'highlighted', ''),
                                        (10, 'rootNarration', 'Completion source marker'),
                                        (10, 'raw', 'lootr_styled_local:completion_fixture')):
            copy_value = copy.deepcopy(value)
            copy_value['observations'][index][key] = replacement
            bad.append(copy_value)
        for key, replacement in (('complete', False), ('sourceRestored', False), ('providerEntries', 1), ('nativeBytes', False), ('sourceReloads', 1), ('initialGeneration', 'wrong')):
            copy_value = copy.deepcopy(value); copy_value[key] = replacement; bad.append(copy_value)
        for case in bad:
            with self.assertRaises(RuntimeError):
                native_probe.require_semantic_completion(dict(semanticCompletion=case))

    def test_paired_completion_requires_original_scope_and_clears_modifier(self):
        with self.assertRaisesRegex(ValueError, 'requires --semantic-completion'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion_pair=True)
        fixture, _, _ = native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion=True, semantic_completion_pair=True)
        marker = fixture / '.lootr-styled-semantic-completion-pair'
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_completion=True)
        self.assertFalse(marker.exists())

    def test_paired_completion_refuses_duplicate_fields_foreign_source_and_owner_loss(self):
        models = dict(self.completion_evidence(), field='models', sameEditor=True, editorIdentityChecks=10)
        artwork = copy.deepcopy(models)
        artwork.update(field='artwork', editorIdentityChecks=20, initialGeneration='restored')
        for row, generation in zip(artwork['observations'][-3:], ('restored', 'withdrawn-artwork', 'restored-artwork')):
            row['sourceGeneration'] = generation
        value = dict(complete=True, paired=True, sameEditor=True, roles=[models, artwork], providerEntries=0,
                     retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0)
        native_probe.require_semantic_completion_pair(dict(semanticCompletion=value))
        for key, replacement in (('field', 'models'), ('sameEditor', False), ('editorIdentityChecks', 10),
                                 ('initialGeneration', 'foreign')):
            bad = copy.deepcopy(value); bad['roles'][1][key] = replacement
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_semantic_completion_pair(dict(semanticCompletion=bad))
        for key, replacement in (('paired', False), ('complete', False), ('providerEntries', 1)):
            bad = copy.deepcopy(value); bad[key] = replacement
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_semantic_completion_pair(dict(semanticCompletion=bad))

    def test_semantic_subject_extension_requires_native_scope_and_clears(self):
        marker = self.fixture / '.lootr-styled-semantic-subjects'
        with self.assertRaisesRegex(ValueError, 'requires --semantic-profiles'):
            native_probe.prepare('neoforge-1_21_1', 'native', semantic_subjects=True)
        for options in (dict(mode='fresh'), dict(mode='native', local_profile=self.root)):
            with self.subTest(options=options), self.assertRaisesRegex(ValueError, 'native baseline'):
                native_probe.prepare('neoforge-1_21_1', semantic_profiles=True,
                                     semantic_subjects=True, **options)
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True, semantic_subjects=True)
        self.assertTrue(marker.is_file())
        native_probe.prepare('neoforge-1_21_1', 'native', semantic_profiles=True)
        self.assertFalse(marker.exists())

    def test_semantic_subject_report_requires_all_combinations_draws_and_siblings(self):
        base = dict(enabled=True, models='lootr_styled:default',
                    artwork='lootr_styled:default', freshObjects='AUTO')
        inputs = [dict(basis='DRAFT', **base) for _ in range(4)]
        subjects = []
        for container in ('BARREL', 'CHEST', 'TRAPPED_CHEST'):
            for looted in (False, True):
                for opened in (False, True):
                    subject = dict(container=container, looted=looted, opened=opened,
                                   open=opened if container == 'BARREL' else False,
                                   lid=0 if container == 'BARREL' else int(opened))
                    index = len(inputs)
                    inputs.append(dict(basis='DRAFT', subject=subject, **base))
                    subjects.append(dict(container=container, looted=looted, opened=opened,
                                         inputIndex=index, drawSequence=index, camera='edited camera'))
        artwork = []
        for choice, identity in (('Vanilla', 'lootr_styled:vanilla'), ('Default', base['artwork'])):
            index = len(inputs)
            inputs.append(dict(basis='DRAFT', **{**base, 'artwork':identity}))
            artwork.append(dict(choice=choice, inputIndex=index, drawSequence=index))
        value = dict(complete=True, retainedInputBytes=0, retainedOutputBytes=0, nativeBytes=0,
                     capturedInputs=inputs, subjectMatrix=dict(complete=True, subjects=subjects,
                                                              artwork=artwork, camera='edited camera'))
        native_probe.require_semantic_subjects(dict(semanticProfiles=value))
        bad_cases = []
        bad = copy.deepcopy(value); bad['subjectMatrix']['subjects'].pop(); bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'].append(copy.deepcopy(inputs[-1])); bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['subjectMatrix']['subjects'][1]['camera']='reset'; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['subjectMatrix']['subjects'][1]['drawSequence']=4; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'][5]['subject']=copy.deepcopy(inputs[4]['subject']); bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'][4]['models']='lootr_styled:vanilla'; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'][16]['models']='lootr_styled:vanilla'; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'][16]['basis']='AUDITION'; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['nativeBytes']=False; bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['capturedInputs'][4]['subject']['lid']=float('nan'); bad_cases.append(bad)
        bad = copy.deepcopy(value); bad['subjectMatrix']['complete']=False; bad_cases.append(bad)
        for index, bad in enumerate(bad_cases):
            with self.subTest(index=index), self.assertRaises(RuntimeError):
                native_probe.require_semantic_subjects(dict(semanticProfiles=bad))

    def test_production_chooser_scope_is_exclusive_and_cleared(self):
        marker = self.fixture / '.lootr-styled-production-chooser'
        native_probe.prepare('neoforge-1_21_1', 'native', production_chooser=True)
        self.assertTrue(marker.is_file())
        with self.assertRaisesRegex(ValueError, 'Choose one'):
            native_probe.prepare('neoforge-1_21_1', 'native', production_chooser=True, production_input=True)
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_production_chooser_requires_inspection_without_staging(self):
        def state(phase, size):
            return dict(phase=phase, window=size, gui=size, query='Vanilla', caret=3, selection='an',
                        queryFocus=True, inspected='lootr_styled:vanilla',
                        models='lootr_styled:default', artwork='lootr_styled:default')
        states = [state('inspected','854x480'), state('narrow','320x240'), state('returned','854x480')]
        value = dict(searchRemovedDefaultChoice=True, queryAndInspectionSurviveWindowReflow=True,
                     inspectionDoesNotStage=True, sameDraftAndOwner=True,
                     sourceFileAndGenerationUnchanged=True, closedCleanly=True,
                     baselineModels='lootr_styled:default', baselineArtwork='lootr_styled:default', states=states,
                     workspaceNavigation=self.workspace_navigation(),
                     unresolvedManualIdSurvivesWindowReflow=True,
                     inspectionSameCaptureAcrossWindowReflow=True,
                     inspectionNativeFieldCycle=['Enabled','Fresh Objects','Models','Artwork','Enabled'],
                     inspectionNativeScrollAccepted=True,inspectionFieldYBeforeScroll=107,inspectionFieldYAfterScroll=-13,
                     inspectionComparisonCaptureDraws=5,
                     inspectionScrollFrames=[dict(image=i,completedDraws=5,fieldY=-84-30*i)for i in range(4)],
                     inspectionComparison=dict(field='enabled',baseline='"true"',draft='"true"',baselineCaption='On',draftCaption='On',baselineCanonical='true',draftCanonical='true',effectiveAvailable=False),
                     unresolvedStates=self.unresolved_chooser())
        native_probe.require_production_chooser({'productionChooser': value})
        for bad in [[], [None]*3, [states[0],{**states[1],'queryFocus':False},states[2]],
                    [states[0],states[1],{**states[2],'models':'lootr_styled:vanilla'}],
                    [states[0],{**states[1],'inspected':'lootr_styled:default'},states[2]]]:
            with self.subTest(states=bad), self.assertRaisesRegex(RuntimeError,'Production chooser'):
                native_probe.require_production_chooser({'productionChooser': {**value,'states':bad}})
        with self.assertRaisesRegex(RuntimeError,'Production chooser'):
            native_probe.require_production_chooser({'productionChooser': {**value,'inspectionDoesNotStage':False}})
        for key,replacement in [('baselineCaption','Off'),('draftCaption','true'),
                                ('baselineCanonical','false'),('draftCanonical','On')]:
            wrong = copy.deepcopy(value)
            wrong['inspectionComparison'][key] = replacement
            with self.subTest(caption=key),self.assertRaisesRegex(RuntimeError,'inspection'):
                native_probe.require_production_chooser({'productionChooser':wrong})
        for key,replacement in [('inspectionSameCaptureAcrossWindowReflow',False),
                                ('inspectionNativeFieldCycle',['Enabled','Models','Artwork','Fresh Objects','Enabled']),
                                ('inspectionNativeScrollAccepted',False),('inspectionFieldYAfterScroll',107),
                                ('inspectionComparisonCaptureDraws',3),('inspectionScrollFrames',[]),
                                ('inspectionComparison',dict(field='enabled',baseline='true',draft='true',effectiveAvailable=False))]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'inspection'):
                native_probe.require_production_chooser({'productionChooser':{**value,key:replacement}})

    def test_production_chooser_matches_authored_long_title_and_narration(self):
        title = ('Woodland containers with alternating polished trim and dark oak panels ' * 3)[:160]
        choice = dict(id='lootr_styled_local:fixture', title=title, query=title[:32])
        def state(phase, window):
            return dict(phase=phase, window=window, gui=window, query=choice['query'], caret=3,
                        selection=choice['query'][1:3], queryFocus=True, inspected=choice['id'],
                        models=choice['id'], artwork=choice['id'])
        value = dict(searchRemovedDefaultChoice=True, queryAndInspectionSurviveWindowReflow=True,
                     inspectionDoesNotStage=True, sameDraftAndOwner=True,
                     sourceFileAndGenerationUnchanged=True, closedCleanly=True,
                     baselineModels=choice['id'], baselineArtwork=choice['id'],
                     inspectedTitle=title, inspectedId=choice['id'], queryText=choice['query'],
                     inspectedChoiceNarration='Button ' + title, workspaceNavigation=self.workspace_navigation(),
                     states=[state('inspected','854x480'), state('narrow','320x240'),
                             state('returned','854x480')], unresolvedManualIdSurvivesWindowReflow=True,
                     inspectionSameCaptureAcrossWindowReflow=True,
                     inspectionNativeFieldCycle=['Enabled','Fresh Objects','Models','Artwork','Enabled'],
                     inspectionNativeScrollAccepted=True,inspectionFieldYBeforeScroll=107,inspectionFieldYAfterScroll=-13,
                     inspectionComparisonCaptureDraws=5,
                     inspectionScrollFrames=[dict(image=i,completedDraws=5,fieldY=-84-30*i)for i in range(4)],
                     inspectionComparison=dict(field='enabled',baseline='"true"',draft='"true"',baselineCaption='On',draftCaption='On',baselineCanonical='true',draftCanonical='true',effectiveAvailable=False),
                     unresolvedStates=self.unresolved_chooser(choice['query'],choice['id']))
        native_probe.require_production_chooser({'productionChooser': value}, choice)
        for key, replacement in [('inspectedTitle', title[:-1]), ('inspectedId','lootr_styled:default'),
                                 ('queryText','Vanilla'), ('inspectedChoiceNarration',title[:80])]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError,'Production chooser'):
                native_probe.require_production_chooser({'productionChooser': {**value,key:replacement}}, choice)
        stale = copy.deepcopy(value)
        stale['states'][1]['inspected'] = 'lootr_styled:vanilla'
        with self.assertRaisesRegex(RuntimeError,'Production chooser'):
            native_probe.require_production_chooser({'productionChooser':stale}, choice)

    def unresolved_chooser(self, query='Vanilla', baseline='lootr_styled:default'):
        def state(phase, size):
            return dict(phase=phase, window=size, gui=size, query=query, caret=3, selection=query[1:3],
                        queryFocus=False, inspected='missing:preview_fixture',
                        manualCaret=3,manualSelection='is',manualFocus=True,useSelectionActive=False,
                        sourceDetailsOpen=True,models=baseline,artwork=baseline,
                        narration='Unknown reference\nReference is not present in this complete index')
        return [state('missing','854x480'),state('narrow','320x240'),state('returned','854x480')]

    def test_unresolved_chooser_refuses_lost_input_and_false_admission(self):
        choice=dict(query='Vanilla')
        value=dict(baselineModels='lootr_styled:default',baselineArtwork='lootr_styled:default',
                   unresolvedManualIdSurvivesWindowReflow=True,unresolvedStates=self.unresolved_chooser())
        native_probe.require_unresolved_chooser(value,choice)
        for key,replacement in [('query',''),('inspected','lootr_styled:default'),('manualFocus',False),
                                ('manualCaret',0),('manualSelection',''),('useSelectionActive',True),
                                ('sourceDetailsOpen',False),('narration','Resolved'),
                                ('narration','unknown reference\nReference is not present in this complete index'),
                                ('models','missing:preview_fixture')]:
            bad=copy.deepcopy(value);bad['unresolvedStates'][1][key]=replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'unresolved manual input'):
                native_probe.require_unresolved_chooser(bad,choice)

    def workspace_navigation(self):
        targets=[dict(attempt='parent',kind='Section',target='Profile selection',outcome='REVEALED'),
                 dict(attempt='appearance',kind='Placement',target='Appearance',outcome='REVEALED'),
                 dict(attempt='settings',kind='Category',target='Settings',outcome='REVEALED'),
                 dict(attempt='root',kind='Home',target='Home',outcome='REVEALED')]
        return dict(query='Models',caret=3,selectionIndex=1,initialFilter='ALL',changedFilter='MODIFIED',
                    expandedCount=3,narrowGui='320x240',bookmarkRestoresNativeQueryFilterAndFocus=True,
                    nativeCategoriesDrawerOpened=True,
                    queryExplicitlyRefocusedInDrawer=True,
                    bookmarkStateSurvivesActualWindowRoundTrip=True,sameOwnerDraftSourceAndGeneration=True,
                    upTargets=targets,ancestorKeyboardVisits=[
                        dict(name=t['target'],narration=t['target']+' button',
                             locationNarration='Home / Settings / Appearance / Profile selection / Models',
                             expectedTarget=t['target'],actualTarget=t['target'],sameRootOwnerAndDraft=True)
                        for t in reversed(targets)])

    def test_workspace_navigation_requires_real_restoration_and_identified_reveals(self):
        value=self.workspace_navigation()
        native_probe.require_workspace_navigation(value)
        for key,replacement in [('query','wrong'),('caret',0),('selectionIndex',3),
                                ('changedFilter','ALL'),('expandedCount',-1),
                                ('bookmarkRestoresNativeQueryFilterAndFocus',False),
                                ('bookmarkStateSurvivesActualWindowRoundTrip',False),
                                ('nativeCategoriesDrawerOpened',False),
                                ('queryExplicitlyRefocusedInDrawer',False),
                                ('sameOwnerDraftSourceAndGeneration',False),('upTargets',[])]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production chooser'):
                native_probe.require_workspace_navigation({**value,key:replacement})
        for key,replacement in [('outcome','FAILED'),('kind','Field'),('attempt','parent')]:
            bad=copy.deepcopy(value);bad['upTargets'][-1][key]=replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production chooser'):
                native_probe.require_workspace_navigation(bad)

    def test_ancestor_menu_requires_all_keyboard_choices_and_actual_targets(self):
        value=self.workspace_navigation()
        native_probe.require_workspace_navigation(value)
        for key,replacement in [('name','Other'),('narration','unlabelled'),
                                ('narration',None),('locationNarration',None),
                                ('locationNarration','Models'),('expectedTarget','wrong'),
                                ('actualTarget','wrong'),('sameRootOwnerAndDraft',False)]:
            bad=copy.deepcopy(value);bad['ancestorKeyboardVisits'][1][key]=replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'ancestor-menu'):
                native_probe.require_workspace_navigation(bad)
        for visits in [[],value['ancestorKeyboardVisits'][:-1],list(reversed(value['ancestorKeyboardVisits']))]:
            with self.subTest(visits=visits),self.assertRaisesRegex(RuntimeError,'ancestor-menu'):
                native_probe.require_workspace_navigation({**value,'ancestorKeyboardVisits':visits})

    def test_location_narration_refuses_duplicate_or_missing_complete_path(self):
        value=self.workspace_navigation()
        native_probe.require_single_location_narration(value)
        for text in [None,'Location: Models',value['ancestorKeyboardVisits'][0]['locationNarration']*2]:
            bad=copy.deepcopy(value);bad['ancestorKeyboardVisits'][0]['locationNarration']=text
            with self.subTest(text=text),self.assertRaisesRegex(RuntimeError,'exactly once'):
                native_probe.require_single_location_narration(bad)
        for bad in [None,{},dict(ancestorKeyboardVisits=[])]:
            with self.subTest(value=bad),self.assertRaisesRegex(RuntimeError,'exactly once'):
                native_probe.require_single_location_narration(bad)

    def test_header_offers_require_real_controls_and_stable_context(self):
        rows=[dict(phase=phase,identity='Lootr: Styled',viewportWidth=854,viewportHeight=480,
                   fontIdentityWidth=80,fontLineHeight=9,locationX=200,locationY=12,locationHeight=20,
                   controls=[dict(caption='Home',x=200,y=12,width=100,height=20,narration='Location: Home')])
              for phase in ['home','profiles','appearance','review','operation']]
        def check(value):
            native_probe.require_header_offers(dict(nativeWidgets=dict(headerOffers=value)))
        check(rows)
        for key,replacement in [('phase','other'),('identity','Page identity'),('viewportWidth',320),
                                ('fontLineHeight',10),('locationX',210),('locationY',30),
                                ('locationHeight',40),('controls',[])]:
            bad=copy.deepcopy(rows);bad[-1][key]=replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'header offer'):
                check(bad)
        for key,replacement in [('y',13),('height',21),('width',900),('narration','Other')]:
            bad=copy.deepcopy(rows);bad[-1]['controls'][0][key]=replacement
            with self.subTest(control=key),self.assertRaisesRegex(RuntimeError,'header offer'):
                check(bad)
        with self.assertRaisesRegex(RuntimeError,'header offer'):
            check(rows[:-1])

    def test_unopened_home_requires_live_observer_and_no_implicit_domain_work(self):
        value=dict(phase='unopened-home',samples=8,startupCatalogueDiscoveries=2,
                   catalogueDiscoveriesDuringHome=0,providerEntriesDuringHome=0,openedDocuments=0,
                   resourceContentLookupsInCallback=0,providerEntriesInCallback=0,
                   otherResourceContentLookupsInCallback=0,nativeMenuBackgroundLookupsInCallback=0,
                   resourceLookupStacks=[],
                   sameFileAndResourceGeneration=True)
        native_probe.require_unopened_home(dict(nativeWidgets=dict(unopenedHome=value)))
        for key,replacement in [('phase','other'),('samples',0),('samples',True),
                                ('startupCatalogueDiscoveries',0),('startupCatalogueDiscoveries',True),
                                ('catalogueDiscoveriesDuringHome',1),('providerEntriesDuringHome',1),
                                ('openedDocuments',1),('resourceContentLookupsInCallback',1),
                                ('providerEntriesInCallback',1),('sameFileAndResourceGeneration',False)]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Unopened Home'):
                native_probe.require_unopened_home(dict(nativeWidgets=dict(unopenedHome={**value,key:replacement})))
        with self.assertRaisesRegex(RuntimeError,'Unopened Home'):
            native_probe.require_unopened_home({})
        background={**value,'resourceContentLookupsInCallback':1,'nativeMenuBackgroundLookupsInCallback':1,
                    'resourceLookupStacks':[['net.minecraft.client.gui.screens.Screen.renderMenuBackgroundTexture(Screen.java:393)',
                                             'net.minecraft.client.renderer.texture.SimpleTexture.load(SimpleTexture.java:30)']]}
        native_probe.require_unopened_home(dict(nativeWidgets=dict(unopenedHome=background)))
        for key,replacement in [('otherResourceContentLookupsInCallback',1),
                                ('nativeMenuBackgroundLookupsInCallback',2),
                                ('resourceContentLookupsInCallback',2),('resourceLookupStacks',[]),
                                ('resourceLookupStacks',[['example.Screen.renderOther(Screen.java:1)']])]:
            with self.subTest(background=key),self.assertRaisesRegex(RuntimeError,'Unopened Home'):
                native_probe.require_unopened_home(dict(nativeWidgets=dict(unopenedHome={**background,key:replacement})))

    def test_unavailable_home_isolated_input_and_live_process_guard(self):
        fixture, _, command = native_probe.prepare('neoforge-1_21_1', 'native', unavailable_home=True)
        self.assertEqual(self.root / 'verification/neoforge-1_21_1/runs/native-unavailable', fixture)
        self.assertIn('-PunavailableHome=true', command)
        settings=fixture/'config/lootr_styled/settings.json'
        self.assertEqual(b'{"format":', settings.read_bytes())
        self.assertEqual(hashlib.sha256(settings.read_bytes()).hexdigest(),
                         (fixture/'.lootr-styled-unavailable-home').read_text().strip())
        self.assertEqual('Preserve running client input', self.settings.read_text())
        (fixture/'.lootr-styled-probe-pid').write_text(str(os.getpid()))
        settings.write_text('Preserve live unavailable fixture')
        refusal = 'may still be running' if os.name == 'posix' else 'Confirm the previous fixture JVM stopped'
        with self.assertRaisesRegex(ValueError, refusal):
            native_probe.prepare('neoforge-1_21_1', 'native', unavailable_home=True)
        self.assertEqual('Preserve live unavailable fixture',settings.read_text())
        for scope in ('scene','graphics_only','preview_host','production_close','production_failure'):
            with self.subTest(scope=scope),self.assertRaisesRegex(ValueError,'Choose one check'):
                native_probe.prepare('neoforge-1_21_1','native',unavailable_home=True,**{scope:True})
        with self.assertRaisesRegex(ValueError,'requires native mode'):
            native_probe.prepare('neoforge-1_21_1','fresh',unavailable_home=True)

    def test_unavailable_home_requires_actual_failure_and_retained_source(self):
        paint=dict(phase='unopened-home',samples=8,otherResourceContentLookupsInCallback=0,
                   providerEntriesInCallback=0,resourceContentLookupsInCallback=0,
                   nativeMenuBackgroundLookupsInCallback=0,resourceLookupStacks=[])
        value=dict(initialLifecycle='UNAVAILABLE',finalLifecycle='UNAVAILABLE',startupSettingsReads=1,
                   initialIssueCodes=['settings.format'],settingsReadsDuringHome=0,catalogueDiscoveriesDuringHome=0,
                   providerEntriesDuringHome=0,openedDocuments=0,availableDocuments=0,
                   sameInvalidFileAndIdentity=True,closedCleanly=True,cachedUnavailableReason='Settings unavailable',
                   nativeButtons=['Settings','Profiles','Done'],paint=paint)
        native_probe.require_unavailable_home(dict(unavailableHome=value))
        for key,replacement in [('initialLifecycle','READY'),('finalLifecycle','READY'),
                                ('startupSettingsReads',0),('initialIssueCodes',[]),('settingsReadsDuringHome',1),
                                ('catalogueDiscoveriesDuringHome',1),('providerEntriesDuringHome',1),
                                ('openedDocuments',1),('availableDocuments',1),('sameInvalidFileAndIdentity',False),
                                ('closedCleanly',False),('cachedUnavailableReason',''),('nativeButtons',['Done'])]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Unavailable Home'):
                native_probe.require_unavailable_home(dict(unavailableHome={**value,key:replacement}))
        for key,replacement in [('samples',0),('otherResourceContentLookupsInCallback',1),
                                ('otherResourceContentLookupsInCallback',False),
                                ('providerEntriesInCallback',1),('providerEntriesInCallback',False),
                                ('resourceContentLookupsInCallback',1)]:
            with self.subTest(paint=key),self.assertRaisesRegex(RuntimeError,'Unavailable Home'):
                native_probe.require_unavailable_home(dict(unavailableHome={**value,'paint':{**paint,key:replacement}}))

    def test_fresh_captions_require_native_cycle_and_canonical_review(self):
        modes = ['AUTO', 'OFF', 'AUTO']
        labels = dict(AUTO='Auto', OFF='Off')
        value = dict(freshKeyboardCyclePreservesSource=True, reviewFreshCanonical='AUTO',
                     reviewFreshCaption='Auto', freshChoiceCaptions=[
                         dict(canonical=mode,caption=labels[mode],narration='Fresh Objects: '+labels[mode])
                         for mode in modes])
        native_probe.require_fresh_captions(dict(nativeWidgets=value))
        for key,replacement in [('freshKeyboardCyclePreservesSource',False),
                                ('reviewFreshCanonical','ON'),('reviewFreshCaption','AUTO')]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Fresh Objects'):
                native_probe.require_fresh_captions(dict(nativeWidgets={**value,key:replacement}))
        for key,replacement in [('canonical','ON'),('caption','AUTO'),('narration','raw ON')]:
            bad = copy.deepcopy(value)
            bad['freshChoiceCaptions'][0][key] = replacement
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Fresh Objects'):
                native_probe.require_fresh_captions(dict(nativeWidgets=bad))
        with self.assertRaisesRegex(RuntimeError,'Fresh Objects'):
            native_probe.require_fresh_captions(dict(nativeWidgets={**value,'freshChoiceCaptions':[]}))

    def test_production_failure_is_explicit_and_keeps_saved_defaults(self):
        with self.assertRaisesRegex(ValueError, 'requires a local tint profile'):
            native_probe.prepare('neoforge-1_21_1','native',production_failure=True)
        profile = self.root / 'tint-profile'
        profile.mkdir()
        (profile / 'profile.json').write_text('{"format":1,"title":"Tinted preview fixture"}')
        local, _, _ = native_probe.prepare('neoforge-1_21_1','native',local_profile=profile,
                                          production_failure=True,expected_private_sprites=0)
        self.assertTrue((local / '.lootr-styled-production-failure').is_file())
        settings = json.loads((local / 'config/lootr_styled/settings.json').read_text())
        self.assertEqual('lootr_styled:default',settings['models'])
        self.assertEqual('lootr_styled:default',settings['artwork'])
        with self.assertRaisesRegex(ValueError,'Choose one'):
            native_probe.prepare('neoforge-1_21_1','native',local_profile=profile,
                                 production_failure=True,production_chooser=True)
        native_probe.prepare('neoforge-1_21_1','native',local_profile=profile)
        self.assertFalse((local / '.lootr-styled-production-failure').exists())

    def test_production_failure_requires_specific_cause_and_explicit_recovery(self):
        value = dict(specificDomainRefusal=True,failedPreparationLeavesNoGraphic=True,
                     readableFailureCause=True,failedDraftRetained=True,
                     explicitRecoveryDrawAndRelease=True,sourceFileAndGenerationUnchanged=True,
                     closedCleanly=True,failureState='REFUSED',
                     failureCodes=['lootr_styled.preview.tint_unavailable'],requests=2,
                     expectedFailureMessage='Unresolved tint; choose another model.',
                     failureFeedback='Preview refused. Unresolved tint; choose another model.',
                     nativeBytes=0,nativeResources=0,sceneBytes=0,sceneResources=0)
        native_probe.require_production_failure({'productionFailure':value})
        for key,replacement in [('failureState','READY'),('failureCodes',['preview.prepare_failed']),
                                ('requests',1),('nativeBytes',1),('sceneResources',1),
                                ('failureFeedback','Preview request refused'),('expectedFailureMessage',''),
                                ('readableFailureCause',False),('failedDraftRetained',False),
                                ('explicitRecoveryDrawAndRelease',False)]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production preview failure'):
                native_probe.require_production_failure({'productionFailure':{**value,key:replacement}})

    def test_local_and_standard_fixture_inputs_stay_isolated(self):
        profile = self.root / 'private-profile'
        profile.mkdir()
        (profile / 'profile.json').write_text('{"format":1,"title":"Fixture"}')
        local, _, _ = native_probe.prepare('neoforge-1_21_1', 'native', local_profile=profile,
                                          production_chooser=True, expected_private_sprites=0)
        self.assertNotEqual(local, self.fixture)
        marker = local / '.lootr-styled-local-profile'
        copied = local / 'config/lootr_styled/fixture'
        self.assertTrue(marker.is_file())
        self.assertTrue(copied.is_dir())
        settings = json.loads((local / 'config/lootr_styled/settings.json').read_text())
        self.assertEqual('lootr_styled:default', settings['models'])
        self.assertEqual('lootr_styled:default', settings['artwork'])
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertTrue(marker.is_file())
        self.assertTrue(copied.is_dir())
        self.assertFalse((self.fixture / '.lootr-styled-local-profile').exists())
        self.assertTrue((profile / 'profile.json').is_file())

    def test_production_input_scope_is_exclusive_and_cleared(self):
        marker = self.fixture / '.lootr-styled-production-input'
        native_probe.prepare('neoforge-1_21_1', 'native', production_input=True)
        self.assertTrue(marker.is_file())
        with self.assertRaisesRegex(ValueError, 'Choose one'):
            native_probe.prepare('neoforge-1_21_1', 'native', production_input=True, production_effects=True)
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_production_input_requires_complete_retained_native_state(self):
        draft = dict(enabled='false', models='bad id', artwork='lootr_styled:default', freshObjects='AUTO')
        baseline = {**draft, 'enabled': 'true', 'models': 'lootr_styled:default'}
        def state(phase, window, gui):
            return dict(phase=phase, window=window, gui=gui, draft=draft, canSubmit=False,
                        text='bad id', caret=3, selection='ad', modelFocus=True)
        states = [state('invalid', '854x480', '854x480'), state('narrow', '320x240', '320x240'),
                  state('returned', '854x480', '854x480')]
        value = dict(invalidInputReflowKeepsWholeDraft=True, invalidInputReflowKeepsCaretSelectionFocus=True,
                     repairRestoresOriginalValuesWithoutSaving=True, settingsUnchanged=True,
                     resourceGenerationUnchanged=True, sameOwnerUntilClose=True, closedCleanly=True,
                     invalidWholeDraft=draft, baselineWholeDraft=baseline, restoredWholeDraft=baseline,
                     states=states, editToInvalidGuardNanos=1000)
        native_probe.require_production_input({'productionInput': value})
        for bad in [[], [None]*3, [states[0], {**states[1], 'caret': 6}, states[2]],
                    [states[0], {**states[1], 'modelFocus': False}, states[2]],
                    [states[0], states[1], {**states[2], 'draft': {**draft, 'enabled': 'true'}}]]:
            with self.subTest(states=bad), self.assertRaisesRegex(RuntimeError, 'Production input'):
                native_probe.require_production_input({'productionInput': {**value, 'states': bad}})
        with self.assertRaisesRegex(RuntimeError, 'Production input'):
            native_probe.require_production_input({'productionInput': {**value, 'closedCleanly': False}})

    def test_production_effects_does_not_require_other_journeys_captures(self):
        produced = (
            'production-effects-failed', 'production-effects-retried',
            'production-effects-failed-technical', 'production-effects-failed-hidden',
            'production-effects-retried-technical', 'production-effects-resources',
            'production-effects-cancel-pending', 'production-effects-cancelled',
            'production-effects-cancelled-details',
        )
        for name in produced:
            (self.fixture / (name + '.png')).write_bytes(b'completed effects capture')
        native_probe.require_effect_captures(self.fixture)
        # Preview captures remain part of fixture reset even though this journey does not emit them.
        for name in ('semantic-artwork', 'semantic-header-profiles'):
            self.assertIn(name, native_probe.CAPTURES)

    def test_production_effects_requires_each_capture_to_complete(self):
        # File presence is a completion gate, not image-content or rendering certification.
        for name in native_probe.EFFECT_CAPTURES:
            (self.fixture / (name + '.png')).write_bytes(b'completed fixture capture')
        native_probe.require_effect_captures(self.fixture)
        for name in native_probe.EFFECT_CAPTURES:
            path = self.fixture / (name + '.png')
            path.unlink()
            with self.subTest(name=name), self.assertRaisesRegex(RuntimeError, 'capture'):
                native_probe.require_effect_captures(self.fixture)
            path.write_bytes(b'')
            with self.subTest(name=name, empty=True), self.assertRaisesRegex(RuntimeError, 'capture'):
                native_probe.require_effect_captures(self.fixture)
            path.write_bytes(b'completed fixture capture')

    def test_production_effects_requires_persistence_then_a_distinct_no_write_retry(self):
        failed = dict(hasPersistenceReceipt=True, persistence='SAVED', application='FAILED',
                      code='NATIVE_FAILURE', savedRevision='saved', sourceRevision='saved', handle='first',
                      operation='lootr_styled:save_reload')
        retry = dict(hasPersistenceReceipt=False, application='APPLIED', sourceRevision='saved',
                     generation='new', handle='second', operation='lootr_styled:retry',
                     technicalDetails=True, detailCount=12, matchesCurrentResourceTrace=True)
        inspection = dict(hasPersistenceReceipt=False, sourceRevision='saved', generation='new',
                          operation='lootr_styled:details', technicalDetails=False, detailCount=12,
                          matchesCurrentResourceTrace=True)
        value = dict(saveOnlyDoesNotReload=True, confirmedSaveSurvivesFailedReload=True,
                     retryUsesSavedRevisionWithoutPersistence=True, retryPreservesSavedFileIdentity=True,
                     originalSavedValuesRestored=True, sameOwnerAndRoot=True, closedCleanly=True,
                     allFinalLedgersZero=True,
                     failedDisclosurePreservesHandleFileAndEffects=True,
                     retryDisclosurePreservesHandleFileAndEffects=True,
                     routineTraceTechnical=True, resourceInspectionKeepsTraceVisible=True,
                     injectedFailures=1, failedSaveReload=failed, retryReload=retry,
                     resourceInspection=inspection)
        value['cancellation'] = self.cancellation_facts()
        native_probe.require_production_effects({'productionEffects': value})
        for key, bad in [('saveOnlyDoesNotReload', False), ('injectedFailures', True),
                         ('allFinalLedgersZero', False),
                         ('originalSavedValuesRestored', False),
                         ('failedDisclosurePreservesHandleFileAndEffects', False),
                         ('retryDisclosurePreservesHandleFileAndEffects', False),
                         ('routineTraceTechnical', False), ('resourceInspectionKeepsTraceVisible', False),
                         ('failedSaveReload', []),
                         ('failedSaveReload', {**failed, 'persistence': 'UNKNOWN'}),
                         ('retryReload', {**retry, 'sourceRevision': 'different'}),
                         ('retryReload', {**retry, 'hasPersistenceReceipt': True}),
                         ('retryReload', {**retry, 'handle': 'first'}),
                         ('retryReload', {**retry, 'operation': 'lootr_styled:save_reload'})]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production effects'):
                native_probe.require_production_effects({'productionEffects': {**value, key: bad}})
        for bad in [None, [], {**inspection, 'technicalDetails': True},
                    {**inspection, 'matchesCurrentResourceTrace': False},
                    {**inspection, 'detailCount': True},
                    {**inspection, 'hasPersistenceReceipt': True},
                    {**inspection, 'generation': 'other'}]:
            with self.subTest(inspection=bad), self.assertRaisesRegex(RuntimeError, 'Production effects'):
                native_probe.require_production_effects({'productionEffects': {**value, 'resourceInspection': bad}})

    @staticmethod
    def cancellation_facts():
        cancelled = dict(operation='lootr_styled:save_reload', hasPersistenceReceipt=True,
                         persistence='SAVED', application='UNKNOWN', code='CANCELLED',
                         savedRevision='cancel-save', sourceRevision='cancel-save', handle='cancel')
        retry = dict(operation='lootr_styled:retry', hasPersistenceReceipt=False, application='APPLIED',
                     sourceRevision='cancel-save', handle='retry', generation='confirmed')
        restored = dict(operation='lootr_styled:save_reload', hasPersistenceReceipt=True, persistence='SAVED', application='APPLIED',
                        savedRevision='original', sourceRevision='original', generation='restored')
        return dict(requestRetainsPendingWork=True, escapeReturnsWithoutCancellingOwner=True,
                    pendingWorkPreventsWorkspaceClose=True, confirmedSaveAndUnknownApplication=True,
                    cancellationRequested=True, terminalPendingNoticeCleared=True, pendingReloadActionsBlocked=True, retryPreservesSavedFileIdentity=True,
                    originalSavedValuesRestored=True, nativeReloads=3,
                    pendingCloseNarration='Wait for pending operations before closing.',
                    terminalNarration='Settings saved; reload outcome unknown',
                    publishedGenerationAfterCancellation='unconfirmed', cancelledSaveReload=cancelled,
                    retryAfterCancellation=retry, restoredSaveReload=restored,
                    detailsRetainSameOutcome=True, captureFrames=[
                        dict(name=name, expectedRootDrawn=True,
                             expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                             baselineRootDraw=10, requestedRootDraw=14, requestedLoop=20, completedLoop=21)
                        for name in ('production-effects-cancel-pending', 'production-effects-cancelled',
                                     'production-effects-cancelled-details')])

    def test_production_preparation_requires_entered_work_real_reload_and_explicit_recovery(self):
        rows = [dict(case=name, operation='actual-' + name, workerThread='actual-worker',
                     workerEntered=True, heldWithoutObsoleteDraw=True, workerExited=True,
                     terminalState='CANCELLED', terminalBeforeWorkerExit=False,
                     explicitRecoveryDrawn=True, recoveryReleased=True)
                for name in ('cancel', 'reload', 'hidden-return', 'close')]
        rows[0]['nativeCancellationRequested'] = True
        rows[1].update(generationBefore='old', generationAfter='new', recoveryGeneration='new')
        rows[2]['returnDoesNotPrepare'] = True
        value = dict(settingsUnchanged=True, savedFileIdentityUnchanged=True,
                     draftRetainedUntilClose=True, closedWorkflowDiscardsLateResult=True, localProfileFilesUnchanged=True, resourceGenerationPreservedOutsideReload=True,
                     actualResourceReloads=1, requests=7, nativeBytes=0, sceneBytes=0, cases=rows)
        native_probe.require_production_preparation(dict(productionPreparation=value))
        for key, bad in [('requests', True), ('requests', 8), ('actualResourceReloads', True), ('actualResourceReloads', 0), ('nativeBytes', False),
                         ('sceneBytes', 1), ('settingsUnchanged', False), ('localProfileFilesUnchanged', False), ('resourceGenerationPreservedOutsideReload', False), ('cases', rows[:-1])]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production preparation'):
                native_probe.require_production_preparation(dict(productionPreparation={**value, key: bad}))
        for index, key, bad in [(0, 'nativeCancellationRequested', False), (0, 'terminalBeforeWorkerExit', True),
                                (0, 'workerEntered', False), (1, 'generationAfter', 'old'),
                                (1, 'recoveryGeneration', 'old'), (2, 'returnDoesNotPrepare', False),
                                (2, 'explicitRecoveryDrawn', False), (3, 'terminalState', 'READY'),
                                (3, 'workerThread', ''), (3, 'operation', ''), (2, 'recoveryReleased', False)]:
            changed = copy.deepcopy(value)
            changed['cases'][index][key] = bad
            with self.subTest(index=index, key=key), self.assertRaisesRegex(RuntimeError, 'Production preparation'):
                native_probe.require_production_preparation(dict(productionPreparation=changed))

    def test_production_preparation_is_explicit_and_cleared_by_ordinary_prepare(self):
        native_probe.prepare('neoforge-1_21_1', 'native', production_preparation=True)
        marker = self.fixture / '.lootr-styled-production-preparation'
        self.assertTrue(marker.is_file())
        with self.assertRaisesRegex(ValueError, 'Choose one check'):
            native_probe.prepare('neoforge-1_21_1', 'native', production_preparation=True, production_viewport=True)
        native_probe.prepare('neoforge-1_21_1', 'native')
        self.assertFalse(marker.exists())

    def test_capture_frames_requires_actual_root_draws_and_completion_order(self):
        rows = self.cancellation_facts()['captureFrames']
        native_probe.require_capture_frames(rows)
        for key, bad in [('expectedRootDrawn', False), ('expectedScreen', 'OtherScreen'),
                         ('baselineRootDraw', True), ('requestedRootDraw', 13),
                         ('requestedLoop', 12), ('completedLoop', 19), ('name', 'wrong')]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Capture'):
                native_probe.require_capture_frames([{**rows[0], key: bad}, *rows[1:]])
        for bad in (None, [], rows[:-1], [rows[0], rows[0], rows[2]]):
            with self.subTest(rows=bad), self.assertRaisesRegex(RuntimeError, 'Capture'):
                native_probe.require_capture_frames(bad)

    def test_production_cancellation_requires_saved_receipt_uncertainty_and_real_retry(self):
        value = self.cancellation_facts()
        native_probe.require_production_cancellation(value)
        for key in ('requestRetainsPendingWork', 'escapeReturnsWithoutCancellingOwner',
                    'pendingWorkPreventsWorkspaceClose', 'confirmedSaveAndUnknownApplication',
                    'cancellationRequested', 'terminalPendingNoticeCleared', 'pendingReloadActionsBlocked', 'retryPreservesSavedFileIdentity', 'originalSavedValuesRestored'):
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production cancellation'):
                native_probe.require_production_cancellation({**value, key: False})
        for key, bad in [('nativeReloads', True), ('nativeReloads', 2), ('pendingCloseNarration', ''),
                         ('terminalNarration', 'Wait for pending operations. Settings saved; reload outcome unknown'),
                         ('terminalNarration', ''),
                         ('terminalNarration', 'Saved; reload not confirmed'),
                         ('cancelledSaveReload', {**value['cancelledSaveReload'], 'hasPersistenceReceipt': False}),
                         ('cancelledSaveReload', {**value['cancelledSaveReload'], 'application': 'APPLIED'}),
                         ('cancelledSaveReload', {**value['cancelledSaveReload'], 'savedRevision': 'other'}),
                         ('retryAfterCancellation', {**value['retryAfterCancellation'], 'hasPersistenceReceipt': True}),
                         ('retryAfterCancellation', {**value['retryAfterCancellation'], 'handle': 'cancel'}),
                         ('retryAfterCancellation', {**value['retryAfterCancellation'], 'generation': 'unconfirmed'}),
                         ('restoredSaveReload', {**value['restoredSaveReload'], 'application': 'UNKNOWN'})]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production cancellation'):
                native_probe.require_production_cancellation({**value, key: bad})

    def test_production_close_requires_both_releases_and_unsaved_choice_recovery(self):
        release = dict(released=True, outstandingUses=0, releaseFailed=False, nativeBytes=0, sceneBytes=0)
        value = dict(sameRootDecision=True, reviewChooserKeepsProfilesContext=True,
                     closeReviewCapturesSameDraft=True, reviewReturnRetainsOwner=True,
                     keepEditingRetainsDraft=True, noAutomaticPreparation=True,
                     discardClosesOwner=True, freshOwnerUsesSavedChoice=True, settingsUnchanged=True,
                     resourceGenerationUnchanged=True, explicitPreparations=2,
                     releasedNativeBytes=0, releasedSceneBytes=0, releases=[release, release])
        native_probe.require_production_close({'productionClose': value})
        for key, bad in [('sameRootDecision', False), ('freshOwnerUsesSavedChoice', False),
                         ('reviewChooserKeepsProfilesContext', False), ('closeReviewCapturesSameDraft', False),
                         ('reviewReturnRetainsOwner', False),
                         ('releasedNativeBytes', 1), ('explicitPreparations', 3),
                         ('releases', [release]), ('releases', [release, {**release, 'releaseFailed': True}])]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production close'):
                native_probe.require_production_close({'productionClose': {**value, key: bad}})

    def test_production_shutdown_cannot_replace_another_selected_scope(self):
        for scope in ('scene', 'graphics_only', 'preview_host'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', production_shutdown=True, **{scope: True})
        self.assertEqual('Preserve running client input', self.settings.read_text())

    def test_production_viewport_cannot_replace_another_selected_scope(self):
        for scope in ('scene', 'graphics_only', 'preview_host', 'production_shutdown'):
            with self.subTest(scope=scope), self.assertRaisesRegex(ValueError, 'Choose one check'):
                native_probe.prepare('neoforge-1_21_1', 'native', production_viewport=True, **{scope: True})
        self.assertEqual('Preserve running client input', self.settings.read_text())

    def test_conflicting_graphics_and_world_scopes_preserve_existing_evidence(self):
        with self.assertRaisesRegex(ValueError, 'Choose one check'):
            native_probe.prepare('neoforge-1_21_1', 'native', scene=True, graphics_only=True)
        self.assertEqual('Preserve running client input', self.settings.read_text())

    def test_preview_host_cannot_be_selected_with_another_graphics_scope(self):
        with self.assertRaisesRegex(ValueError, 'Choose one check'):
            native_probe.prepare('neoforge-1_21_1', 'native', preview_host=True, graphics_only=True)
        self.assertEqual('Preserve running client input', self.settings.read_text())

    def test_graphics_only_success_cannot_substitute_for_an_ordinary_ui_check(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps({
            'passed': True, 'artifactSha256': native_probe.digest(product),
            'snapshots': [{}, {}], 'isolatedGraphic': {},
        }))
        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.return_value = 0
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run']):
                    with self.assertRaisesRegex(RuntimeError, 'Client did not pass'):
                        native_probe.main()

    def test_preview_host_success_before_shutdown_is_not_a_shutdown_result(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps({
            'passed': True, 'artifactSha256': native_probe.digest(product),
            'runtimeArtifacts': self.runtime_artifact_facts(), 'libraryInputSha256': 'fixture', 'snapshots': [{}, {}], 'sharedGraphicHost': {},
        }))
        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.return_value = 0
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run', '--preview-host']):
                    with self.assertRaisesRegex(RuntimeError, 'Renderer shutdown'):
                        native_probe.main()

    def test_ordinary_ui_success_cannot_substitute_for_production_shutdown(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps({
            'passed': True, 'artifactSha256': native_probe.digest(product),
            'runtimeArtifacts': self.runtime_artifact_facts(), 'libraryInputSha256': 'fixture', 'snapshots': [{}, {}],
        }))
        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.return_value = 0
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run', '--production-shutdown']):
                    with self.assertRaisesRegex(RuntimeError, 'Renderer shutdown'):
                        native_probe.main()

    def test_production_discard_requires_actual_use_retirement_and_fresh_owner(self):
        value = dict(releaseCompleted=True, released=True, oldOwnerClosed=True,
                     workflowRetained=True, settingsUnchanged=True, freshOwner=True,
                     outstandingUses=0, nativeBytes=0, sceneBytes=0,
                     pendingUsesAtDiscard=1, nativeBytesAtDiscard=64, sceneBytesAtDiscard=64)
        native_probe.require_production_discard({'rendererShutdown': {'productionDiscard': value}})
        for key, bad in [('freshOwner', False), ('oldOwnerClosed', False), ('settingsUnchanged', False),
                         ('nativeBytes', 1), ('sceneBytes', 1), ('outstandingUses', 1),
                         ('pendingUsesAtDiscard', 0), ('releaseCompleted', False)]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production discard'):
                native_probe.require_production_discard({'rendererShutdown': {'productionDiscard': {**value, key: bad}}})

    def test_production_viewport_requires_complete_controls_and_release(self):
        value = dict(cameraControlsReuseGraphic=True, realWindowReflowRetainsSceneAndInput=True,
                     settingsUnchanged=True, resourceGenerationUnchanged=True, releaseCompleted=True,
                     releasedNativeBytes=0, releasedSceneBytes=0,
                     frames=[{'phase': phase} for phase in ('prepared', 'rotated', 'zoomed', 'reset', 'narrow', 'returned')])
        native_probe.require_production_viewport({'productionViewport': value})
        for key, bad in [('releaseCompleted', False), ('releasedNativeBytes', 1),
                         ('resourceGenerationUnchanged', False), ('frames', []),
                         ('cameraControlsReuseGraphic', False)]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Production camera/window'):
                native_probe.require_production_viewport({'productionViewport': {**value, key: bad}})

    def test_production_cost_requires_real_callbacks_and_every_released_cycle(self):
        phases=['accepted-extreme-id','ordinary-id-restoration','profile-search','preview-cycle-1',
                'returned-profile-1','preview-cycle-2','returned-profile-2','preview-cycle-3',
                'returned-profile-3','preview-cycle-4']
        value=dict(acceptedInputCharacters=256,explicitPreparations=4,noImplicitPreparationDuringInputSearch=True,
                   noAutomaticPreparationOnReturn=True,noUnexplainedTrackedRetention=True,retirementAfterEveryCycle=True,
                   sameOwnerDraftAndSource=True,nativeExtremeInputCallNanos=1,nativeOrdinaryInputCallNanos=2,
                   nativeQueryInputCallNanos=3,nativeSearchActionCallNanos=4,searchToFilteredChoiceObservedNanos=10,
                   nativeBudgetBytes=1000,outputBudgetBytes=1000,resourceBudget=10,prepareToFirstDrawObservedNanos=[1,2,3,4],
                   cycles=[dict(cycle=i,providerEntries=i,released=True,outstandingUses=0,releasedNativeBytes=0,
                                releasedSceneBytes=0,releasedNativeResources=0,releasedSceneResources=0,
                                nativePeakBytes=128,scenePeakBytes=64,nativePeakResources=3,scenePeakResources=2,
                                drawWidth=220,drawHeight=160) for i in range(1,5)],
                   uiCallbacks=[dict(phase=p,samples=8,callbackWallMinNanos=1,callbackWallMedianNanos=2,
                                     callbackWallP95Nanos=3,callbackWallMaxNanos=4,
                                     providerEntriesInCallback=0,resourceManagerCallsInCallback=0,packMetadataReadsInCallback=0,resourceContentLookupsInCallback=0) for p in phases])
        native_probe.require_production_cost({'productionViewport':{'cost':value}})
        for location,key,bad in [('cycles','releasedNativeBytes',1),('cycles','releasedSceneResources',1),
                                 ('cycles','providerEntries',8),('cycles','nativePeakBytes',1001),
                                 ('uiCallbacks','providerEntriesInCallback',1),('uiCallbacks','resourceContentLookupsInCallback',1),
                                 ('uiCallbacks','samples',0),('uiCallbacks','callbackWallMedianNanos',10)]:
            altered=copy.deepcopy(value);altered[location][0][key]=bad
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production costs'):
                native_probe.require_production_cost({'productionViewport':{'cost':altered}})
        for key,bad in [('acceptedInputCharacters',255),('cycles',[]),('prepareToFirstDrawObservedNanos',[]),
                        ('nativeExtremeInputCallNanos','guessed'),('noAutomaticPreparationOnReturn',False)]:
            with self.subTest(key=key),self.assertRaisesRegex(RuntimeError,'Production costs'):
                native_probe.require_production_cost({'productionViewport':{'cost':{**value,key:bad}}})

    def test_preview_shutdown_receipt_is_read_after_the_process_exits(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        released = {'passed': True, 'releaseCompleted': True, 'released': True,
                    'outstandingUses': 0, 'nativeBytes': 0, 'nativeResources': 0,
                    'sceneBytes': 0, 'sceneResources': 0, 'workflowClosed': True, 'editorClosed': True}
        receipt = {'passed': True, 'artifactSha256': native_probe.digest(product),
                   'libraryInputSha256': 'fixture', 'rendererReturned': True, 'settingsUnchanged': True,
                   'workflowOpenAtStop': True, 'editorOpenAtStop': True, 'pendingUsesAtStop': 1, 'nativeBytesAtStop': 64,
                   'sceneBytesAtStop': 64, 'atRendererReturn': {**released, 'boundary': 'Minecraft.close'},
                   'afterShutdown': released}
        report = {'runtimeArtifacts': self.runtime_artifact_facts(), 'passed': True, 'artifactSha256': native_probe.digest(product),
                  'libraryInputSha256': 'fixture', 'snapshots': [{}, {}], 'sharedGraphicHost': {},
                  'rendererShutdown': receipt, 'previewCombinations': self._combinations(),
                  'previewAuthority': self._authority(), 'previewCleanupFailure': self._cleanup_failure()}
        report.update(self._cleanup_modes())
        report['previewReviewRequired'] = self._review()
        report['previewSelectionStates'] = self._selection_states()

        def publish_after_wait(**_):
            (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps(report))
            (self.fixture / 'lootr-styled-shutdown-report.json').write_text(json.dumps(receipt))
            (self.fixture / 'lootr-styled-combinations-report.json').write_text(json.dumps(report['previewCombinations']))
            (self.fixture / 'lootr-styled-selection-states-report.json').write_text(json.dumps(report['previewSelectionStates']))
            return 0

        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.side_effect = publish_after_wait
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run', '--preview-host']):
                    with contextlib.redirect_stdout(io.StringIO()) as stdout:
                        native_probe.main()
                    self.assertEqual('preview-host', json.loads(stdout.getvalue())['scope'])

        for key, value in [('artifactSha256', 'old'), ('libraryInputSha256', 'old'),
                           ('rendererReturned', False), ('settingsUnchanged', False),
                           ('pendingUsesAtStop', 0), ('workflowOpenAtStop', False), ('editorOpenAtStop', False)]:
            with self.subTest(key=key):
                bad = copy.deepcopy(receipt)
                bad[key] = value
                self._refuse_shutdown(report, bad, product)
        for section in ('atRendererReturn', 'afterShutdown'):
            with self.subTest(section=section):
                bad = copy.deepcopy(receipt)
                bad[section]['releaseCompleted'] = False
                self._refuse_shutdown(report, bad, product)
        bad = copy.deepcopy(receipt)
        bad['afterShutdown']['workflowClosed'] = False
        self._refuse_shutdown(report, bad, product)

    def _combinations(self):
        ids = ('lootr_styled:default', 'lootr_styled:vanilla')
        return {'complete': True, 'failures': 0, 'settingsUnchanged': True,
                'rows': [{'models': m, 'artwork': a, 'container': c, 'looted': l, 'open': o,
                          'state': 'READY', 'drawn': True, 'retired': True, 'prepared': {'aoTriangles': 0}}
                         for m in ids for a in ids
                         for c in ('CHEST', 'TRAPPED_CHEST', 'BARREL') for l in (False, True)
                         for o in ((False, True) if c == 'BARREL' else (False,))]}

    def _authority(self):
        result = dict.fromkeys(('actualWriteDenied', 'readOnlyDomainDraw', 'permissionLossRetiresReadyLease',
                                'revokedReadRequestRefused', 'permissionLossWaitsForEnteredWork',
                                'revokedEnteredOutputDiscarded', 'retiredEditorExecutorCannotBlockGpuRelease',
                                'testAndRuntimeSettingsUnchanged', 'oldExecutorActuallyRejects'), True)
        return {**result, 'pendingUsesAtEditorRetirement': 1, 'unexpectedStoppedExecutorSubmissions': 0,
                'preparations': 3, 'revokedTerminal': 'CANCELLED'}

    def _cleanup_failure(self):
        return {'actualInjectedCause': True, 'releaseAttempted': True,
                'releaseCompleted': False, 'released': False, 'injected': 1,
                'outstandingUses': 0, 'pendingUsesAtClose': 1, 'nativeBytes': 0,
                'sceneBytes': 1024, 'hostFailureCount': 1, 'hostHasCause': True,
                'viewCodes': ['preview.release_failed'], 'settingsUnchanged': True}

    def test_deferred_cleanup_gate_needs_real_failure_visible_to_host_without_false_release(self):
        good = self._cleanup_failure()
        native_probe.require_preview_cleanup_failure({'previewCleanupFailure': good})
        for key, value in [('actualInjectedCause', False), ('releaseCompleted', True),
                           ('released', True), ('pendingUsesAtClose', 0), ('nativeBytes', 1),
                           ('sceneBytes', 0), ('hostFailureCount', 0), ('hostHasCause', False),
                           ('viewCodes', []), ('settingsUnchanged', False)]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Deferred preview cleanup'):
                native_probe.require_preview_cleanup_failure({'previewCleanupFailure': {**good, key: value}})
        with self.assertRaisesRegex(RuntimeError, 'Deferred preview cleanup'):
            native_probe.require_preview_cleanup_failure({})

    def _cleanup_modes(self):
        return {'previewCleanupSynchronous': {**self._cleanup_failure(), 'pendingUsesAtClose': 0,
                                             'completedDuringClose': True, 'viewState': 'CLOSED'},
                'previewCleanupReplacement': {**self._cleanup_failure(), 'viewState': 'READY',
                                             'nativeBytes': 1024, 'finalNativeBytes': 0,
                                             'finalSceneBytes': 1024, 'finalHostFailureCount': 1,
                                             'newerReady': True, 'newerCauseAbsent': True,
                                             'newerDisplayed': True, 'replacementReleased': True}}

    def _review(self):
        return {**dict.fromkeys(('writeActuallyAllowed', 'reviewBlocksSubmission', 'dirtyPreviewDraw',
                                'reviewGuardAndDraftPreserved', 'testAndRuntimeSettingsUnchanged'), True),
                'preparations': 1}

    def _selection_states(self):
        return {'complete': True, 'failures': 0, 'settingsUnchanged': True,
                'rows': [{'selectionCase': i, 'enabled': i >= 2, 'container': c, 'looted': l, 'open': o,
                          'prepared': {'visualFingerprint': 'a' * 64, 'expectedVisualFingerprint': 'a' * 64, 'visualComparison':
                                       'Disabled reference captured' if i == 0 else
                                       'Disabled reference matched' if i == 1 else 'Built-in reference matched'},
                          'state': 'READY', 'drawn': True, 'retired': True}
                         for i in range(6) for c in ('CHEST', 'TRAPPED_CHEST', 'BARREL') for l in (False, True)
                         for o in ((False, True) if c == 'BARREL' else (False,))]}

    def test_selection_state_gate_needs_complete_matching_draw_and_retirement_evidence(self):
        good = self._selection_states()
        side = self.fixture / 'lootr-styled-selection-states-report.json'
        side.write_text(json.dumps(good))
        native_probe.require_preview_selection_states({'previewSelectionStates': good}, self.fixture)
        cases = []
        for key, value in [('drawn', False), ('retired', False), ('state', 'REFUSED'), ('enabled', True),
                           ('selectionCase', False), ('open', 0)]:
            bad = copy.deepcopy(good)
            bad['rows'][0][key] = value
            cases.append(bad)
        cases.append({**good, 'rows': good['rows'][:-1]})
        bad = copy.deepcopy(good)
        bad['rows'][1]['prepared']['visualComparison'] = 'Unchecked'
        cases.append(bad)
        bad = copy.deepcopy(good)
        bad['rows'][0]['prepared']['visualFingerprint'] = ''
        cases.append(bad)
        bad = copy.deepcopy(good)
        bad['rows'][8]['prepared']['expectedVisualFingerprint'] = 'b' * 64
        cases.append(bad)
        for bad in cases:
            side.write_text(json.dumps(bad))
            with self.assertRaises(RuntimeError):
                native_probe.require_preview_selection_states({'previewSelectionStates': bad}, self.fixture)
        side.write_text(json.dumps({**good, 'settingsUnchanged': False}))
        with self.assertRaises(RuntimeError):
            native_probe.require_preview_selection_states({'previewSelectionStates': good}, self.fixture)

    def test_preview_read_does_not_satisfy_a_required_save_review(self):
        good = self._review()
        native_probe.require_preview_review({'previewReviewRequired': good})
        for key, value in [(k, False) for k in good if k != 'preparations'] + [('preparations', 2)]:
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_preview_review({'previewReviewRequired': {**good, key: value}})
        with self.assertRaises(RuntimeError):
            native_probe.require_preview_review({})

    def test_cleanup_modes_keep_exact_once_and_the_actual_newer_outcome(self):
        good = self._cleanup_modes()
        native_probe.require_preview_cleanup_modes(good)
        for section, key, value in [('previewCleanupSynchronous', 'pendingUsesAtClose', 1),
                                    ('previewCleanupSynchronous', 'completedDuringClose', False),
                                    ('previewCleanupSynchronous', 'hostFailureCount', 2),
                                    ('previewCleanupSynchronous', 'viewState', 'FAILED'),
                                    ('previewCleanupReplacement', 'newerCauseAbsent', False),
                                    ('previewCleanupReplacement', 'newerDisplayed', False),
                                    ('previewCleanupReplacement', 'replacementReleased', False),
                                    ('previewCleanupReplacement', 'finalNativeBytes', 1024),
                                    ('previewCleanupReplacement', 'finalHostFailureCount', 2),
                                    ('previewCleanupReplacement', 'nativeBytes', 0),
                                    ('previewCleanupReplacement', 'viewState', 'FAILED')]:
            bad = copy.deepcopy(good)
            bad[section][key] = value
            with self.subTest(section=section, key=key), self.assertRaises(RuntimeError):
                native_probe.require_preview_cleanup_modes(bad)
        with self.assertRaises(RuntimeError):
            native_probe.require_preview_cleanup_modes({})

    def test_authority_witness_needs_revocation_and_real_outstanding_use_without_owner_resurrection(self):
        good = self._authority()
        native_probe.require_preview_authority({'previewAuthority': good})
        for key, value in [(k, False) for k, v in good.items() if type(v) is bool] + [
                ('pendingUsesAtEditorRetirement', 0), ('unexpectedStoppedExecutorSubmissions', 1),
                ('preparations', 4), ('revokedTerminal', 'READY')]:
            with self.subTest(key=key), self.assertRaisesRegex(RuntimeError, 'Preview authority'):
                native_probe.require_preview_authority({'previewAuthority': {**good, key: value}})
        with self.assertRaisesRegex(RuntimeError, 'Preview authority'):
            native_probe.require_preview_authority({})

    def test_preview_combinations_require_complete_independent_selections_and_retirement(self):
        original = self._combinations()
        (self.fixture / 'lootr-styled-combinations-report.json').write_text(json.dumps(original))
        native_probe.require_preview_combinations({'previewCombinations': original}, self.fixture)
        for defect in ('missing', 'duplicate', 'not_drawn', 'not_retired', 'world_ao', 'stale'):
            bad = copy.deepcopy(original)
            if defect == 'missing':
                bad['rows'].pop()
            elif defect == 'duplicate':
                bad['rows'][0] = copy.deepcopy(bad['rows'][1])
            elif defect == 'not_drawn':
                bad['rows'][0]['drawn'] = False
            elif defect == 'not_retired':
                bad['rows'][0]['retired'] = False
            elif defect == 'world_ao':
                bad['rows'][0]['prepared']['aoTriangles'] = 12
            if defect != 'stale':
                (self.fixture / 'lootr-styled-combinations-report.json').write_text(json.dumps(bad))
            with self.subTest(defect=defect), self.assertRaisesRegex(RuntimeError, 'Preview combinations'):
                native_probe.require_preview_combinations({'previewCombinations': bad if defect != 'stale' else original}, self.fixture)

    def _refuse_shutdown(self, report, receipt, product):
        report = {**report, 'rendererShutdown': receipt}
        (self.fixture / 'lootr-styled-shutdown-report.json').write_text(json.dumps(receipt))
        with self.assertRaisesRegex(RuntimeError, 'Renderer shutdown'):
            native_probe.require_renderer_shutdown(report, self.fixture, product, 'neoforge-1_21_1')

    def test_invalid_sprite_expectations_preserve_settings_and_previous_evidence(self):
        report = self.fixture / 'lootr-styled-probe-report.json'
        report.write_text('Previous run')
        with self.assertRaisesRegex(ValueError, 'requires a local profile'):
            native_probe.prepare('neoforge-1_21_1', 'native', expected_private_sprites=4)
        self.assertEqual('Preserve running client input', self.settings.read_text())
        self.assertEqual('Previous run', report.read_text())

    def test_out_of_range_sprite_expectations_do_not_create_a_profile_fixture(self):
        profile = self.root / 'source-profile'
        profile.mkdir()
        (profile / 'profile.json').write_text('{"format":1}')
        for count in (-1, 129):
            with self.subTest(count=count):
                with self.assertRaisesRegex(ValueError, 'range 0..128'):
                    native_probe.prepare('neoforge-1_21_1', 'native', local_profile=profile,
                                         expected_private_sprites=count)
                self.assertFalse((self.fixture.parent / 'native-profile').exists())

    def test_valid_sprite_expectation_prepares_the_selected_profile(self):
        profile = self.root / 'source-profile'
        profile.mkdir()
        (profile / 'profile.json').write_text('{"format":1}')
        fixture, _, _ = native_probe.prepare('neoforge-1_21_1', 'native', local_profile=profile,
                                              expected_private_sprites=4)
        self.assertEqual('4', (fixture / '.lootr-styled-expected-private-sprites').read_text())
        self.assertEqual('{"format":1}', (fixture / 'config/lootr_styled/fixture/profile.json').read_text())

    def test_zero_exit_with_a_different_products_success_report_is_refused(self):
        product = self.root / 'build/distributions/lootr-styled-1.21.1-neoforge-fixture.jar'
        (self.fixture / 'lootr-styled-probe-report.json').write_text(json.dumps({
            'passed': True, 'artifactSha256': 'previous product', 'snapshots': [{}, {}],
        }))
        with patch.object(native_probe, 'prepare', return_value=(self.fixture, product, ['not-run'])):
            with patch.object(native_probe.subprocess, 'Popen') as launch:
                launch.return_value.wait.return_value = 0
                with patch.object(sys, 'argv', ['native_probe.py', '--target', 'neoforge-1_21_1', '--run']):
                    with self.assertRaisesRegex(RuntimeError, 'Client did not pass'):
                        native_probe.main()

    @unittest.skipUnless(os.name == 'posix', 'POSIX fixture link refusal')
    def test_a_linked_profile_directory_is_refused_before_copying_or_rewriting(self):
        profile = self.root / 'source-profile'
        profile.mkdir()
        (profile / 'outside').symlink_to(self.root, target_is_directory=True)
        with self.assertRaisesRegex(ValueError, 'file/byte policy'):
            native_probe.prepare('neoforge-1_21_1', 'native', local_profile=profile)
        self.assertEqual('Preserve running client input', self.settings.read_text())
        self.assertFalse((self.root / 'verification/neoforge-1_21_1/runs/native-profile').exists())

    def test_composed_branches_reject_changed_applied_request_and_invalid_drawable(self):
        import copy
        a = dict(key='current', role='BASELINE', host='READY', visibility='DRAWABLE',
                 kind='LOADED', provider='lootr_styled:applied_preview', request='original-a', resources='generation')
        states = []
        for phase in ('current', 'invalid', 'different', 'restored'):
            b = dict(key='selected', role='CANDIDATE', host='CLOSED', visibility='EQUAL_HIDDEN')
            if phase == 'invalid': b.update(host='REFUSED', visibility='NO_CURRENT_RESULT')
            if phase == 'different': b.update(host='READY', visibility='DRAWABLE', kind='DRAFT', request='original-b', resources='generation')
            states.append(dict(phase=phase, branches=[dict(a), b]))
        frames = [dict(name=name, expectedRootDrawn=True,
                       expectedScreen='design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview',
                       baselineRootDraw=1, requestedRootDraw=5, requestedLoop=10, completedLoop=10)
                  for name in ('composition-current', 'composition-invalid', 'composition-selected', 'composition-restored')]
        value = dict(scope='original-owner-composed-branches13', automaticAppliedA=True,
                     equalCandidateHidden=True, invalidCandidateKeepsAppliedA=True,
                     differentCandidateDrawable=True, repairedEqualityRetiresB=True, sameEditorAndSource=True,
                     allFinalLedgersZero=True, complete=True, duplicateTooltipAbsent=True,
                     plainWheelUnconsumedAndCameraUnchanged=True, appliedRequest='original-a', appliedGeneration='generation',
                     appliedNarration='Applied baseline', candidateNarration='Preview only',
                     peakNativeBytes=1024, peakNativeResources=4, peakInputBytes=512, peakOutputBytes=1024,
                     states=states, frames=frames)
        native_probe.require_composed_branches({'composedBranches': value})
        for phase, branch, key, bad in [(1, 0, 'request', 'replacement-a'), (1, 1, 'host', 'READY'),
                                       (2, 1, 'resources', 'old'), (2, 1, 'kind', 'LOADED'),
                                       (3, 1, 'visibility', 'DRAWABLE')]:
            changed = copy.deepcopy(value); changed['states'][phase]['branches'][branch][key] = bad
            with self.assertRaises(RuntimeError): native_probe.require_composed_branches({'composedBranches': changed})
        for key, bad in [('allFinalLedgersZero', False), ('peakNativeResources', 257),
                         ('appliedNarration', ''), ('frames', frames[:-1]), ('states', [None])]:
            changed = dict(value); changed[key] = bad
            with self.assertRaises(RuntimeError): native_probe.require_composed_branches({'composedBranches': changed})


    @staticmethod
    def responsive_appearance_rows():
        # Authored geometry vectors; native checks validate their own captured bounds separately.
        rows = []
        for name, width, height, ax, ay, by, ah, aw in (
                ('wide', 2800, 1800, 1010, 600, 1014, 324, 1732),
                ('narrow', 720, 1400, 224, 1300, 1640, 252, 446),
                ('returned', 1708, 960, 250, 900, 1195, 195, 1408)):
            row = dict(name=name, width=width, height=height,
                a=dict(x=ax, y=ay, width=aw, height=ah),
                b=dict(x=ax, y=by, width=aw, height=ah),
                models=dict(x=212, y=310, width=160, height=20),
                artwork=dict(x=212, y=710, width=160, height=20),
                sameRequests=True, sameCamera=True, sameWidgets=True, focused=True, caret=3,
                selectorsStacked=True)
            if name == 'wide': row['selectionShare'] = (ax - 212 - 12) / (ax - 212 - 12 + aw)
            rows.append(row)
        return dict(responsiveAppearanceRetained=True, responsiveLayouts=rows)

    def test_responsive_appearance_requires_original_ownership_and_complete_reflow(self):
        value = self.responsive_appearance_rows()
        native_probe.require_responsive_appearance(value)
        for key in ('sameRequests', 'sameCamera', 'sameWidgets', 'focused', 'caret'):
            bad = copy.deepcopy(value); bad['responsiveLayouts'][1][key] = False
            with self.subTest(key=key), self.assertRaises(RuntimeError):
                native_probe.require_responsive_appearance(bad)
        for bad in (dict(value, responsiveAppearanceRetained=False),
                    dict(value, responsiveLayouts=value['responsiveLayouts'][:-1])):
            with self.assertRaises(RuntimeError): native_probe.require_responsive_appearance(bad)

    def test_responsive_appearance_rejects_wrong_height_order_and_column_geometry(self):
        value = self.responsive_appearance_rows()
        for index, target, key, changed in (
                (0, 'a', 'height', 325), (0, 'b', 'height', 194),
                (0, 'b', 'y', 600), (0, 'models', 'x', 1500),
                (1, 'a', 'y', 100), (1, 'b', 'x', 225),
                (2, 'a', 'width', False)):
            bad = copy.deepcopy(value); bad['responsiveLayouts'][index][target][key] = changed
            with self.subTest(index=index, target=target, key=key), self.assertRaises(RuntimeError):
                native_probe.require_responsive_appearance(bad)


    def test_responsive_appearance_rejects_side_by_side_selectors_and_equal_outer_columns(self):
        value = self.responsive_appearance_rows()
        for target, key, changed in (('artwork', 'x', 400), ('artwork', 'y', 300), ('a', 'width', 786)):
            bad = copy.deepcopy(value); bad['responsiveLayouts'][0][target][key] = changed
            with self.subTest(target=target, key=key), self.assertRaises(RuntimeError):
                native_probe.require_responsive_appearance(bad)

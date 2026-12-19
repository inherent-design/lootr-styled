"""Prepare or run one disposable native consumer. Coordinate GUI access before --run."""

import argparse
import hashlib
from itertools import islice
import json
import math
from pathlib import Path
import shutil
import subprocess
import sys
import urllib.request
import os
import signal
import time
import zipfile
from reform import dependency as reform_dependency

ROOT = Path(__file__).resolve().parents[1]
TARGETS = ('fabric-1_21_1', 'neoforge-1_21_1', 'fabric-26_3', 'neoforge-26_3')
MOTION_STYLED_WITNESSES = tuple('design/inherent/lootr_styled/client/' + name + '.class' for name in (
    'NativeChestMotion', 'StyleChestPlayback', 'StyleMotionMaterials', 'StyleChangingChest',
    'StylePreviewPlayback', 'StylePreviewPlayback$1', 'StyleAnimatedProviders',
    'StyleAnimatedProviders$Applied', 'StyleAnimatedProviders$Draft', 'StyleProfileViews'))
MOTION_REFORM_WITNESSES = tuple('design/inherent/reform/' + name + '.class' for name in (
    'minecraft/client/PreviewController', 'minecraft/client/PreviewController$Composition',
    'minecraft/client/GraphicFramePort', 'minecraft/client/SubjectPreviewInput',
    'minecraft/client/ui/SubjectForms', 'minecraft/client/ui/SubjectContext',
    'presentation/ui/UiScope', 'minecraft/client/MountedUiTree',
    'presentation/graphics/GraphicFrameQueue'))
PREVIEW_SUBJECTS = tuple((c, looted, opened) for c in ('CHEST', 'TRAPPED_CHEST', 'BARREL')
                         for looted in (False, True) for opened in ((False, True) if c == 'BARREL' else (False,)))
COMPLETION_PAIR_CAPTURES = tuple(
    f'semantic-completion-{field}-{phase}'
    for field in ('models', 'artwork') for phase in ('offer', 'invalid', 'reopen')
)
CANCELLATION_CAPTURES = tuple(f'semantic-cancel-{basis}-{phase}' for basis in range(2) for phase in ('queued', 'entered'))
CAMERA_CAPTURES = ('semantic-camera-appearance-reset', 'semantic-camera-profiles-reset')
KEYBOARD_CAPTURES = ('semantic-keyboard-appearance', 'semantic-keyboard-profiles')
VIEWPORT_CAPTURES = ('semantic-viewport-appearance', 'semantic-viewport-profiles')
VIEWPORT_REFORM_WITNESSES = (
    'design/inherent/reform/presentation/graphics/GraphicCamera.class',
    'design/inherent/reform/minecraft/client/ClientInputCaptures.class',
    'design/inherent/reform/minecraft/client/NativeGraphicWidget.class',
    'design/inherent/reform/minecraft/client/GraphicViewportInput.class',
    'design/inherent/reform/minecraft/client/ActionHelp.class',
    'design/inherent/reform/minecraft/client/FormPanel.class',
    'design/inherent/reform/minecraft/client/MountedUiTree.class',
)
LIST_CAPTURES = tuple(f'semantic-list-{name}' for name in ('first', 'wheel', 'bar', 'restored'))
SEARCH_CAPTURES = ('semantic-search-first', 'semantic-search-last', 'semantic-search-empty')
LAYOUT_CAPTURES = tuple(
    f'semantic-layout-{location}-{size}{suffix}'
    for location in ('appearance', 'profiles')
    for size in ('wide', 'short', 'height-return', 'narrow', 'width-return', 'original')
    for suffix in ('', '-viewport')
)
EFFECT_CAPTURES = ('production-effects-failed', 'production-effects-retried',
                   'production-effects-failed-technical', 'production-effects-failed-hidden',
                   'production-effects-retried-technical', 'production-effects-resources',
                   'production-effects-cancel-pending', 'production-effects-cancelled',
                   'production-effects-cancelled-details')
CAPTURES = (
    'comparison-layout-wide', 'comparison-layout-narrow', 'comparison-layout-returned',
    'composition-current', 'composition-invalid', 'composition-selected', 'composition-restored',
    'chest-motion-closed', 'chest-motion-opening', 'chest-motion-open', 'chest-motion-pair',
    *(f'chest-motion-live-{i:02d}' for i in range(40)),
    'status-saved', 'status-applied', 'status-combined', 'status-profiles',
    'creator-export', 'creator-artwork-preview', 'creator-artwork-only', 'creator-applied',
    'comparison-current', 'comparison-subject-fraction', 'comparison-selected', 'comparison-rotated', 'comparison-stacked', 'comparison-returned', 'comparison-navigation-list', 'comparison-restored',
    'semantic-artwork', 'semantic-subject-trapped-open', 'semantic-subject-chest-open', 'semantic-subject-barrel-open', 'semantic-appearance', 'semantic-audition', 'semantic-audition-status', 'semantic-profiles-entry', 'semantic-header-appearance', 'semantic-header-profiles',
    'semantic-completion-invalid', 'semantic-completion-offer', 'semantic-completion-reopen',
    'production-close-ready', 'production-close-decision',
    *EFFECT_CAPTURES,
    *LAYOUT_CAPTURES,
    *COMPLETION_PAIR_CAPTURES,
    *SEARCH_CAPTURES,
    *LIST_CAPTURES,
    *KEYBOARD_CAPTURES,
    *VIEWPORT_CAPTURES,
    *CAMERA_CAPTURES,
    *CANCELLATION_CAPTURES,
    'production-document-conflict', 'production-document-import',
    'production-viewport-narrow', 'production-viewport-returned',
    'production-input-narrow', 'production-input-returned',
    'production-input-filtered', 'production-input-filtered-defaults',
    'production-input-filtered-redo', 'production-input-filtered-reloaded',
    'production-chooser-narrow', 'production-chooser-returned',
    'production-chooser-missing-narrow', 'production-chooser-missing-returned', 'production-inspection-narrow',
    'production-inspection-comparison',  # Obsolete observer capture; clear before reusing an owned fixture.
    *(f'production-inspection-comparison-{i}' for i in range(4)),
    'production-failure-tint',
    'production-operation-narrow', 'production-operation-returned', 'production-operation-completed',
    'production-locale-changed', 'production-locale-restored',
    'reform-review', 'reform-operation', 'unavailable-home',
    'reform-home', 'reform-initial-appearance', 'reform-navigation', 'reform-unmounted',
    'reform-profile-browser', 'reform-appearance', 'reform-document-actions', 'reform-manual-id',
    'reform-production-preview-idle', 'reform-production-preview-drawn',
    'scene-closed', 'scene-ordinary-open', 'scene-looted', 'barrel-closed-again', 'barrel-reopened',
    'barrel-third-person-item', 'barrel-framed-and-dropped-items', 'barrel-inventory-item',
    'barrel-neighbor-cases',
    *(f'isolated-preview-{i}' for i in range(12)),
    *(f'shared-host-{i}' for i in range(4)),
)


def digest(path, kind='sha256'):
    return hashlib.new(kind, path.read_bytes()).hexdigest()


def require_stopped(fixture):
    pid_file = fixture / '.lootr-styled-probe-pid'
    if not pid_file.exists():
        return
    try:
        pid = int(pid_file.read_text().strip())
    except ValueError as error:
        raise ValueError(f'Invalid fixture PID marker: {pid_file}; inspect it before preparing again') from error
    if pid <= 0:
        raise ValueError(f'Invalid fixture PID marker: {pid_file}')
    if os.name != 'posix':
        raise ValueError(f'Confirm the previous fixture JVM stopped and remove {pid_file} before preparing again')
    try:
        os.kill(pid, 0)
    except ProcessLookupError:
        return
    except PermissionError:
        pass
    raise ValueError(f'Fixture process {pid} may still be running; stop it before preparing {fixture}')


def prepare(target, mode, fetch=False, scene=False, local_profile=None, expected_private_sprites=None, reform_repository=None, gui_scale=2, graphics_only=False, preview_host=False, production_shutdown=False, production_viewport=False, production_close=False, production_effects=False, production_document=False, production_input=False, production_chooser=False, production_operation=False, production_locale=False, production_preparation=False, production_failure=False, unavailable_home=False, semantic_profiles=False, semantic_subjects=False, semantic_completion=False, semantic_layout=False, semantic_completion_pair=False, semantic_search=False, semantic_list=False, semantic_keyboard=False, semantic_cancellation=False, semantic_journey=False, workflow_cleanup=False, semantic_viewport=False, semantic_comparison=False, motion_geometry=False, creator_journey=False, saved_status=False, creator_barrel=False, state_grid=False, motion_comparison=False, texture_coverage=False):
    if state_grid and (not graphics_only or mode != 'native' or local_profile is not None or motion_geometry):
        raise ValueError('--state-grid requires native --graphics-only without motion or a local profile')
    if saved_status and (mode != 'native' or local_profile is not None or workflow_cleanup):
        raise ValueError('--saved-status requires its independent native fixture')
    if creator_barrel and not creator_journey:
        raise ValueError('--creator-barrel requires --creator-journey')
    if creator_journey and (target not in TARGETS or mode != 'native' or local_profile is not None or workflow_cleanup):
        raise ValueError('--creator-journey requires its independent native fixture')
    if motion_geometry and (not graphics_only or local_profile is not None):
        raise ValueError('--motion-geometry requires --graphics-only without a local profile')
    if motion_comparison and (not semantic_comparison or mode not in ('native', 'fresh')):
        raise ValueError('Motion comparison requires its original comparison fixture')
    if semantic_comparison and ((mode != 'native' and not motion_comparison) or local_profile is not None):
        raise ValueError('--semantic-comparison requires its native baseline fixture')
    if semantic_viewport and (not semantic_profiles or mode != 'native' or local_profile is not None
                              or semantic_subjects or semantic_layout or semantic_keyboard
                              or semantic_cancellation or semantic_journey or workflow_cleanup):
        raise ValueError('--semantic-viewport requires native semantic profiles without other modifiers or a local profile')
    if semantic_journey:
        if not semantic_profiles or mode != 'native' or local_profile is not None or semantic_cancellation:
            raise ValueError('--semantic-journey requires native semantic profiles without cancellation or a local profile')
        semantic_layout = semantic_keyboard = semantic_subjects = True
    if semantic_cancellation and (not semantic_profiles or semantic_subjects or semantic_layout or semantic_keyboard or mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-cancellation requires native semantic profiles without other modifiers or a local profile')
    if semantic_keyboard and (not semantic_profiles or ((semantic_subjects or semantic_layout) and not semantic_journey) or mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-keyboard requires native semantic profiles without layout, subjects or a local profile')
    if semantic_list and (mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-list requires its native generated catalogue fixture')
    if semantic_search and (mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-search requires its native generated catalogue fixture')
    if semantic_completion_pair and not semantic_completion:
        raise ValueError('--semantic-completion-pair requires --semantic-completion')
    if semantic_layout and (not semantic_profiles or (semantic_subjects and not semantic_journey) or mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-layout requires native semantic profiles without subject matrix or local profile')
    if semantic_completion and (mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-completion requires its native generated-profile fixture')
    if semantic_subjects and not semantic_profiles:
        raise ValueError('--semantic-subjects requires --semantic-profiles')
    if semantic_subjects and (mode != 'native' or local_profile is not None):
        raise ValueError('--semantic-subjects requires the native baseline without a local profile')
    if sum((graphics_only, preview_host, scene, production_shutdown, production_viewport, production_close, production_effects, production_document, production_input, production_chooser, production_operation, production_locale, production_preparation, production_failure, unavailable_home, semantic_profiles, semantic_completion, semantic_search, semantic_list, semantic_comparison, creator_journey, saved_status)) > 1:
        raise ValueError('Choose one check: --graphics-only, --preview-host, --production-shutdown, --production-viewport, --production-close, --production-effects, --production-document, --production-input, --production-chooser, --production-operation, --production-locale, --production-preparation, --production-failure, --unavailable-home, --semantic-profiles, --semantic-completion, --semantic-search, --semantic-list, or --scene')
    if unavailable_home and (mode != 'native' or local_profile):
        raise ValueError('--unavailable-home requires native mode without a local profile')
    if production_failure and not local_profile:
        raise ValueError('--production-failure requires a local tint profile')
    if expected_private_sprites is not None and (local_profile is None or not 0 <= expected_private_sprites <= 128):
        raise ValueError('An explicit private-sprite count requires a local profile and range 0..128')
    if workflow_cleanup and (mode != 'native' or local_profile is not None or semantic_profiles or semantic_comparison):
        raise ValueError('Workflow cleanup requires its independent native owner fixture')
    if texture_coverage and (mode != 'native' or local_profile is not None or any((
            scene, graphics_only, preview_host, production_shutdown, production_viewport,
            production_close, production_effects, production_document, production_input,
            production_chooser, production_operation, production_locale, production_preparation,
            production_failure, unavailable_home, semantic_profiles, semantic_subjects,
            semantic_completion, semantic_layout, semantic_completion_pair, semantic_search,
            semantic_list, semantic_keyboard, semantic_cancellation, semantic_journey,
            workflow_cleanup, semantic_viewport, semantic_comparison, motion_geometry,
            creator_journey, saved_status, creator_barrel, state_grid, motion_comparison))):
        raise ValueError('--texture-coverage requires its standalone native resource fixture')
    library = reform_dependency(target, reform_repository)
    game = '26.3' if target.endswith('26_3') else '1.21.1'
    loader = 'fabric' if target.startswith('fabric') else 'neoforge'
    version = next(line.split('=', 1)[1].strip() for line in (ROOT / 'gradle.properties').read_text().splitlines() if line.startswith('mod_version='))
    product = ROOT / f'build/distributions/lootr-styled-{game}-{loader}-{version}.jar'
    if not product.is_file():
        raise ValueError('Build the four product distributions first')
    fixture = ROOT / f'verification/{target}/runs/{mode}{"-profile" if local_profile else ""}{"-scene" if scene else ""}{"-unavailable" if unavailable_home else ""}{"-completion" if semantic_completion else ""}{"-search2" if semantic_search or semantic_list else ""}{"-list" if semantic_list else ""}{"-keyboard" if semantic_keyboard else ""}{"-cancellation" if semantic_cancellation else ""}{"-journey" if semantic_journey else ""}{"-viewport" if semantic_viewport else ""}{"-locale" if production_locale else ""}{"-cleanup" if workflow_cleanup else ""}{"-status" if saved_status else ""}{"-creator" if creator_journey else ""}{"-barrel" if creator_barrel else ""}{"-comparison" if semantic_comparison else ""}{"-state-grid" if state_grid else ""}{"-motion" if motion_comparison else ""}'
    if texture_coverage:
        if mode != 'native' or local_profile is not None:
            raise ValueError('--texture-coverage requires native mode without a local profile')
        fixture = fixture.with_name(fixture.name + '-textures')
    require_stopped(fixture)
    if fixture.is_symlink() or any(parent.is_symlink() for parent in fixture.parents if parent != ROOT.parent):
        raise ValueError('Fixture paths must not contain symbolic links')
    runtime_artifacts = fixture / 'runtime-artifacts'
    if runtime_artifacts.is_symlink() or runtime_artifacts.exists() and not runtime_artifacts.is_dir():
        raise ValueError('Runtime artifact output must be a regular fixture directory')
    if local_profile:
        if local_profile.is_symlink() or not local_profile.is_dir():
            raise ValueError('Local fixture profile must be a regular directory')
        if fixture in local_profile.resolve().parents:
            raise ValueError('Local profile source must be outside the destination fixture')
        paths = list(islice(local_profile.rglob('*'), 513))
        files = [p for p in paths if p.is_file()]
        if len(paths) > 512 or len(files) > 256 or any(p.is_symlink() for p in paths) or any(p.stat().st_size > 2097152 for p in files) or sum(p.stat().st_size for p in files) > 16777216:
            raise ValueError('Local fixture profile exceeds file/byte policy or contains a symbolic link')
    marker = fixture / '.lootr-styled-fixture'
    if fixture.exists() and not marker.is_file():
        raise ValueError('Refusing a pre-existing directory without this fixture owner marker')
    configuration = fixture / 'config/lootr_styled'
    if semantic_search or semantic_list:
        search_sources = [(configuration / f'search_fixture_{i:03d}' / 'profile.json',
                           f'{{"format":1,"title":"Search fixture {i:03d}"}}\n'.encode())
                          for i in range(63)]
        if any(p.is_symlink() or p.exists() and not p.is_dir()
               for p in (configuration.parent, configuration)):
            raise ValueError('Preserve unexpected search source contents before preparation')
        expected_names = {path.parent.name for path, _ in search_sources}
        if configuration.exists() and any(p.name.startswith('search_fixture_') and p.name not in expected_names
                                           for p in configuration.iterdir()):
            raise ValueError('Preserve unexpected search source contents before preparation')
        for path, expected_bytes in search_sources:
            if (path.parent.is_symlink() or path.parent.exists() and not path.parent.is_dir()
                    or path.is_symlink() or path.exists() and not path.is_file()
                    or path.parent.exists() and {p.name for p in path.parent.iterdir()} != {'profile.json'}
                    or path.exists() and path.read_bytes() != expected_bytes):
                raise ValueError('Preserve unexpected search source contents before preparation')
    if semantic_completion:
        generated = configuration / 'completion_fixture'
        retired = configuration / 'completion_fixture.retired'
        descriptor = generated / 'profile.json'
        expected = b'{"format":1,"title":"Completion source marker"}\n'
        if any(p.is_symlink() or p.exists() and not p.is_dir()
               for p in (configuration.parent, configuration)):
            raise ValueError('Preserve unexpected completion source contents before preparation')
        if retired.exists() or retired.is_symlink():
            raise ValueError('Retain and reconcile the previous completion source before preparation')
        if (generated.is_symlink() or generated.exists() and not generated.is_dir()
                or descriptor.is_symlink()
                or generated.exists() and {p.name for p in generated.iterdir()} != {'profile.json'}
                or descriptor.exists() and descriptor.read_bytes() != expected):
            raise ValueError('Preserve unexpected completion source contents before preparation')
    fixture.mkdir(parents=True, exist_ok=True)
    marker.write_text('lootr-styled-native-verification-v1\n')
    if runtime_artifacts.exists():
        shutil.rmtree(runtime_artifacts)
    for previous in ('lootr-styled-probe-report.json', 'lootr-styled-probe-state.txt',
                     'lootr-styled-shutdown-report.json', 'lootr-styled-combinations-report.json',
                     'lootr-styled-selection-states-report.json',
                     'lootr-styled-cleanup-failure-report.json',
                     'lootr-styled-cleanup-failure-synchronous-report.json',
                     'lootr-styled-cleanup-failure-replaced-report.json',
                     '.lootr-styled-probe-pid', '.lootr-styled-review-shift', '.lootr-styled-review-focus'):
        (fixture / previous).unlink(missing_ok=True)
    for previous in ('lootr-styled-entry-controls.json', 'lootr-styled-ui-observations.json',
                     *(f'{name}.png' for name in CAPTURES)):
        (fixture / previous).unlink(missing_ok=True)
    configuration.mkdir(parents=True, exist_ok=True)
    texture_marker = fixture / '.lootr-styled-texture-coverage'
    if texture_coverage:
        texture_marker.write_text('Actual applied texture bytes and block-atlas observations only\n')
    else:
        texture_marker.unlink(missing_ok=True)
    if semantic_search or semantic_list:
        for path, expected_bytes in search_sources:
            path.parent.mkdir(exist_ok=True)
            if not path.exists():
                path.write_bytes(expected_bytes)
    if semantic_completion:
        generated.mkdir(exist_ok=True)
        if not descriptor.exists():
            descriptor.write_bytes(expected)
    selected = 'lootr_styled_local:fixture' if local_profile and not (production_chooser or production_failure) else None
    (configuration / 'settings.json').write_text(json.dumps({'format': 1, 'enabled': True, 'models': selected or 'lootr_styled:default', 'artwork': selected or 'lootr_styled:default', 'freshObjects': 'OFF' if mode == 'off' else 'AUTO'}, indent=2) + '\n')
    unavailable_marker = fixture / '.lootr-styled-unavailable-home'
    if unavailable_home:
        (configuration / 'settings.json').write_bytes(b'{"format":')
        unavailable_marker.write_text(digest(configuration / 'settings.json') + '\n')
    else:
        unavailable_marker.unlink(missing_ok=True)
    if local_profile:
        destination = configuration / 'fixture'
        if destination.exists():
            shutil.rmtree(destination)
        shutil.copytree(local_profile, destination)
        (fixture / '.lootr-styled-local-profile').write_text('Bounded private profile fixture\n')
    sprite_expectation = fixture / '.lootr-styled-expected-private-sprites'
    if expected_private_sprites is None:
        sprite_expectation.unlink(missing_ok=True)
    else:
        sprite_expectation.write_text(str(expected_private_sprites))
    (fixture / '.lootr-styled-expected-sha256').write_text(digest(product))
    (fixture / '.lootr-styled-expected-reform-sha256').write_text(library['sha256'])
    packs = []
    if mode != 'native':
        manifest = json.loads((ROOT / 'verification/inputs.json').read_text())
        for entry in manifest['inputs']:
            if entry['target'] not in ('all', f'{game}-{loader}'):
                continue
            path = ROOT / 'build/inputs' / entry['file']
            if not path.is_file() and fetch:
                path.parent.mkdir(parents=True, exist_ok=True)
                request = urllib.request.Request(entry['url'], headers={'User-Agent': 'LootrStyled-native-verification/0.1'})
                with urllib.request.urlopen(request, timeout=30) as response:
                    data = response.read(entry['bytes'] + 1)
                if len(data) != entry['bytes'] or hashlib.sha512(data).hexdigest() != entry['sha512']:
                    raise ValueError('Verification download differs from its pinned identity')
                path.write_bytes(data)
            if not path.is_file() or path.stat().st_size != entry['bytes'] or digest(path, 'sha512') != entry['sha512']:
                raise ValueError(f'Missing or changed verification input: {entry["file"]}; use --fetch')
            if entry['file'].endswith('.zip'):
                destination = fixture / 'resourcepacks' / entry['file']
                destination.parent.mkdir(exist_ok=True)
                shutil.copyfile(path, destination)
                packs.append(f'file/{entry["file"]}')
    options = {'resourcePacks': json.dumps(packs), 'incompatibleResourcePacks': '[]', 'onboardAccessibility': 'false', 'renderDistance': '4', 'simulationDistance': '5', 'maxFps': '30', 'guiScale': str(gui_scale), 'fullscreen': 'false', 'pauseOnLostFocus': 'false'}
    (fixture / 'options.txt').write_text(''.join(f'{key}:{value}\n' for key, value in options.items()))
    (fixture / 'lootr-styled-probe-mode.txt').write_text(mode + '\n')
    host_marker = fixture / '.lootr-styled-host-probe'
    if preview_host:
        host_marker.write_text('Actual retained provider/worker host; test-mounted widget, not final production layout\n')
    else:
        host_marker.unlink(missing_ok=True)
    production_marker = fixture / '.lootr-styled-production-shutdown'
    if production_shutdown:
        production_marker.write_text('Production task remains live through normal renderer shutdown\n')
    else:
        production_marker.unlink(missing_ok=True)
    viewport_marker = fixture / '.lootr-styled-production-viewport'
    if production_viewport:
        viewport_marker.write_text('Real production camera controls and native OS window resize only\n')
    else:
        viewport_marker.unlink(missing_ok=True)
    preparation_marker = fixture / '.lootr-styled-production-preparation'
    if production_preparation:
        preparation_marker.write_text('Actual task entered-worker cancel/reload/hide/close checks\n')
    else:
        preparation_marker.unlink(missing_ok=True)
    close_marker = fixture / '.lootr-styled-production-close'
    if production_close:
        close_marker.write_text('Actual dirty production preview close/keep/discard only\n')
    else:
        close_marker.unlink(missing_ok=True)
    effects_marker = fixture / '.lootr-styled-production-effects'
    if production_effects:
        effects_marker.write_text('Actual save/failure/cancellation, pending close, no-write retries and restoration\n')
    else:
        effects_marker.unlink(missing_ok=True)
    document_marker = fixture / '.lootr-styled-production-document'
    if production_document:
        document_marker.write_text('Actual retained source conflict and imported whole draft/Stage/Undo only\n')
    else:
        document_marker.unlink(missing_ok=True)
    input_marker = fixture / '.lootr-styled-production-input'
    if production_input:
        input_marker.write_text('Actual invalid native input, valid sibling and real window reflow without persistence\n')
    else:
        input_marker.unlink(missing_ok=True)
    list_marker = fixture / '.lootr-styled-semantic-list'
    if semantic_list:
        list_marker.write_text('Actual list wheel/scrollbar handlers and bounded native themed draw requests\n')
    else:
        list_marker.unlink(missing_ok=True)
    search_marker = fixture / '.lootr-styled-semantic-search'
    if semantic_search:
        search_marker.write_text('Actual consumer search over an owned 63-profile catalogue\n')
    else:
        search_marker.unlink(missing_ok=True)
    (fixture / '.lootr-styled-creator-world-read').unlink(missing_ok=True)
    status_marker = fixture / '.lootr-styled-saved-status'
    if saved_status:
        status_marker.write_text('Original owner native draft/Save/reload status check\n')
    else:
        status_marker.unlink(missing_ok=True)
    barrel_marker = fixture / '.lootr-styled-creator-barrel'
    if creator_barrel:
        barrel_marker.write_text('Owned barrel surface/model-binding edit; explicit Models plus Artwork selection\n')
    else:
        barrel_marker.unlink(missing_ok=True)
    creator_marker = fixture / '.lootr-styled-creator-journey'
    if creator_journey:
        creator_marker.write_text('Owned export/edit-copy/discovery/audition, explicit role selection and Save/reload\n')
    else:
        creator_marker.unlink(missing_ok=True)
    state_marker = fixture / '.lootr-styled-state-grid'
    if state_grid:
        state_marker.write_text('Twelve static subjects with independent loot and pose axes; not world/shader/color-discrimination acceptance\n')
    else:
        state_marker.unlink(missing_ok=True)
    motion_marker = fixture / '.lootr-styled-motion-geometry'
    if motion_geometry:
        motion_marker.write_text('Actual detached expression-driven pose geometry, not continuous playback UI\n')
    else:
        motion_marker.unlink(missing_ok=True)
    (fixture / '.lootr-styled-composed-branches').unlink(missing_ok=True)
    (fixture / '.lootr-styled-chest-motion').unlink(missing_ok=True)
    (fixture / '.lootr-styled-motion-media').unlink(missing_ok=True)
    (fixture / '.lootr-styled-motion-trapped').unlink(missing_ok=True)
    comparison_marker = fixture / '.lootr-styled-semantic-comparison'
    if semantic_comparison:
        comparison_marker.write_text('Automatic current A, conditional B, shared camera and actual retirement\n')
    else:
        comparison_marker.unlink(missing_ok=True)
    semantic_marker = fixture / '.lootr-styled-semantic-profiles'
    viewport_marker = fixture / '.lootr-styled-semantic-viewport'
    if semantic_viewport:
        viewport_marker.write_text('Actual original-owner native orbit/pan/dolly/wheel/cancel/frame/reset/restoration\n')
    else:
        viewport_marker.unlink(missing_ok=True)
    completion_marker = fixture / '.lootr-styled-semantic-completion'
    completion_pair_marker = fixture / '.lootr-styled-semantic-completion-pair'
    if semantic_completion_pair:
        completion_pair_marker.write_text('Models and Artwork completions on one retained editor\n')
    else:
        completion_pair_marker.unlink(missing_ok=True)
    if semantic_completion:
        completion_marker.write_text('Actual consumer ID input/completion and owned source lifecycle\n')
    else:
        completion_marker.unlink(missing_ok=True)
    journey_marker = fixture / '.lootr-styled-semantic-journey'
    if semantic_journey:
        journey_marker.write_text('Connected camera/reflow/Tab/subject/Artwork journey on the actual retained owner\n')
    else:
        journey_marker.unlink(missing_ok=True)
    cancellation_marker = fixture / '.lootr-styled-semantic-cancellation'
    if semantic_cancellation:
        cancellation_marker.write_text('Actual semantic pending/queued/entered cancellation and real domain-worker drain\n')
    else:
        cancellation_marker.unlink(missing_ok=True)
    keyboard_marker = fixture / '.lootr-styled-semantic-keyboard'
    if semantic_keyboard:
        keyboard_marker.write_text('Actual native Tab traversal of the retained preview\n')
    else:
        keyboard_marker.unlink(missing_ok=True)
    if semantic_profiles:
        semantic_marker.write_text('Actual semantic product fields, auditions and native domain preview\n')
    else:
        semantic_marker.unlink(missing_ok=True)
    layout_marker = fixture / '.lootr-styled-semantic-layout'
    if semantic_layout:
        layout_marker.write_text('Actual height/width browser reflow and retained native input/camera\n')
    else:
        layout_marker.unlink(missing_ok=True)
    subject_marker = fixture / '.lootr-styled-semantic-subjects'
    if semantic_subjects:
        subject_marker.write_text('Factored subject matrix and independent Artwork acceptance\n')
    else:
        subject_marker.unlink(missing_ok=True)
    chooser_marker = fixture / '.lootr-styled-production-chooser'
    if production_chooser:
        chooser_marker.write_text('Actual reference search/inspection and window reflow without selection or persistence\n')
    else:
        chooser_marker.unlink(missing_ok=True)
    failure_marker = fixture / '.lootr-styled-production-failure'
    if production_failure:
        failure_marker.write_text('Actual unsupported tint feedback, retained draft and explicit healthy recovery\n')
    else:
        failure_marker.unlink(missing_ok=True)
    operation_marker = fixture / '.lootr-styled-production-operation'
    if production_operation:
        operation_marker.write_text('Actual running reload/disclosure and window reflow, then one native reload without persistence\n')
    else:
        operation_marker.unlink(missing_ok=True)
    locale_marker = fixture / '.lootr-styled-production-locale'
    if production_locale:
        locale_marker.write_text('Actual language/font reload and restoration beside invalid native input; no settings save\n')
    else:
        locale_marker.unlink(missing_ok=True)
    cleanup_marker = fixture / '.lootr-styled-workflow-cleanup'
    if workflow_cleanup:
        cleanup_marker.write_text('Actual product close after one real workflow retirement failure\n')
    else:
        cleanup_marker.unlink(missing_ok=True)
    graphics_marker = fixture / '.lootr-styled-graphic-probe'
    if graphics_only:
        graphics_marker.write_text('Isolated domain draw only; excludes editor and integrated scene qualification\n')
    else:
        graphics_marker.unlink(missing_ok=True)
    scene_marker = fixture / '.lootr-styled-scene'
    if scene:
        scene_marker.write_text('Owned native visual scene, not a personal world\n')
    else:
        scene_marker.unlink(missing_ok=True)
    command = [str(ROOT / 'gradlew'), '--no-daemon', '-p', str(ROOT / 'verification'), f':{target}:runClient', f'-PprobeTarget={target}', f'-PstyledVersion={version}', f'-PstyledSha256={digest(product)}', f'-PprobeMode={mode}']
    if motion_comparison:
        command.append('-PmotionProbe=true')
        (fixture / '.lootr-styled-composed-branches').write_text('Original independent A/B and changing chest qualification\n')
        (fixture / '.lootr-styled-chest-motion').write_text('Original Play/Pause and shared changing phase qualification\n')
    if 'repository' in library:
        command.append(f'-Preform_repository={library["repository"]}')
    if semantic_search or semantic_list:
        command.append('-PsearchProbe=true')
    if semantic_list:
        command.append('-PlistProbe=true')
    if production_locale:
        command.append('-PlocaleProbe=true')
    if semantic_journey:
        command.append('-PjourneyProbe=true')
    if semantic_cancellation:
        command.append('-PcancellationProbe=true')
    if semantic_keyboard:
        command.append('-PkeyboardProbe=true')
    if semantic_viewport:
        command.append('-PviewportProbe=true')
    if semantic_completion:
        command.append('-PcompletionProbe=true')
    if unavailable_home:
        command.append('-PunavailableHome=true')
    if texture_coverage:
        command.append('-PtextureCoverage=true')
    if scene:
        command.append('-Pscene=true')
    if local_profile:
        command.append('-PprofileProbe=true')
    if workflow_cleanup:
        command.append('-PcleanupProbe=true')
    if semantic_comparison:
        command.append('-PcomparisonProbe=true')
    if creator_journey:
        command.append('-PcreatorJourney=true')
    if creator_barrel:
        command.append('-PcreatorBarrel=true')
    if state_grid:
        command.append('-PstateGrid=true')
    if saved_status:
        command.append('-PsavedStatus=true')
    command.append(f'-PpreparedFixture={fixture.name}')
    return fixture, product, command


def require_persistent_home(data):
    header = data.get('semanticProfiles', {}).get('header', {})
    events = header.get('homeEvents', [])
    if header.get('complete') is not True or len(events) != 2:
        raise RuntimeError('Persistent Home journey did not complete')
    press, retired = events
    if (press.get('event') != 'sidebar-home-press' or press.get('handled') is not True
            or retired.get('event') != 'retired-home-refused'
            or retired.get('sameEditor') is not True or retired.get('preparations') != 0):
        raise RuntimeError('Persistent Home changed its owner or admitted a retired callback')
    for key in ('x', 'y', 'width', 'height', 'headerX', 'headerBottom'):
        value = press.get(key)
        if not isinstance(value, (int, float)) or isinstance(value, bool) or not math.isfinite(value):
            raise RuntimeError('Persistent Home lacks finite measured bounds')
    if (press['width'] <= 0 or press['height'] <= 0 or press['x'] >= press['headerX']
            or press['y'] < press['headerBottom']):
        raise RuntimeError('Persistent Home selector did not identify the sidebar')
    rows = header.get('observations', [])
    if [row.get('location') for row in rows][-2:] != ['home-after-sidebar', 'appearance-after-home-back']:
        raise RuntimeError('Persistent Home did not return through the original history')
    callbacks = header.get('retiredCallbacks', [])
    if not any(row.get('label') == 'Home' and row.get('attached') is False for row in callbacks):
        raise RuntimeError('Persistent Home lacks the detached native callback check')
    return {'coverage': 'SIDEBAR_HOME_BACK_AND_RETIRED_CALLBACK', 'events': len(events)}


def require_header_offers(data):
    rows = data.get('nativeWidgets', {}).get('headerOffers')
    phases = ['home', 'profiles', 'appearance', 'review', 'operation']
    keys = ('identity', 'viewportWidth', 'viewportHeight', 'fontIdentityWidth', 'fontLineHeight',
            'locationX', 'locationY', 'locationHeight')
    if (not isinstance(rows, list) or len(rows) != len(phases)
            or any(not isinstance(r, dict) or r.get('phase') != phase for r, phase in zip(rows, phases))):
        raise RuntimeError('Ordinary navigation lacks actual header offer measurements')
    baseline = tuple(rows[0].get(k) for k in keys)
    for row in rows:
        controls = row.get('controls')
        if (not isinstance(row.get('identity'), str) or not row['identity']
                or any(type(row.get(k)) is not int for k in keys[1:])
                or tuple(row.get(k) for k in keys) != baseline
                or row['viewportWidth'] <= 0 or row['viewportHeight'] <= 0
                or row['fontIdentityWidth'] <= 0 or row['fontLineHeight'] <= 0
                or row['locationX'] < 0 or row['locationY'] < 0 or row['locationHeight'] <= 0
                or row['locationY'] + row['locationHeight'] > row['viewportHeight']
                or not isinstance(controls, list) or not controls
                or any(not isinstance(c, dict) or not c.get('caption')
                       or not isinstance(c.get('narration'), str)
                       or not c['narration'].startswith(('Location:', 'Current location:'))
                       or any(type(c.get(k)) is not int for k in ('x','y','width','height'))
                       or c['y'] != row['locationY'] or c['height'] != row['locationHeight']
                       or c['x'] < row['locationX'] or c['width'] <= 0
                       or c['x'] + c['width'] > row['viewportWidth'] for c in controls)):
            raise RuntimeError('Ordinary navigation changed its stable native header offer')


def require_texture_coverage(data):
    if (data.get('checkScope') != 'texture-coverage' or data.get('nativeSettingsUiExcluded') is not True):
        raise RuntimeError('Texture coverage requires an explicitly resource-only result')
    initial = data.get('resourcePassesBeforeExplicit')
    if (initial not in ((1, 2) if data.get('startupDefaultsCreated') is True else (1,))
            or data.get('resourcePassesAfterExplicit') != initial + 1):
        raise RuntimeError('Startup or explicit reload resource pass count is incorrect')
    snapshots = data.get('snapshots', [])
    if len(snapshots) != 2:
        raise RuntimeError('Texture coverage requires initial-load and reload observations')
    for snapshot in snapshots:
        rows = snapshot.get('textureCoverage', [])
        if (len(rows) != 8 or len({row.get('resource') for row in rows}) != 8
                or sum(row.get('owner') == 'lootr_styled/generated' for row in rows) != 6
                or sorted(row.get('changedPixels') for row in rows) != [0,0,94,108,165,208,256,256]):
            raise RuntimeError('Added container texture observations are incomplete or incorrect')


def require_unopened_home(data):
    value = data.get('nativeWidgets', {}).get('unopenedHome')
    zero_counts = ('catalogueDiscoveriesDuringHome', 'providerEntriesDuringHome', 'openedDocuments',
                   'otherResourceContentLookupsInCallback', 'providerEntriesInCallback')
    if (not isinstance(value, dict) or value.get('phase') != 'unopened-home'
            or type(value.get('samples')) is not int or not 8 <= value['samples'] <= 256
            or type(value.get('startupCatalogueDiscoveries')) is not int
            or value['startupCatalogueDiscoveries'] < 1
            or any(type(value.get(k)) is not int or value[k] != 0 for k in zero_counts)
            or value.get('sameFileAndResourceGeneration') is not True):
        raise RuntimeError('Unopened Home lacks actual idle-domain and unchanged-source evidence')
    _require_native_background(value, 'Unopened Home')


def _require_native_background(value, label):
    background = value.get('nativeMenuBackgroundLookupsInCallback')
    content = value.get('resourceContentLookupsInCallback')
    stacks = value.get('resourceLookupStacks')
    if (type(background) is not int or background not in (0, 1)
            or type(content) is not int or content != background
            or not isinstance(stacks, list)
            or (background == 1 and not any(isinstance(stack, list)
                and any('net.minecraft.client.gui.screens.Screen.renderMenuBackgroundTexture(' in str(frame) for frame in stack)
                and any('net.minecraft.client.renderer.texture.SimpleTexture.load(' in str(frame) for frame in stack)
                for stack in stacks))):
        raise RuntimeError(label + ' lacks bounded native-background lookup attribution')


def require_unavailable_home(data):
    value = data.get('unavailableHome')
    zeros = ('settingsReadsDuringHome', 'catalogueDiscoveriesDuringHome',
             'providerEntriesDuringHome', 'openedDocuments', 'availableDocuments')
    if (not isinstance(value, dict) or value.get('initialLifecycle') != 'UNAVAILABLE'
            or value.get('finalLifecycle') != 'UNAVAILABLE'
            or type(value.get('startupSettingsReads')) is not int or value['startupSettingsReads'] < 1
            or not isinstance(value.get('initialIssueCodes'), list) or not value['initialIssueCodes']
            or any(not isinstance(code, str) or not code for code in value['initialIssueCodes'])
            or any(type(value.get(k)) is not int or value[k] != 0 for k in zeros)
            or value.get('sameInvalidFileAndIdentity') is not True
            or value.get('closedCleanly') is not True
            or not isinstance(value.get('cachedUnavailableReason'), str) or not value['cachedUnavailableReason']
            or not isinstance(value.get('nativeButtons'), list)
            or not {'Settings', 'Profiles', 'Done'}.issubset(value['nativeButtons'])):
        raise RuntimeError('Unavailable Home lacks real source, destination, and no-work evidence')
    paint = value.get('paint')
    if (not isinstance(paint, dict) or paint.get('phase') != 'unopened-home'
            or type(paint.get('samples')) is not int or not 8 <= paint['samples'] <= 256
            or any(type(paint.get(k)) is not int or paint[k] != 0
                   for k in ('otherResourceContentLookupsInCallback', 'providerEntriesInCallback'))):
        raise RuntimeError('Unavailable Home lacks actual idle paint evidence')
    _require_native_background(paint, 'Unavailable Home')


def require_fresh_captions(data):
    value = data.get('nativeWidgets', {})
    rows = value.get('freshChoiceCaptions')
    modes = ['AUTO', 'OFF']
    labels = dict(AUTO='Auto', OFF='Off')
    if (not isinstance(rows, list) or len(rows) != 3
            or any(not isinstance(row, dict) for row in rows)
            or rows[0].get('canonical') not in modes):
        raise RuntimeError('Fresh Objects caption evidence is missing')
    start = modes.index(rows[0]['canonical'])
    if (value.get('freshKeyboardCyclePreservesSource') is not True
            or any(row.get('canonical') != modes[(start + i) % len(modes)]
                   or row.get('caption') != labels[modes[(start + i) % len(modes)]]
                   or labels[modes[(start + i) % len(modes)]] not in row.get('narration', '')
                   for i,row in enumerate(rows))
            or value.get('reviewFreshCanonical') != rows[0]['canonical']
            or value.get('reviewFreshCaption') != labels[rows[0]['canonical']]):
        raise RuntimeError('Fresh Objects captions changed canonical edits, review or source state')


def require_renderer_shutdown(data, fixture, product, target):
    path = fixture / 'lootr-styled-shutdown-report.json'
    record = json.loads(path.read_text()) if path.is_file() else None
    boundary = 'RenderSystem.shutdownRenderer' if target.endswith('26_3') else 'Minecraft.close'

    def released(value):
        return (isinstance(value, dict) and value.get('passed') is True
                and value.get('releaseCompleted') is True and value.get('released') is True
                and all(type(value.get(key)) is int and value[key] == 0
                        for key in ('outstandingUses', 'nativeBytes', 'nativeResources', 'sceneBytes', 'sceneResources'))
                and 'releaseError' not in value)

    if (not isinstance(record, dict) or record != data.get('rendererShutdown')
            or data.get('shutdownPending', False) or record.get('passed') is not True
            or record.get('artifactSha256') != digest(product)
            or not data.get('libraryInputSha256')
            or record.get('libraryInputSha256') != data.get('libraryInputSha256')
            or record.get('rendererReturned') is not True
            or record.get('settingsUnchanged') is not True
            or record.get('workflowOpenAtStop') is not True
            or record.get('editorOpenAtStop') is not True
            or type(record.get('pendingUsesAtStop')) is not int or record['pendingUsesAtStop'] < 1
            or type(record.get('nativeBytesAtStop')) is not int or record['nativeBytesAtStop'] < 1
            or type(record.get('sceneBytesAtStop')) is not int or record['sceneBytesAtStop'] < 1
            or not released(record.get('atRendererReturn')) or not released(record.get('afterShutdown'))
            or record['afterShutdown'].get('workflowClosed') is not True
            or record['afterShutdown'].get('editorClosed') is not True
            or record['atRendererReturn'].get('boundary') != boundary):
        raise RuntimeError('Renderer shutdown did not pass; inspect the post-shutdown receipt and native report')


def require_production_discard(data):
    value = data.get('rendererShutdown', {}).get('productionDiscard')
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in ('releaseCompleted', 'released',
                      'oldOwnerClosed', 'workflowRetained', 'settingsUnchanged', 'freshOwner'))
            or any(type(value.get(key)) is not int or value[key] != 0
                   for key in ('outstandingUses', 'nativeBytes', 'sceneBytes'))
            or any(type(value.get(key)) is not int or value[key] < 1
                   for key in ('pendingUsesAtDiscard', 'nativeBytesAtDiscard', 'sceneBytesAtDiscard'))):
        raise RuntimeError('Production discard did not retire its submitted preview and reopen a fresh owner')


def require_production_document(data):
    value = data.get('productionDocument')
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in ('conflictSameOwnerRoot',
                'comparedModelsAndArtwork', 'resolutionDoesNotSave', 'importNoImplicitPreview',
                'importValueFormatDistinctFromNativeFile', 'staleImportTargetRefused',
                'wholeDraftInvalidImportRetained', 'undoRestoresCompleteDraft',
                'originalSavedValuesRestored', 'resourceGenerationUnchanged', 'closedCleanly'))):
        raise RuntimeError('Production document conflict/import did not retain complete guarded draft/source')
    rows = value.get('nativeChoiceHistory')
    if (value.get('nativeChoiceUndoStepsPreserved') is not True
            or not isinstance(rows, list) or len(rows) != 5
            or any(not isinstance(row, dict) for row in rows)
            or [row.get('event') for row in rows] != [
                'before', 'first-choice', 'second-choice', 'first-undo', 'second-undo']):
        raise RuntimeError('Production document choice history is incomplete')
    states = [row.get('rawFreshObjects') for row in rows]
    if (any(state not in ('AUTO', 'OFF') for state in states)
            or len(set(states[:3])) != 2 or states[2] != states[0] or states[1] == states[0] or states[3:] != [states[1], states[0]]
            or any(row.get('sameEditor') is not True
                   or row.get('savedBytesUnchanged') is not True for row in rows)
            or any(type(row.get('rootDraw')) is not int for row in rows)
            or rows[0]['rootDraw'] < 0 or rows[1]['rootDraw'] <= rows[0]['rootDraw']):
        raise RuntimeError('Production document choice history skipped a choice or lost presentation/source')
    revisions = [row.get('revision') for row in rows]
    if (any(not isinstance(revision, dict) for revision in revisions)
            or any(revision.get('document') != 'lootr_styled:settings'
                   or any(not isinstance(revision.get(key), str) or not revision[key]
                          for key in ('context', 'session', 'sourceRevision'))
                   or any(type(revision.get(key)) is not int or revision[key] < 0
                          for key in ('generation', 'version')) for revision in revisions)):
        raise RuntimeError('Production document choice history lacks structured editor revisions')
    if (any(any(revision[key] != revisions[0][key]
                for key in ('context', 'session', 'sourceRevision')) for revision in revisions)
            or any(after['version'] <= before['version']
                   for before, after in zip(revisions, revisions[1:]))):
        raise RuntimeError('Production document choice history changed owner/source or reused an old draft')
    pointers = value.get('choicePointerDispatches')
    if (not isinstance(pointers, list) or len(pointers) != 2
            or any(not isinstance(row, dict) for row in pointers)):
        raise RuntimeError('Production document choice history lacks two root pointer attempts')
    try:
        finite_coordinates = all(type(row.get(key)) in (int, float) and math.isfinite(row[key])
                                 for row in pointers for key in ('x', 'y'))
    except OverflowError:
        finite_coordinates = False
    if ([row.get('event') for row in pointers] != ['CHOICE_FIRST', 'CHOICE_SECOND']
            or [row.get('rawBefore') for row in pointers] != states[:2]
            or any(row.get('downHandled') is not True or type(row.get('upHandled')) is not bool
                   or type(row.get('root')) is not int for row in pointers)
            or not finite_coordinates or pointers[0]['root'] != pointers[1]['root']):
        raise RuntimeError('Production document choice history lacks actual root pointer dispatch')


def require_production_locale(data):
    value = data.get('productionLocale')
    if (not isinstance(value, dict) or any(value.get(k) is not True for k in (
            'localeRoundTripRetainsWholeDraft', 'caretSelectionFocusAndSaveGuardRetained',
            'originalLocaleRestored', 'settingsUnchanged', 'sameOwnerUntilClose', 'closedCleanly'))):
        raise RuntimeError('Production locale reload lost retained input or source facts')
    states, baseline, invalid = value.get('states'), value.get('baselineWholeDraft'), value.get('invalidWholeDraft')
    if (not isinstance(states, list) or len(states) != 3 or any(not isinstance(s, dict) for s in states)
            or [s.get('phase') for s in states] != ['original', 'changed', 'restored']
            or not isinstance(baseline, dict) or set(baseline) != {'enabled','models','artwork','freshObjects'}
            or not isinstance(invalid, dict) or set(invalid) != set(baseline)
            or baseline.get('enabled') not in ('true','false')
            or invalid.get('enabled') != ('false' if baseline['enabled'] == 'true' else 'true')
            or invalid.get('models') != 'bad id'
            or any(invalid[k] != baseline[k] for k in ('artwork','freshObjects'))
            or value.get('restoredWholeDraft') != baseline
            or any(s.get('draft') != invalid or s.get('canSubmit') is not False
                   or s.get('text') != 'bad id' or s.get('caret') != 3 or s.get('selection') != 'ad'
                   or s.get('modelFocus') is not True or not s.get('generation')
                   or not s.get('language') or type(s.get('unicode')) is not bool
                   or not s.get('doneLabel') or not isinstance(s.get('fontWidths'),list)
                   or len(s['fontWidths']) != 4
                   or any(type(w) is not int or w < 0 for w in s['fontWidths']) for s in states)
            or len({s['generation'] for s in states}) != 3
            or states[0]['language'] == states[1]['language'] or states[0]['language'] != states[2]['language']
            or states[0]['unicode'] == states[1]['unicode'] or states[0]['unicode'] != states[2]['unicode']
            or states[0]['doneLabel'] == states[1]['doneLabel'] or states[0]['doneLabel'] != states[2]['doneLabel']
            or states[0]['fontWidths'] == states[1]['fontWidths'] or states[0]['fontWidths'] != states[2]['fontWidths']):
        raise RuntimeError('Production locale reload lacks actual font/language/generation or complete-draft evidence')


def require_production_operation(data):
    value = data.get('productionOperation')
    if (not isinstance(value, dict) or any(value.get(k) is not True for k in (
            'runningHandleAndDisclosureRetained', 'oneActualReloadAfterRelease',
            'sourceFileUnchanged', 'sameDraftAndOwner', 'closedCleanly'))):
        raise RuntimeError('Production operation did not retain its running handle and unchanged source')
    states = value.get('states')
    completed = value.get('completedReload')
    if (not isinstance(states, list) or len(states) != 3
            or any(not isinstance(s, dict) for s in states)
            or [s.get('phase') for s in states] != ['running', 'narrow', 'returned']
            or not states[0].get('handle')
            or any(s.get('handle') != states[0]['handle'] or s.get('state') != 'RUNNING'
                   or s.get('operation') != 'lootr_styled:reload' or s.get('holding') is not True
                   or s.get('requests') != 1 or s.get('releases') != 0
                   or s.get('nativeEntryAttempts') != 0 or s.get('technicalExpanded') is not True for s in states)
            or states[1].get('window') != '320x240'
            or states[0].get('window') != states[2].get('window')
            or states[0].get('gui') != states[2].get('gui')
            or not isinstance(completed, dict) or completed.get('handle') != states[0]['handle']
            or completed.get('operation') != 'lootr_styled:reload'
            or completed.get('hasPersistenceReceipt') is not False
            or completed.get('application') != 'APPLIED'
            or not value.get('savedRevision') or completed.get('sourceRevision') != value['savedRevision']
            or not value.get('oldGeneration') or not completed.get('generation')
            or completed['generation'] == value['oldGeneration']):
        raise RuntimeError('Production operation lost running state or truthful native application evidence')


def require_production_chooser(data, expected_choice=None):
    choice = expected_choice or dict(id='lootr_styled:vanilla', title='Inherit resource packs', query='Vanilla')
    value = data.get('productionChooser')
    if (not isinstance(value, dict) or any(value.get(k) is not True for k in (
            'searchRemovedDefaultChoice', 'queryAndInspectionSurviveWindowReflow',
            'inspectionDoesNotStage', 'sameDraftAndOwner', 'sourceFileAndGenerationUnchanged', 'closedCleanly'))):
        raise RuntimeError('Production chooser did not retain guarded search and inspection')
    states = value.get('states')
    if (not isinstance(states, list) or len(states) != 3
            or [s.get('phase') for s in states if isinstance(s, dict)] != ['inspected', 'narrow', 'returned']
            or not value.get('baselineModels') or not value.get('baselineArtwork')
            or value['baselineModels'] == 'lootr_styled:vanilla'
            or any(s.get('query') != choice['query'] or s.get('caret') != 3 or s.get('selection') != choice['query'][1:3]
                   or s.get('queryFocus') is not True or s.get('inspected') != choice['id']
                   or s.get('models') != value['baselineModels']
                   or s.get('artwork') != value['baselineArtwork'] for s in states)
            or states[1].get('window') != '320x240'
            or states[0].get('window') != states[2].get('window')
            or states[0].get('gui') != states[2].get('gui')):
        raise RuntimeError('Production chooser lost query, inspection or unchanged field evidence')
    if expected_choice and (value.get('inspectedId') != choice['id']
            or value.get('inspectedTitle') != choice['title'] or value.get('queryText') != choice['query']
            or choice['title'] not in value.get('inspectedChoiceNarration', '')):
        raise RuntimeError('Production chooser lost the declared local title or native narration')
    if (value.get('inspectionSameCaptureAcrossWindowReflow') is not True
            or value.get('inspectionNativeFieldCycle') != ['Enabled', 'Fresh Objects', 'Models', 'Artwork', 'Enabled']):
        raise RuntimeError('Production chooser lost native focused inspection order or retained capture')
    if (value.get('inspectionNativeScrollAccepted') is not True
            or type(value.get('inspectionFieldYBeforeScroll')) is not int
            or type(value.get('inspectionFieldYAfterScroll')) is not int
            or value['inspectionFieldYAfterScroll'] >= value['inspectionFieldYBeforeScroll']
            or type(value.get('inspectionComparisonCaptureDraws')) is not int
            or value['inspectionComparisonCaptureDraws'] < 4
            or value.get('inspectionComparison', {}).get('field') != 'enabled'
            or value['inspectionComparison'].get('baseline') != '"true"'
            or value['inspectionComparison'].get('draft') != '"true"'
            or value['inspectionComparison'].get('baselineCaption') != 'On'
            or value['inspectionComparison'].get('draftCaption') != 'On'
            or value['inspectionComparison'].get('baselineCanonical') != 'true'
            or value['inspectionComparison'].get('draftCanonical') != 'true'
            or type(value['inspectionComparison'].get('effectiveAvailable')) is not bool):
        raise RuntimeError('Production chooser lacks actual inspection scroll/draw comparison evidence')
    frames = value.get('inspectionScrollFrames')
    if (not isinstance(frames, list) or len(frames) != 4
            or [f.get('image') for f in frames if isinstance(f, dict)] != [0, 1, 2, 3]
            or any(type(f.get('completedDraws')) is not int or f['completedDraws'] < 4
                   or type(f.get('fieldY')) is not int for f in frames)
            or not frames[0]['fieldY'] > frames[1]['fieldY'] > frames[2]['fieldY'] > frames[3]['fieldY']):
        raise RuntimeError('Production chooser lacks sequential native inspection scroll frames')
    require_unresolved_chooser(value, choice)
    require_workspace_navigation(value.get('workspaceNavigation'))
    require_single_location_narration(value.get('workspaceNavigation'))


def require_unresolved_chooser(value, choice):
    states = value.get('unresolvedStates')
    if (value.get('unresolvedManualIdSurvivesWindowReflow') is not True
            or not isinstance(states, list) or len(states) != 3
            or [s.get('phase') for s in states if isinstance(s, dict)] != ['missing', 'narrow', 'returned']
            or any(s.get('query') != choice['query'] or s.get('caret') != 3
                   or s.get('selection') != choice['query'][1:3]
                   or s.get('inspected') != 'missing:preview_fixture'
                   or s.get('manualCaret') != 3 or s.get('manualSelection') != 'is'
                   or s.get('manualFocus') is not True or s.get('queryFocus') is not False
                   or s.get('useSelectionActive') is not False or s.get('sourceDetailsOpen') is not True
                   or s.get('models') != value['baselineModels']
                   or s.get('artwork') != value['baselineArtwork']
                   or 'Unknown reference' not in s.get('narration', '')
                   or 'Reference is not present in this complete index' not in s.get('narration', '')
                   for s in states)
            or states[1].get('window') != '320x240'
            or states[0].get('window') != states[2].get('window')
            or states[0].get('gui') != states[2].get('gui')
            or len({s['narration'] for s in states}) != 1):
        raise RuntimeError('Production chooser lost unresolved manual input, disclosure or admission guard')


def require_workspace_navigation(value):
    if (not isinstance(value, dict) or value.get('query') != 'Models'
            or value.get('caret') != 3 or value.get('selectionIndex') != 1
            or value.get('initialFilter') != 'ALL'
            or not value.get('changedFilter') or value['changedFilter'] == 'ALL'
            or not isinstance(value.get('expandedCount'), int) or value['expandedCount'] < 0
            or not value.get('narrowGui')
            or any(value.get(k) is not True for k in (
                'bookmarkRestoresNativeQueryFilterAndFocus',
                'bookmarkStateSurvivesActualWindowRoundTrip', 'nativeCategoriesDrawerOpened',
                'queryExplicitlyRefocusedInDrawer',
                'sameOwnerDraftSourceAndGeneration'))):
        raise RuntimeError('Production chooser lost native workspace bookmark state')
    targets = value.get('upTargets')
    if (not isinstance(targets, list) or not 1 <= len(targets) <= 8
            or any(not isinstance(t, dict) or not t.get('attempt') or not t.get('target')
                   or t.get('outcome') != 'REVEALED' for t in targets)
            or targets[-1].get('kind') != 'Home'
            or len({t['attempt'] for t in targets}) != len(targets)):
        raise RuntimeError('Production chooser lost identified parent-navigation evidence')
    names = ['Home', 'Settings', 'Appearance', 'Profile selection']
    visits = value.get('ancestorKeyboardVisits')
    if (not isinstance(visits, list) or len(visits) != len(names) or len(targets) != len(names)
            or any(not isinstance(v, dict) or v.get('name') != name
                   or not isinstance(v.get('narration'), str)
                   or not isinstance(v.get('locationNarration'), str)
                   or name not in v.get('narration', '')
                   or any(label not in v.get('locationNarration', '') for label in [*names, 'Models'])
                   or v.get('sameRootOwnerAndDraft') is not True
                   or v.get('expectedTarget') != targets[-1-index]['target']
                   or v.get('actualTarget') != v.get('expectedTarget')
                   for index, (name, v) in enumerate(zip(names, visits)))):
        raise RuntimeError('Production chooser lost native ancestor-menu keyboard evidence')


def require_single_location_narration(value):
    # This fixture uses the English breadcrumb declared by the actual production hierarchy.
    # Keep writing acceptance separate from the functional keyboard/target checks above.
    path = 'Home / Settings / Appearance / Profile selection / Models'
    visits = value.get('ancestorKeyboardVisits') if isinstance(value, dict) else None
    if (not isinstance(visits, list) or len(visits) != 4
            or any(not isinstance(v, dict) or not isinstance(v.get('locationNarration'), str)
                   or v['locationNarration'].count(path) != 1 for v in visits)):
        raise RuntimeError('Production chooser must narrate the complete Location path exactly once')


def require_production_failure(data):
    value = data.get('productionFailure')
    if (not isinstance(value, dict) or any(value.get(k) is not True for k in (
            'specificDomainRefusal', 'failedPreparationLeavesNoGraphic', 'readableFailureCause',
            'failedDraftRetained', 'explicitRecoveryDrawAndRelease',
            'sourceFileAndGenerationUnchanged', 'closedCleanly'))
            or value.get('failureState') != 'REFUSED'
            or 'lootr_styled.preview.tint_unavailable' not in value.get('failureCodes', [])
            or value.get('requests') != 2
            or not value.get('expectedFailureMessage')
            or value['expectedFailureMessage'] not in value.get('failureFeedback', '')
            or any(type(value.get(k)) is not int or value[k] != 0 for k in (
                'nativeBytes', 'nativeResources', 'sceneBytes', 'sceneResources'))):
        raise RuntimeError('Production preview failure lost its domain cause, draft, recovery or release')


def require_filtered_actions(data):
    value = data.get('productionInput', {}).get('filteredActions')
    if (not isinstance(value, dict) or value.get('query') != 'Vanilla'
            or any(value.get(k) is not True for k in ('hiddenModelAndArtworkControls',
                'wholeDocumentDefaultsAndUndo', 'wholeDocumentRedoAndReloadSaved', 'sameOwnerAndNoWrite', 'searchRemovedDefaultChoice',
                'dirtyReloadRequiresReview', 'resolvedSavedSourceWithoutSave'))):
        raise RuntimeError('Filtered document actions lack actual hidden-field evidence')
    original = data['productionInput'].get('baselineWholeDraft')
    staged = dict(enabled='false', models='lootr_styled:vanilla', artwork='lootr_styled:vanilla', freshObjects='OFF')
    defaults = dict(enabled='true', models='lootr_styled:default', artwork='lootr_styled:default', freshObjects='AUTO')
    if (value.get('stagedWholeDraft') != staged or value.get('undoneWholeDraft') != staged
            or value.get('defaultWholeDraft') != defaults
            or not isinstance(original, dict) or set(original) != set(defaults)
            or value.get('restoredWholeDraft') != original
            or value.get('redoneWholeDraft') != defaults
            or value.get('redoUndoneWholeDraft') != staged
            or value.get('setupRedoneWholeDraft') != staged
            or value.get('dirtyReloadRetainedWholeDraft') != staged
            or not isinstance(value.get('nativeReloadChoices'), dict)
            or set(value['nativeReloadChoices']) != set(defaults)
            or any('Observed saved value' not in str(choice) for choice in value['nativeReloadChoices'].values())
            or value.get('reloadedWholeDraft') != original
            or type(value.get('reloadSavedAdditionalStoreReads')) is not int
            or value['reloadSavedAdditionalStoreReads'] < 1):
        raise RuntimeError('Filtered document actions omitted or changed hidden draft values')


def require_production_input(data):
    value = data.get('productionInput')
    if (not isinstance(value, dict) or any(value.get(key) is not True for key in (
            'invalidInputReflowKeepsWholeDraft', 'invalidInputReflowKeepsCaretSelectionFocus',
            'repairRestoresOriginalValuesWithoutSaving', 'settingsUnchanged',
            'resourceGenerationUnchanged', 'sameOwnerUntilClose', 'closedCleanly'))):
        raise RuntimeError('Production input did not retain and repair the actual guarded draft')
    states = value.get('states')
    draft = value.get('invalidWholeDraft')
    baseline = value.get('baselineWholeDraft')
    if (not isinstance(states, list) or len(states) != 3
            or not isinstance(draft, dict) or set(draft) != {'enabled', 'models', 'artwork', 'freshObjects'}
            or draft.get('models') != 'bad id'
            or not isinstance(baseline, dict) or set(baseline) != set(draft)
            or baseline.get('enabled') not in ('true', 'false')
            or draft.get('enabled') != ('false' if baseline['enabled'] == 'true' else 'true')
            or any(draft[k] != baseline[k] for k in ('artwork', 'freshObjects'))
            or value.get('restoredWholeDraft') != baseline
            or [s.get('phase') for s in states if isinstance(s, dict)] != ['invalid', 'narrow', 'returned']
            or any(s.get('draft') != draft or s.get('canSubmit') is not False
                   or s.get('text') != 'bad id' or s.get('caret') != 3
                   or s.get('selection') != 'ad' or s.get('modelFocus') is not True for s in states)
            or states[1].get('window') != '320x240'
            or states[0].get('window') != states[2].get('window')
            or states[0].get('gui') != states[2].get('gui')
            or type(value.get('editToInvalidGuardNanos')) is not int
            or value['editToInvalidGuardNanos'] < 0):
        raise RuntimeError('Production input lost actual window, draft, caret or selection evidence')


def require_effect_captures(fixture):
    for name in EFFECT_CAPTURES:
        path = fixture / (name + '.png')
        if not path.is_file() or not path.stat().st_size:
            raise RuntimeError(f'Production effects capture is missing or empty: {path}')


def require_runtime_artifacts(data, fixture, semantic_viewport=False, motion_comparison=False):
    expected = {
        'lootr_styled': ('design/inherent/lootr_styled/ResourceId.class',
                         'design/inherent/lootr_styled/client/ClientRuntime.class',
                         'design/inherent/lootr_styled/client/StylePreferences.class'),
        'reform': ('design/inherent/reform/minecraft/client/ClientFileSettings.class',
                   'design/inherent/reform/minecraft/client/ClientEditingWorkflow.class',
                   'design/inherent/reform/minecraft/client/ClientGraphicHost.class'),
    }
    if semantic_viewport:
        expected['reform'] += VIEWPORT_REFORM_WITNESSES
    if motion_comparison:
        expected['lootr_styled'] += MOTION_STYLED_WITNESSES
        expected['reform'] += MOTION_REFORM_WITNESSES
    facts = data.get('runtimeArtifacts')
    if not isinstance(facts, dict) or set(facts) != set(expected):
        raise RuntimeError('Loaded runtime artifacts must identify exactly Styled and re:form')
    for mod, members in expected.items():
        row = facts[mod]
        relative = f'runtime-artifacts/{mod}.jar'
        if (not isinstance(row, dict) or row.get('copy') != relative
                or not isinstance(row.get('path'), str) or not row['path']
                or type(row.get('bytes')) is not int or not 0 < row['bytes'] <= 64 * 1024 * 1024):
            raise RuntimeError(f'Loaded runtime archive has invalid identity or size: {mod}')
        copied = fixture / relative
        if (copied.parent.is_symlink() or copied.is_symlink() or not copied.is_file()
                or copied.stat().st_size != row['bytes'] or digest(copied) != row.get('sha256')):
            raise RuntimeError(f'Loaded runtime archive copy/hash differs: {mod}')
        witnesses = row.get('witnesses')
        if (not isinstance(witnesses, list) or len(witnesses) != len(members)
                or any(not isinstance(w, dict) or w.get('member') != name
                       or w.get('resourceMatchesArchive') is not True
                       or not isinstance(w.get('resource'), str) or not w['resource']
                       for w, name in zip(witnesses, members))):
            raise RuntimeError(f'Loaded runtime class-resource witnesses differ: {mod}')
        try:
            with zipfile.ZipFile(copied) as archive:
                for witness in witnesses:
                    item = archive.getinfo(witness['member'])
                    if not 0 < item.file_size <= 4 * 1024 * 1024:
                        raise RuntimeError(f'Loaded runtime class exceeds fixture allowance: {mod}')
                    with archive.open(item) as source:
                        content = source.read(4 * 1024 * 1024 + 1)
                    if len(content) != item.file_size:
                        raise RuntimeError(f'Loaded runtime class size differs: {mod}/{item.filename}')
                    actual = hashlib.sha256(content).hexdigest()
                    if actual != witness.get('sha256'):
                        raise RuntimeError(f'Loaded runtime class hash differs: {mod}/{item.filename}')
        except (OSError, KeyError, zipfile.BadZipFile) as error:
            raise RuntimeError(f'Loaded runtime archive cannot supply its classes: {mod}') from error


def require_composed_branches(data, motion=False):
    value = data.get('composedBranches')
    flags = ('automaticAppliedA', 'equalCandidateHidden', 'invalidCandidateKeepsAppliedA',
             'differentCandidateDrawable', 'repairedEqualityRetiresB', 'sameEditorAndSource',
             'allFinalLedgersZero', 'complete', 'duplicateTooltipAbsent',
             'plainWheelUnconsumedAndCameraUnchanged')
    if (not isinstance(value, dict) or value.get('scope') != 'original-owner-composed-branches13'
            or any(value.get(key) is not True for key in flags)
            or not isinstance(value.get('appliedRequest'), str) or not value['appliedRequest']
            or not isinstance(value.get('appliedGeneration'), str) or not value['appliedGeneration']
            or not isinstance(value.get('appliedNarration'), str)
            or not isinstance(value.get('candidateNarration'), str)
            or 'applied' not in value['appliedNarration'].lower()
            or 'preview' not in value['candidateNarration'].lower()):
        raise RuntimeError('Composed branches lost original applied ownership, narration, or retirement')
    for key, maximum in [('peakNativeBytes', 128 << 20), ('peakNativeResources', 256),
                         ('peakInputBytes', 16 << 20), ('peakOutputBytes', 32 << 20)]:
        if type(value.get(key)) is not int or not 0 < value[key] <= maximum:
            raise RuntimeError('Composed branches exceeded or omitted aggregate accounting')
    rows = value.get('states')
    if (not isinstance(rows, list) or any(not isinstance(row, dict) for row in rows)
            or [row.get('phase') for row in rows] != ['current', 'invalid', 'different', 'restored']):
        raise RuntimeError('Composed branches lack the complete invalid/repair transition')
    for row in rows:
        branches = row.get('branches')
        if (not isinstance(branches, list) or len(branches) != 2
                or any(not isinstance(b, dict) for b in branches)):
            raise RuntimeError('Composed branch ownership differs')
        by_role = {b.get('role'): b for b in branches}
        if set(by_role) != {'BASELINE', 'CANDIDATE'}:
            raise RuntimeError('Composed branch roles differ')
        a, b = by_role['BASELINE'], by_role['CANDIDATE']
        if (a.get('key') != 'current' or a.get('kind') != 'LOADED'
                or a.get('provider') != 'lootr_styled:applied_preview'
                or a.get('request') != value['appliedRequest']
                or a.get('resources') != value['appliedGeneration']
                or a.get('host') != 'READY' or a.get('visibility') != 'DRAWABLE'
                or b.get('key') != 'selected'):
            raise RuntimeError('Editing B replaced or withdrew the applied A')
        if row['phase'] in ('current', 'restored'):
            if b.get('visibility') != 'EQUAL_HIDDEN':
                raise RuntimeError('Equivalent B was not hidden and retired')
        elif row['phase'] == 'invalid':
            if b.get('host') == 'READY' or b.get('visibility') == 'DRAWABLE':
                raise RuntimeError('Invalid B remained drawable')
        elif (b.get('host') != 'READY' or b.get('visibility') != 'DRAWABLE'
              or not isinstance(b.get('kind'), str) or not b['kind'] or b['kind'] == 'LOADED'
              or not isinstance(b.get('request'), str) or not b['request']
              or b.get('resources') != value['appliedGeneration']):
            raise RuntimeError('Different B lacks its original validated source')
    names = ('composition-current', 'composition-invalid', 'composition-selected', 'composition-restored')
    if motion:
        names += ('chest-motion-closed', 'chest-motion-opening', 'chest-motion-open', 'chest-motion-pair')
    if 'responsiveLayouts' in value or 'responsiveAppearanceRetained' in value:
        if not motion:
            raise RuntimeError('Responsive Appearance requires the original motion journey')
        require_responsive_appearance(value)
        names += ('comparison-layout-wide', 'comparison-layout-narrow', 'comparison-layout-returned')
    require_capture_frames(value.get('frames'), names)


def require_responsive_appearance(value):
    rows = value.get('responsiveLayouts')
    if (value.get('responsiveAppearanceRetained') is not True
            or not isinstance(rows, list) or len(rows) != 3
            or any(not isinstance(row, dict) or row.get('name') != name
                   for row, name in zip(rows, ('wide', 'narrow', 'returned')))):
        raise RuntimeError('Responsive Appearance lacks its complete retained-owner journey')
    for row in rows:
        if (any(type(row.get(k)) is not int or row[k] <= 0 for k in ('width', 'height'))
                or any(row.get(k) is not True for k in ('sameRequests', 'sameCamera', 'sameWidgets', 'focused'))
                or row.get('caret') != 3):
            raise RuntimeError('Responsive Appearance lost source, camera, widget, or input ownership')
        for key in ('a', 'b', 'models', 'artwork'):
            box = row.get(key)
            if (not isinstance(box, dict) or any(type(box.get(k)) is not int
                    for k in ('x', 'y', 'width', 'height')) or box['width'] <= 0 or box['height'] <= 0):
                raise RuntimeError('Responsive Appearance lacks measured control bounds')
        a, b, models, artwork = (row[k] for k in ('a', 'b', 'models', 'artwork'))
        if (not 195 <= a['height'] <= 324 or not 195 <= b['height'] <= 324
                or a['x'] != b['x'] or a['y'] + a['height'] >= b['y']):
            raise RuntimeError('Responsive Appearance lost its 75-percent-height vertical pair')
        if (row.get('selectorsStacked') is not True or models['x'] != artwork['x']
                or models['y'] + models['height'] >= artwork['y']):
            raise RuntimeError('Models and Artwork were not vertically ordered')
        if row['name'] == 'wide':
            selected_width = a['x'] - models['x'] - 12
            share = selected_width / (selected_width + a['width'])
            reported = row.get('selectionShare')
            if (type(reported) not in (int, float) or not math.isfinite(reported)
                    or abs(share - reported) > .000001 or not .27 <= share <= .33):
                raise RuntimeError('Appearance lost its measured 30/70 wide preference')
        if (row['name'] == 'wide' and max(models['x'] + models['width'], artwork['x'] + artwork['width']) > a['x']
                or row['name'] == 'narrow' and a['y'] < max(models['y'] + models['height'], artwork['y'] + artwork['height'])):
            raise RuntimeError('Responsive Appearance did not fit columns or restore the compact arrangement')


def require_composed_motion(data, quiet_equal=False):
    require_composed_branches(data, motion=True)
    value = data['composedBranches']
    if quiet_equal and (value.get('quietEqualNarration') is not True
                        or 'same prepared inputs' in value.get('initialNarration', '').lower()):
        raise RuntimeError('Equal previews retained their redundant explanation')
    flags = ('pausedPaintDoesNotAdvance', 'nativePlayAndPause', 'originalProjectedScrub', 'scrubOldPortRetired',
             'animatedPairSharesPhase', 'animatedPairDrawn', 'animatedEqualityRetiresB', 'animationComplete')
    if any(value.get(key) is not True for key in flags):
        raise RuntimeError('Chest playback did not complete original controls and retirement')
    rows = value.get('motion')
    names = ('initial', 'opening', 'open', 'paused', 'scrub-projected', 'animated-pair', 'animated-equal')
    if (not isinstance(rows, list) or len(rows) != len(names)
            or any(not isinstance(row, dict) for row in rows)
            or [row.get('step') for row in rows] != list(names)):
        raise RuntimeError('Chest playback lacks the full sampled transition')
    previous = -1
    for row in rows:
        phase = row.get('installedPhase')
        ports = row.get('ports')
        expected = {'current', 'selected'} if row['step'] == 'animated-pair' else {'current'}
        if (type(phase) is not int or phase < previous or row.get('admittedPhase') != phase
                or row.get('pending') is not False or type(row.get('frame')) is not int
                or row['frame'] < 0 or type(row.get('playing')) is not bool
                or any(type(row.get(key)) not in (int, float) or not math.isfinite(row[key])
                       or not 0 <= row[key] <= 1 for key in ('blend', 'lid'))
                or not isinstance(ports, list) or len(ports) != len(expected)
                or any(not isinstance(port, dict) for port in ports)
                or {port.get('key') for port in ports} != expected
                or any(port.get('installed') != phase or type(port.get('submitted')) is not int
                       or not -1 <= port['submitted'] <= phase
                       or port.get('closed') is not False or not port.get('request') for port in ports)):
            raise RuntimeError('Chest playback has stale, divergent, or uninstalled frame members')
        previous = phase
    by_step = dict(zip(names, rows))
    # Installation and actual native draw submission are different observations. A newly
    # installed phase may be newer than the last completed draw, but both visible panes must
    # have submitted the same nonnegative phase in the captured pair.
    submitted = [port['submitted'] for port in by_step['animated-pair']['ports']]
    if submitted[0] < 0 or len(set(submitted)) != 1:
        raise RuntimeError('The paired chest preparation was not drawn at one shared phase')
    if (by_step['initial']['playing'] or by_step['initial']['lid'] != 0
            or not by_step['opening']['playing'] or not 0 < by_step['opening']['lid'] < 1
            or not by_step['open']['playing'] or by_step['open']['lid'] != 1
            or by_step['paused']['playing'] or by_step['scrub-projected']['playing']
            or not by_step['animated-pair']['playing']):
        raise RuntimeError('Chest playback lost its paused or actual intermediate pose')
    proposal, released = value.get('scrubSecond', {}), value.get('scrubReleased', {})
    if (proposal.get('gesture') is not True or released.get('gesture') is not False
            or any(type(row.get(key)) not in (int, float) or not math.isfinite(row[key])
                   for row in (proposal, released) for key in ('accepted', 'displayed'))
            or proposal['accepted'] == proposal['displayed']
            or abs(proposal['displayed'] - by_step['scrub-projected']['lid']) > .00001
            or abs(released['displayed'] - released['accepted']) > .00001):
        raise RuntimeError('Chest scrubbing bypassed original projected-versus-accepted ownership')
    if data.get('mode') == 'fresh':
        facts = by_step['initial'].get('facts', [])
        if not any(f.get('id') == 'lootr_styled:preview/rig_motion'
                   and f.get('value', '').startswith('Isolated supported expressions') for f in facts):
            raise RuntimeError('Fresh playback did not identify admitted rig evaluation')


def require_production_effects(data):
    value = data.get('productionEffects')
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in ('saveOnlyDoesNotReload',
                'confirmedSaveSurvivesFailedReload', 'retryUsesSavedRevisionWithoutPersistence',
                'retryPreservesSavedFileIdentity', 'originalSavedValuesRestored',
                'failedDisclosurePreservesHandleFileAndEffects',
                'retryDisclosurePreservesHandleFileAndEffects',
                'routineTraceTechnical', 'resourceInspectionKeepsTraceVisible',
                'sameOwnerAndRoot', 'closedCleanly', 'allFinalLedgersZero'))
            or type(value.get('injectedFailures')) is not int or value['injectedFailures'] != 1):
        raise RuntimeError('Production effects did not retain the save, retry and restored owner')
    failed, retry = value.get('failedSaveReload', {}), value.get('retryReload', {})
    if (not isinstance(failed, dict) or not isinstance(retry, dict)
            or failed.get('hasPersistenceReceipt') is not True or failed.get('persistence') != 'SAVED'
            or failed.get('application') != 'FAILED' or failed.get('code') != 'NATIVE_FAILURE'
            or not failed.get('savedRevision') or failed['savedRevision'] != failed.get('sourceRevision')
            or retry.get('hasPersistenceReceipt') is not False or retry.get('application') != 'APPLIED'
            or retry.get('sourceRevision') != failed['savedRevision']
            or not retry.get('generation') or not failed.get('handle') or not retry.get('handle')
            or failed.get('operation') != 'lootr_styled:save_reload'
            or retry.get('operation') != 'lootr_styled:retry'
            or retry.get('handle') == failed.get('handle')):
        raise RuntimeError('Production effects lost confirmed persistence or matching retry facts')
    inspection = value.get('resourceInspection')
    if (not isinstance(inspection, dict)
            or retry.get('technicalDetails') is not True
            or type(retry.get('detailCount')) is not int or retry['detailCount'] <= 0
            or retry.get('matchesCurrentResourceTrace') is not True
            or inspection.get('technicalDetails') is not False
            or type(inspection.get('detailCount')) is not int or inspection['detailCount'] <= 0
            or inspection.get('matchesCurrentResourceTrace') is not True
            or inspection.get('hasPersistenceReceipt') is not False
            or inspection.get('operation') != 'lootr_styled:details'
            or inspection.get('sourceRevision') != retry['sourceRevision']
            or inspection.get('generation') != retry['generation']):
        raise RuntimeError('Production effects changed trace visibility or resource inspection facts')
    require_production_cancellation(value.get('cancellation'))


def require_production_preparation(data):
    value = data.get('productionPreparation')
    if (not isinstance(value, dict)
            or any(value.get(k) is not True for k in ('settingsUnchanged', 'savedFileIdentityUnchanged',
                'draftRetainedUntilClose', 'closedWorkflowDiscardsLateResult', 'localProfileFilesUnchanged', 'resourceGenerationPreservedOutsideReload'))
            or type(value.get('actualResourceReloads')) is not int or value['actualResourceReloads'] != 1
            or type(value.get('requests')) is not int or value['requests'] != 7
            or any(type(value.get(k)) is not int or value[k] != 0 for k in ('nativeBytes', 'sceneBytes'))):
        raise RuntimeError('Production preparation lost actual source, request, or retirement facts')
    rows = value.get('cases')
    if not isinstance(rows, list) or [r.get('case') for r in rows if isinstance(r, dict)] != ['cancel', 'reload', 'hidden-return', 'close']:
        raise RuntimeError('Production preparation lost its four actual controls')
    for row in rows:
        if (any(row.get(k) is not True for k in ('workerEntered', 'heldWithoutObsoleteDraw', 'workerExited'))
                or not isinstance(row.get('workerThread'), str) or not row['workerThread']
                or not isinstance(row.get('operation'), str) or not row['operation']
                or row.get('terminalState') not in ('CANCELLED', 'REFUSED', 'CLOSED')):
            raise RuntimeError('Production preparation accepted obsolete or unentered work')
        if row['case'] != 'close' and (row.get('terminalBeforeWorkerExit') is not False
                or row.get('explicitRecoveryDrawn') is not True or row.get('recoveryReleased') is not True):
            raise RuntimeError('Production preparation skipped draining or explicit recovery')
    if (rows[0].get('nativeCancellationRequested') is not True
            or rows[1].get('generationBefore') == rows[1].get('generationAfter')
            or not rows[1].get('generationAfter')
            or rows[1].get('recoveryGeneration') != rows[1]['generationAfter']
            or rows[2].get('returnDoesNotPrepare') is not True):
        raise RuntimeError('Production preparation lost actual reload or retained-task recovery')


def require_production_cancellation(value):
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in (
                'requestRetainsPendingWork', 'escapeReturnsWithoutCancellingOwner',
                'pendingWorkPreventsWorkspaceClose', 'confirmedSaveAndUnknownApplication',
                'cancellationRequested', 'terminalPendingNoticeCleared', 'pendingReloadActionsBlocked', 'retryPreservesSavedFileIdentity',
                'originalSavedValuesRestored'))
            or not isinstance(value.get('pendingCloseNarration'), str)
            or 'Wait for pending operations' not in value['pendingCloseNarration']
            or not isinstance(value.get('terminalNarration'), str)
            or 'Wait for pending operations' in value['terminalNarration']
            or 'Settings saved; reload outcome unknown' not in value['terminalNarration']
            or type(value.get('nativeReloads')) is not int or value['nativeReloads'] != 3):
        raise RuntimeError('Production cancellation lost pending work, close guards, or restoration')
    cancelled = value.get('cancelledSaveReload')
    retry = value.get('retryAfterCancellation')
    restored = value.get('restoredSaveReload')
    if (any(not isinstance(row, dict) for row in (cancelled, retry, restored))
            or cancelled.get('operation') != 'lootr_styled:save_reload'
            or cancelled.get('hasPersistenceReceipt') is not True
            or cancelled.get('persistence') != 'SAVED'
            or cancelled.get('application') != 'UNKNOWN' or cancelled.get('code') != 'CANCELLED'
            or not cancelled.get('savedRevision')
            or cancelled['savedRevision'] != cancelled.get('sourceRevision')
            or retry.get('operation') != 'lootr_styled:retry'
            or retry.get('hasPersistenceReceipt') is not False
            or retry.get('application') != 'APPLIED'
            or retry.get('sourceRevision') != cancelled['savedRevision']
            or not value.get('publishedGenerationAfterCancellation') or not retry.get('generation')
            or retry['generation'] == value['publishedGenerationAfterCancellation']
            or not cancelled.get('handle') or not retry.get('handle')
            or cancelled['handle'] == retry['handle']
            or restored.get('operation') != 'lootr_styled:save_reload'
            or restored.get('hasPersistenceReceipt') is not True
            or restored.get('persistence') != 'SAVED' or restored.get('application') != 'APPLIED'
            or not restored.get('savedRevision')
            or restored['savedRevision'] != restored.get('sourceRevision')
            or not restored.get('generation') or restored['generation'] == retry['generation']):
        raise RuntimeError('Production cancellation lost confirmed persistence or uncertain/retried application')
    if value.get('detailsRetainSameOutcome') is not True:
        raise RuntimeError('Production cancellation lost its retained details outcome')
    require_capture_frames(value.get('captureFrames'))


def require_capture_frames(rows, names=None):
    names = names or ('production-effects-cancel-pending', 'production-effects-cancelled',
             'production-effects-cancelled-details')
    if (not isinstance(rows, list) or len(rows) != len(names)
            or any(not isinstance(row, dict) or row.get('name') != name
                   or row.get('expectedRootDrawn') is not True
                   or row.get('expectedScreen') != 'design.inherent.reform.minecraft.client.ClientEditingWorkflow$Overview'
                   or any(type(row.get(key)) is not int or row[key] < 1
                          for key in ('baselineRootDraw', 'requestedRootDraw', 'requestedLoop', 'completedLoop'))
                   or row['requestedRootDraw'] - row['baselineRootDraw'] < 4
                   or row['requestedLoop'] < row['requestedRootDraw']
                   or row['completedLoop'] < row['requestedLoop']
                   for row, name in zip(rows, names))):
        raise RuntimeError('Capture lacks expected-root draw and completed native-loop evidence')


def require_production_close(data):
    value = data.get('productionClose')
    releases = value.get('releases') if isinstance(value, dict) else None
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in ('sameRootDecision',
                'reviewChooserKeepsProfilesContext', 'closeReviewCapturesSameDraft', 'reviewReturnRetainsOwner',
                'keepEditingRetainsDraft', 'noAutomaticPreparation', 'discardClosesOwner',
                'freshOwnerUsesSavedChoice', 'settingsUnchanged', 'resourceGenerationUnchanged'))
            or type(value.get('explicitPreparations')) is not int
            or value['explicitPreparations'] != 2
            or any(type(value.get(key)) is not int or value[key] != 0
                   for key in ('releasedNativeBytes', 'releasedSceneBytes'))
            or not isinstance(releases, list) or len(releases) != 2
            or any(not isinstance(row, dict) or row.get('released') is not True
                   or row.get('releaseFailed') is not False
                   or any(type(row.get(key)) is not int or row[key] != 0
                          for key in ('outstandingUses', 'nativeBytes', 'sceneBytes'))
                   for row in releases)):
        raise RuntimeError('Production close/review/keep/discard did not preserve its draft and release graphics')


def require_production_viewport(data):
    value = data.get('productionViewport')
    if (not isinstance(value, dict)
            or any(value.get(key) is not True for key in ('cameraControlsReuseGraphic',
                'realWindowReflowRetainsSceneAndInput', 'settingsUnchanged',
                'resourceGenerationUnchanged', 'releaseCompleted'))
            or any(type(value.get(key)) is not int or value[key] != 0
                   for key in ('releasedNativeBytes', 'releasedSceneBytes'))
            or [row.get('phase') for row in value.get('frames', [])]
                   != ['prepared', 'rotated', 'zoomed', 'reset', 'narrow', 'returned']):
        raise RuntimeError('Production camera/window checks did not complete with actual release')


def require_production_cost(data):
    value = data.get('productionViewport', {}).get('cost')
    if (not isinstance(value, dict) or value.get('acceptedInputCharacters') != 256
            or value.get('explicitPreparations') != 4
            or any(value.get(k) is not True for k in ('noImplicitPreparationDuringInputSearch',
                'noAutomaticPreparationOnReturn', 'noUnexplainedTrackedRetention',
                'retirementAfterEveryCycle', 'sameOwnerDraftAndSource'))
            or any(type(value.get(k)) is not int or value[k] < 0 for k in (
                'nativeExtremeInputCallNanos','nativeOrdinaryInputCallNanos','nativeQueryInputCallNanos',
                'nativeSearchActionCallNanos','searchToFilteredChoiceObservedNanos'))
            or any(type(value.get(k)) is not int or value[k] <= 0 for k in (
                'nativeBudgetBytes','outputBudgetBytes','resourceBudget'))):
        raise RuntimeError('Production costs lack actual bounded input/search/preparation facts')
    times, rows, paints = value.get('prepareToFirstDrawObservedNanos'), value.get('cycles'), value.get('uiCallbacks')
    phases = ['accepted-extreme-id','ordinary-id-restoration','profile-search','preview-cycle-1',
              'returned-profile-1','preview-cycle-2','returned-profile-2','preview-cycle-3',
              'returned-profile-3','preview-cycle-4']
    if (not isinstance(times,list) or len(times)!=4 or any(type(t) is not int or t<0 for t in times)
            or not isinstance(rows,list) or len(rows)!=4 or any(not isinstance(r,dict) for r in rows)
            or not isinstance(paints,list) or len(paints)!=len(phases) or any(not isinstance(p,dict) for p in paints)
            or [p.get('phase') for p in paints]!=phases):
        raise RuntimeError('Production costs have incomplete actual phases or repeated cycles')
    for i,row in enumerate(rows,1):
        if (row.get('cycle')!=i or row.get('providerEntries')!=i or row.get('released') is not True
                or any(type(row.get(k)) is not int or row[k]!=0 for k in ('releasedNativeBytes',
                    'releasedSceneBytes','releasedNativeResources','releasedSceneResources','outstandingUses'))
                or any(type(row.get(k)) is not int or row[k]<=0 for k in ('nativePeakBytes','scenePeakBytes',
                    'nativePeakResources','scenePeakResources','drawWidth','drawHeight'))
                or row['nativePeakBytes']>value['nativeBudgetBytes'] or row['scenePeakBytes']>value['outputBudgetBytes']
                or max(row['nativePeakResources'],row['scenePeakResources'])>value['resourceBudget']):
            raise RuntimeError('Production costs retained allocations or exceeded declared bounds')
    for paint in paints:
        metrics=[paint.get(k) for k in ('callbackWallMinNanos','callbackWallMedianNanos','callbackWallP95Nanos','callbackWallMaxNanos')]
        if (type(paint.get('samples')) is not int or not 8<=paint['samples']<=256
                or any(type(n) is not int or n<0 for n in metrics) or metrics!=sorted(metrics)
                or paint.get('providerEntriesInCallback')!=0 or paint.get('resourceContentLookupsInCallback')!=0
                or any(type(paint.get(k)) is not int or paint[k]<0 for k in (
                    'resourceManagerCallsInCallback','packMetadataReadsInCallback','resourceContentLookupsInCallback'))
                or paint['resourceManagerCallsInCallback'] != paint['packMetadataReadsInCallback'] + paint['resourceContentLookupsInCallback']):
            raise RuntimeError('Production costs lack bounded UI callback samples without preparation/lookups')


def require_preview_combinations(data, fixture):
    path = fixture / 'lootr-styled-combinations-report.json'
    result = data.get('previewCombinations')
    if (not isinstance(result, dict) or result.get('complete') is not True
            or result.get('failures') != 0 or result.get('settingsUnchanged') is not True
            or not path.is_file() or json.loads(path.read_text()) != result):
        raise RuntimeError('Preview combinations did not complete; inspect the retained reports')
    ids = ('lootr_styled:default', 'lootr_styled:vanilla')
    expected = {(m, a, c, l, o) for m in ids for a in ids for c, l, o in PREVIEW_SUBJECTS}
    rows = result.get('rows', [])
    actual = {(r.get('models'), r.get('artwork'), r.get('container'), r.get('looted'), r.get('open')) for r in rows}
    if len(rows) != len(expected) or actual != expected:
        raise RuntimeError('Preview combinations are incomplete or duplicated')
    for row in rows:
        if (row.get('state') != 'READY' or row.get('drawn') is not True
                or row.get('retired') is not True or row.get('prepared', {}).get('aoTriangles') != 0):
            raise RuntimeError('Preview combinations did not draw and retire every selection')


def require_preview_authority(data):
    result = data.get('previewAuthority')
    positive = ('actualWriteDenied', 'readOnlyDomainDraw', 'permissionLossRetiresReadyLease',
                'revokedReadRequestRefused', 'permissionLossWaitsForEnteredWork',
                'revokedEnteredOutputDiscarded', 'retiredEditorExecutorCannotBlockGpuRelease',
                'testAndRuntimeSettingsUnchanged', 'oldExecutorActuallyRejects')
    if (not isinstance(result, dict) or any(result.get(key) is not True for key in positive)
            or type(result.get('pendingUsesAtEditorRetirement')) is not int
            or result['pendingUsesAtEditorRetirement'] < 1
            or result.get('unexpectedStoppedExecutorSubmissions') != 0
            or result.get('preparations') != 3
            or result.get('revokedTerminal') not in ('CANCELLED', 'REFUSED')):
        raise RuntimeError('Preview authority control did not pass; inspect the native report')


def require_preview_cleanup_failure(data):
    _require_preview_cleanup_result(data.get('previewCleanupFailure'), 1)


def _require_preview_cleanup_result(result, pending_uses, replacement=False):
    if (not isinstance(result, dict) or result.get('actualInjectedCause') is not True
            or result.get('releaseAttempted') is not True
            or result.get('releaseCompleted') is not False or result.get('released') is not False
            or result.get('injected') != 1 or result.get('outstandingUses') != 0
            or type(result.get('pendingUsesAtClose')) is not int or result['pendingUsesAtClose'] != pending_uses
            or (not replacement and result.get('nativeBytes') != 0)
            or (replacement and (type(result.get('nativeBytes')) is not int or result['nativeBytes'] <= 0))
            or type(result.get('sceneBytes')) is not int or result['sceneBytes'] <= 0
            or result.get('hostFailureCount') != 1 or result.get('hostHasCause') is not True
            or 'preview.release_failed' not in result.get('viewCodes', [])
            or result.get('settingsUnchanged') is not True):
        raise RuntimeError('Deferred preview cleanup failure was not reported truthfully')


def require_preview_cleanup_modes(data):
    for name, pending in (('previewCleanupSynchronous', 0), ('previewCleanupReplacement', 1)):
        result = data.get(name)
        if not isinstance(result, dict) or result.get('pendingUsesAtClose') != pending:
            raise RuntimeError('Preview cleanup mode is missing its actual native-use boundary')
        # The same truthful failure/cause/accounting checks apply to both close paths.
        _require_preview_cleanup_result(result, pending, name == 'previewCleanupReplacement')
        if name == 'previewCleanupSynchronous':
            if result.get('completedDuringClose') is not True or result.get('viewState') != 'CLOSED':
                raise RuntimeError('Synchronous preview cleanup did not settle exactly once while closed')
        elif (result.get('viewState') != 'READY' or result.get('finalNativeBytes') != 0
              or result.get('finalHostFailureCount') != 1
              or type(result.get('finalSceneBytes')) is not int or result['finalSceneBytes'] <= 0
              or any(result.get(key) is not True for key in
                     ('newerReady', 'newerCauseAbsent', 'newerDisplayed', 'replacementReleased'))):
            raise RuntimeError('Old preview cleanup failure replaced the newer outcome')


def require_preview_review(data):
    result = data.get('previewReviewRequired')
    facts = ('writeActuallyAllowed', 'reviewBlocksSubmission', 'dirtyPreviewDraw',
             'reviewGuardAndDraftPreserved', 'testAndRuntimeSettingsUnchanged')
    if (not isinstance(result, dict) or any(result.get(key) is not True for key in facts)
            or result.get('preparations') != 1):
        raise RuntimeError('Required-review preview changed its guard, draft, or source')


def require_preview_selection_states(data, fixture):
    report = data.get('previewSelectionStates')
    side = fixture / 'lootr-styled-selection-states-report.json'
    if (not isinstance(report, dict) or not side.is_file() or json.loads(side.read_text()) != report
            or report.get('complete') is not True or report.get('failures') != 0
            or report.get('settingsUnchanged') is not True):
        raise RuntimeError('Preview selection-state report is incomplete or mismatched')
    rows = report.get('rows')
    expected = {(i, c, l, o) for i in range(6) for c, l, o in PREVIEW_SUBJECTS}
    def visual_checked(row):
        prepared = row.get('prepared')
        if not isinstance(prepared, dict):
            return False
        fingerprint = prepared.get('visualFingerprint')
        comparison = ('Disabled reference captured' if row['selectionCase'] == 0 else
                      'Disabled reference matched' if row['selectionCase'] == 1 else
                      'Built-in reference matched')
        return (isinstance(fingerprint, str) and len(fingerprint) == 64
                and all(c in '0123456789abcdef' for c in fingerprint)
                and (row['selectionCase'] == 0 or prepared.get('expectedVisualFingerprint') == fingerprint)
                and prepared.get('visualComparison') == comparison)
    if (not isinstance(rows, list) or len(rows) != 48
            or any(not isinstance(r, dict) or type(r.get('selectionCase')) is not int
                   or type(r.get('enabled')) is not bool or type(r.get('open')) is not bool
                   or type(r.get('looted')) is not bool
                   for r in rows)
            or {(r.get('selectionCase'), r.get('container'), r.get('looted'), r.get('open')) for r in rows} != expected
            or any(r.get('state') != 'READY' or r.get('drawn') is not True
                   or r.get('retired') is not True or r.get('enabled') is not (r.get('selectionCase') >= 2)
                   or not visual_checked(r)
                   for r in rows)):
        raise RuntimeError('Disabled, missing, or recovered preview coverage is incomplete')


def require_semantic_action_help(data):
    """Validate actual mounted support text separately from per-control narration and pixels."""
    value = data.get('semanticProfiles', {}).get('actionHelp', {})
    if not isinstance(value, dict):
        raise RuntimeError('Malformed mounted action help observations')
    groups, entries = value.get('groups'), value.get('entries')
    labels = ('Rotate left', 'Rotate right', 'Zoom in', 'Zoom out', 'Frame subject', 'Reset view')
    cause = 'Prepare a preview first.'
    purposes = ('Frame subject: Center and fit the subject, keeping the current viewing angle.',
                'Reset view: Restore the camera supplied with this preview.')
    expected = '\n'.join((', '.join(labels) + ': ' + cause, *purposes))
    if (not isinstance(groups, list) or not 1 <= len(groups) <= 32
            or any(not isinstance(row, dict) or not isinstance(row.get('text'), str)
                   or len(row['text']) > 4096 for row in groups)
            or not any(row['text'] == expected for row in groups)
            or any(row['text'].count(cause) > 1 for row in groups)):
        raise RuntimeError('Camera action help lacks one shared cause with all six action names')
    if (not isinstance(entries, list) or len(entries) != 2
            or [row.get('location') if isinstance(row, dict) else None for row in entries]
            != ['appearance', 'profiles']):
        raise RuntimeError('Camera action help lacks both actual unprepared locations')
    for row in entries:
        group = row.get('group')
        if (not isinstance(group, dict) or group.get('text') != expected
                or group.get('location') != row['location']):
            raise RuntimeError('Current location has no grouped mounted camera help')
        controls = row.get('controls')
        if (not isinstance(controls, list) or len(controls) != len(labels)
                or any(not isinstance(control, dict) for control in controls)
                or [control.get('label') for control in controls] != list(labels)
                or any(control.get('active') is not False
                       or not isinstance(control.get('narration'), str)
                       or len(control['narration']) > 4096 for control in controls)):
            raise RuntimeError('Unprepared camera control availability or narration is missing')
    return dict(groupedCause=cause, actionNames=list(labels), unpreparedLocations=2,
                observedGroups=len(groups), purposeLines=list(purposes),
                scope='mounted-text-and-control-flags-not-pixels')


def require_semantic_inspection_feedback(data):
    """Check observed English reading; absence is not pending-state coverage."""
    rows = data.get('semanticProfiles', {}).get('publicStates')
    if not isinstance(rows, list) or len(rows) > 32:
        raise RuntimeError('Missing or unbounded semantic public reading observations')
    pending = []
    for row in rows:
        if (not isinstance(row, dict) or not isinstance(row.get('reading'), str)
                or len(row['reading']) > 16384):
            raise RuntimeError('Malformed semantic public reading observation')
        reading = row['reading']
        if (row.get('phase') != 'audition-models' or row.get('stage') != 12
                or 'Inspecting this choice' not in reading):
            continue
        controls = row.get('controls')
        if (not isinstance(controls, list) or len(controls) > 4
                or any(not isinstance(control, dict) for control in controls)):
            raise RuntimeError('Malformed pending inspection control observations')
        pending.append(row)
        if any(text in reading for text in (
                'Profile audition unavailable', 'Preview preparation refused.',
                'Inspect a resolved profile before preparing it.', 'prepare it again')):
            raise RuntimeError('Pending profile inspection has contradictory preview feedback')
    # Native button flags and authored reading have different update clocks. Retain the
    # observed flags without treating them as current command admission or frame proof.
    return dict(pendingObservations=len(pending),
                prepareActiveObservations=sum(
                    control.get('active') is True
                    for row in pending for control in row.get('controls', [])
                    if control.get('label') == 'Prepare preview'),
                coverage='OBSERVED' if pending else 'NOT_OBSERVED')


def require_semantic_layout(data, expected_inputs=4):
    value = data.get('semanticProfiles', {})
    layouts = value.get('layouts', [])
    if (value.get('complete') is not True or len(value.get('capturedInputs', [])) != expected_inputs
            or len(layouts) != 2 or any(type(value.get(k)) is not int or value[k] != 0
                for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Incomplete semantic layout scope')
    for location, count, layout in zip(('appearance', 'profiles'), (2, 4), layouts):
        rows = layout.get('samples', [])
        if (layout.get('location') != location or layout.get('complete') is not True
                or layout.get('preparations') != count or len(rows) != 6):
            raise RuntimeError('Missing layout journey')
        for index, (name, row) in enumerate(zip(('wide', 'short', 'height-return', 'narrow', 'width-return', 'original'), rows)):
            if (row.get('name') != name or row.get('preparations') != count
                    or any(row.get(k) is not True for k in ('focused', 'sameControls', 'sameGraphic', 'viewportFocused', 'viewportFullyVisible'))
                    or row.get('caret') != 2 or len(row.get('highlighted', '')) != 2
                    or not row.get('camera') or row['camera'] != rows[0].get('camera')
                    or (index < 5 and row.get('adjacent') is not (index not in (1, 3)))
                    or not 0 < row.get('viewport', {}).get('height', 0) <= 320
                    or type(row.get('previewDrawBaseline')) is not int
                    or type(row.get('previewDrawSequence')) is not int
                    or row['previewDrawSequence'] <= row['previewDrawBaseline']):
                raise RuntimeError('Wrong layout geometry, current input, scene or camera')
            require_capture_frames([row.get('capture', {})], (f'semantic-layout-{location}-{name}',))
            require_capture_frames([row.get('previewCapture', {})], (f'semantic-layout-{location}-{name}-viewport',))


def require_semantic_subjects(data):
    value = data.get('semanticProfiles', {})
    matrix = value.get('subjectMatrix', {})
    inputs = value.get('capturedInputs', [])
    subjects = matrix.get('subjects', [])
    artwork = matrix.get('artwork', [])
    if (value.get('complete') is not True or matrix.get('complete') is not True
            or len(inputs) != 18 or len(subjects) != 12 or len(artwork) != 2
            or any(type(value.get(k)) is not int or value[k] != 0
                   for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Incomplete semantic subject matrix')
    base = dict(enabled=True, models='lootr_styled:default',
                artwork='lootr_styled:default', freshObjects='AUTO')
    wanted = {(c, looted, opened) for c in ('BARREL', 'CHEST', 'TRAPPED_CHEST')
              for looted in (False, True) for opened in (False, True)}
    seen = set()
    previous_draw = -1
    for index, check in enumerate(subjects):
        if check.get('inputIndex') != index + 4:
            raise RuntimeError('Wrong subject preparation index')
        row = inputs[index + 4]
        actual = row.get('subject', {})
        key = (actual.get('container'), actual.get('looted'), actual.get('opened'))
        lid = actual.get('lid')
        if (type(actual.get('looted')) is not bool or type(actual.get('open')) is not bool
                or type(actual.get('opened')) is not bool or type(lid) not in (int, float)
                or not 0 <= lid <= 1 or key not in wanted or key in seen
                or actual['opened'] != (actual['open'] if actual['container'] == 'BARREL' else lid > 0)
                or (actual['container'] != 'BARREL' and lid != (1 if actual['opened'] else 0))
                or key != (check.get('container'), check.get('looted'), check.get('opened'))
                or row.get('basis') != 'DRAFT' or any(row.get(k) != v for k, v in base.items())
                or type(check.get('drawSequence')) is not int or check['drawSequence'] <= previous_draw
                or not matrix.get('camera') or check.get('camera') != matrix['camera']):
            raise RuntimeError('Wrong actual subject, complete draft, draw, or camera')
        seen.add(key)
        previous_draw = check['drawSequence']
    if seen != wanted:
        raise RuntimeError('Missing semantic subject combination')
    for index, choice in enumerate(('Vanilla', 'Default')):
        expected = {**base, 'artwork': 'lootr_styled:vanilla' if index == 0 else base['artwork']}
        row = inputs[index + 16]
        if (artwork[index].get('choice') != choice or artwork[index].get('inputIndex') != index + 16
                or row.get('basis') != 'DRAFT' or any(row.get(k) != v for k, v in expected.items())
                or type(artwork[index].get('drawSequence')) is not int
                or artwork[index]['drawSequence'] <= previous_draw):
            raise RuntimeError('Wrong independent Artwork acceptance or sibling draft')
        previous_draw = artwork[index]['drawSequence']


def require_semantic_completion(data):
    value = data.get('semanticCompletion', {})
    expected = ('offer does not edit', 'highlight only', 'dismiss retains raw',
                'explicit acceptance', 'custom raw and selection', 'blur and refocus',
                'malformed with valid sibling', 'disclosure retains input',
                'repair restores complete draft', 'source offer before withdrawal',
                'withdrawn source cannot accept or narrate old offer',
                'explicit recovery after source restoration')
    rows = value.get('observations', [])
    if (value.get('complete') is not True or value.get('sourceRestored') is not True
            or type(value.get('sourceReloads')) is not int or value['sourceReloads'] != 2
            or [row.get('check') for row in rows] != list(expected)
            or any(type(value.get(k)) is not int or value[k] != 0
                   for k in ('providerEntries', 'retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Incomplete actual consumer completion evidence')
    facts = {row['check']: row for row in rows}
    generations = [facts[k].get('sourceGeneration') for k in expected[-3:]]
    if (not all(isinstance(g, str) and g for g in generations)
            or len(set(generations)) != 3 or generations[0] != value.get('initialGeneration')):
        raise RuntimeError('Actual source withdrawal/restoration generations are missing')
    for check in ('malformed with valid sibling', 'disclosure retains input'):
        row = facts[check]
        if (row.get('raw') != 'bad id' or row.get('draft') != 'bad id'
                or row.get('caret') != 3 or row.get('highlighted') != 'ad'
                or row.get('canSubmit') is not False or row.get('saveActive') is not False):
            raise RuntimeError('Malformed completion input or save guard changed')
    for check in ('custom raw and selection', 'blur and refocus'):
        row = facts[check]
        if (row.get('raw') != 'fixture:retained_id' or row.get('draft') != row['raw']
                or row.get('caret') != 7 or row.get('highlighted') != 'xture'):
            raise RuntimeError('Custom ID, caret or selection changed')
    row = facts['withdrawn source cannot accept or narrate old offer']
    if (row.get('raw') != 'lootr_styled_local:completion_f' or row.get('draft') != row['raw']
            or any('Completion source marker' in row.get(k, '') for k in ('rootNarration', 'inputNarration'))):
        raise RuntimeError('Withdrawn completion source stayed selectable or narrated')


def require_semantic_completion_pair(data):
    value = data.get('semanticCompletion', {})
    roles = value.get('roles', [])
    if (value.get('paired') is not True or value.get('complete') is not True
            or len(roles) != 2 or [r.get('field') for r in roles] != ['models', 'artwork']
            or any(r.get('sameEditor') is not True or type(r.get('editorIdentityChecks')) is not int
                   or r['editorIdentityChecks'] <= 0 for r in roles)
            or roles[1]['editorIdentityChecks'] <= roles[0]['editorIdentityChecks']):
        raise RuntimeError('Paired completion lost actual retained editor or field coverage')
    for role in roles:
        require_semantic_completion(dict(semanticCompletion=role))
    if roles[1].get('initialGeneration') != roles[0]['observations'][-1].get('sourceGeneration'):
        raise RuntimeError('Paired completion did not retain its actual restored source')
    epochs = {row.get('sourceGeneration') for role in roles for row in role['observations'][-3:]}
    if len(epochs) != 5:
        raise RuntimeError('Paired completion lacks four actual source reloads')
    if (value.get('sameEditor') is not True or any(type(value.get(k)) is not int or value[k] != 0
            for k in ('providerEntries', 'retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Paired completion left preview work or ownership')


def require_capture_rebase(step):
    continuation = step.get('captureRebaseContinuation')
    if continuation is None:
        return
    if (continuation.get('sameCaptureNoReleaseOrRepress') is not True
            or continuation.get('dragHandled') is not True
            or continuation.get('dx') != 12 or continuation.get('dy') != 6
            or continuation.get('ignoredFirstDeltaCamera') != step.get('before')):
        raise RuntimeError('Rebased viewport drag did not retain its original capture and camera')
    keys = ('x', 'y', 'width', 'height', 'rasterWidth', 'rasterHeight')
    observations = [step.get('pressGeometry', {}), step.get('dragGeometry', {}),
                    step.get('firstPostDispatchGeometry', {}), continuation.get('settledGeometry', {})]
    bounds = []
    for observation in observations:
        values = [observation.get(k) for k in keys]
        if any(not isinstance(v, (int, float)) or isinstance(v, bool) or not math.isfinite(v) for v in values):
            raise RuntimeError('Rebased viewport drag lacks actual finite geometry')
        bounds.append(values)
    if (bounds[0] == bounds[1] or bounds[1] != bounds[2] or bounds[2] != bounds[3]
            or bounds[0][2:] != bounds[3][2:]
            or observations[3].get('renderSequence', 0) <= observations[2].get('renderSequence', 0)):
        raise RuntimeError('Rebased viewport drag lacks changed then settled rendered geometry')


def require_captured_parent_reflow(data):
    rows = data.get('semanticProfiles', {}).get('viewportNavigation', [])
    if [r.get('location') for r in rows] != ['appearance', 'profiles']:
        raise RuntimeError('Captured parent reflow lacks both original views')
    for row in rows:
        value = row.get('reflowCapture', {})
        if any(value.get(k) is not True for k in ('complete', 'downHandled', 'parentWheelHandled',
                'firstDragHandled', 'continuationDragHandled', 'sameCaptureNoReleaseOrRepress',
                'escapeHandled', 'cancelRestored')):
            raise RuntimeError('Captured parent reflow lacks a retained native gesture')
        before = value.get('before')
        if before != row.get('originalCamera') or value.get('after') != before:
            raise RuntimeError('Captured parent reflow did not restore the original camera')
        require_capture_rebase(dict(before=before, pressGeometry=value.get('pressGeometry'),
            dragGeometry=value.get('dragGeometry'), firstPostDispatchGeometry=value.get('postGeometry'),
            captureRebaseContinuation=dict(sameCaptureNoReleaseOrRepress=value.get('sameCaptureNoReleaseOrRepress'),
                dragHandled=value.get('continuationDragHandled'), dx=value.get('continuationDx'),
                dy=value.get('continuationDy'), ignoredFirstDeltaCamera=value.get('ignoredFirstDeltaCamera'),
                settledGeometry=value.get('settledGeometry'))))
        expected = dict(before)
        height = value['settledGeometry']['rasterHeight']
        if height <= 0:
            raise RuntimeError('Captured parent reflow has no raster height')
        expected.update(yaw=before['yaw'] + 12 * 360 / height,
                        pitch=max(-89, min(89, before['pitch'] + 6 * 360 / height)))
        actual = value.get('gestureCamera', {})
        if any(type(actual.get(k)) not in (int, float) or not math.isfinite(actual[k])
                or not math.isclose(actual[k], v, rel_tol=1e-7, abs_tol=1e-7) for k, v in expected.items()):
            raise RuntimeError('Captured parent reflow continuation changed the wrong camera values')


def require_semantic_viewport(data):
    value = data.get('semanticProfiles', {})
    rows = value.get('viewportNavigation', [])
    actions = ('orbit', 'pan', 'dolly', 'wheel', 'cancel', 'frame', 'reset', 'restore')
    keys = ('yaw', 'pitch', 'zoom', 'panX', 'panY')

    def fail():
        raise RuntimeError('Viewport navigation lacks actual coherent native camera/owner evidence')

    def camera(v):
        if (not isinstance(v, dict) or set(v) != set(keys)
                or any(type(v[k]) not in (int, float) or not math.isfinite(v[k]) for k in keys)
                or not 1 / 64 <= v['zoom'] <= 64):
            fail()
        return v

    def near(a, b):
        if not math.isclose(a, b, rel_tol=0, abs_tol=1e-8):
            fail()

    def equal(a, b):
        return all(math.isclose(a[k], b[k], rel_tol=0, abs_tol=1e-8) for k in keys)

    def mouse_action(receipt):
        if (not isinstance(receipt, dict) or receipt.get('downHandled') is not True
                or receipt.get('attachedBefore') is not True
                or type(receipt.get('upHandled')) is not bool
                or any(type(receipt.get(k)) not in (int, float) or not math.isfinite(receipt[k])
                       for k in ('x', 'y'))):
            fail()

    ordinary = value.get('rootMouseActions', [])
    if len(ordinary) != 1 or ordinary[0].get('label') != 'Try for Artwork':
        fail()
    mouse_action(ordinary[0])

    if (value.get('complete') is not True or len(value.get('capturedInputs', [])) != 4
            or any(value.get(k) != 0 for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))
            or len(rows) != 2):
        fail()
    for row, location, preparations in zip(rows, ('appearance', 'profiles'), (2, 4)):
        if (row.get('location') != location or row.get('preparations') != preparations
                or any(row.get(k) is not True for k in ('complete', 'sameEditor', 'draftUnchanged',
                                                       'preparationsUnchanged', 'restoredOriginal', 'revisionUnchanged'))
                or [s.get('action') for s in row.get('steps', [])] != list(actions)):
            fail()
        revision = row.get('originalRevision')
        if (not isinstance(revision, dict) or revision != row.get('observedRevision')
                or set(revision) != {'document', 'context', 'session', 'generation', 'version', 'sourceRevision'}
                or any(not isinstance(revision[k], str) or not revision[k] for k in ('document', 'context', 'session', 'sourceRevision'))
                or any(type(revision[k]) is not int or revision[k] < 0 for k in ('generation', 'version'))):
            fail()
        original = camera(row.get('originalCamera'))
        previous, sequence = original, 0
        for action, step in zip(actions, row['steps']):
            require_capture_rebase(step)
            before, after = camera(step.get('before')), camera(step.get('after'))
            admission = step.get('nativeAdmission', {})
            if any(admission.get(k) is not True for k in ('windowActive', 'rootRetained', 'widgetPresent',
                    'widgetActive', 'widgetVisible', 'focusedPath', 'pointerInsideViewport')):
                fail()
            if (not equal(before, previous) or step.get('sameGraphic') is not True
                    or step.get('navigationHelpObserved') is not True
                    or not isinstance(step.get('narration'), str)
                    or any(word not in step['narration'] for word in ('Left-drag', 'wheel', 'Escape'))
                    or step.get('preparations') != preparations
                    or type(step.get('width')) is not int or step['width'] < 1
                    or type(step.get('height')) is not int or step['height'] < 1
                    or type(step.get('drawBefore')) is not int or step['drawBefore'] < sequence
                    or type(step.get('drawAfter')) is not int or step['drawAfter'] <= step['drawBefore']):
                fail()
            if action in ('orbit', 'pan', 'dolly', 'cancel'):
                flags = ('downHandled', 'dragHandled', 'focusedPath')
                flags += ('escapeHandled', 'cancelRestored', 'rootRetained') if action == 'cancel' else ('upHandled',)
                if any(step.get(k) is not True for k in flags):
                    fail()
            elif step.get('wheelHandled' if action == 'wheel' else 'buttonHandled' if action == 'restore' else 'keyHandled') is not True:
                fail()
            if action == 'restore':
                mouse_action(step.get('rootMouseAction'))
                if step['rootMouseAction'].get('label') not in ('Rotate left', 'Rotate right'):
                    fail()
            if action == 'orbit':
                near(after['yaw'], before['yaw'] + 12 * 360 / step['height'])
                near(after['pitch'], max(-89, min(89, before['pitch'] + 6 * 360 / step['height'])))
                for k in ('zoom', 'panX', 'panY'):
                    near(after[k], before[k])
            elif action == 'pan':
                near(after['panX'], before['panX'] + 24 / step['width'])
                near(after['panY'], before['panY'] - 12 / step['height'])
                for k in ('yaw', 'pitch', 'zoom'):
                    near(after[k], before[k])
                require_capture_frames([step.get('capture', {})], (f'semantic-viewport-{location}',))
            elif action in ('dolly', 'wheel'):
                if action == 'wheel':
                    if (step.get('wheelViewportPositionRetained') is not True
                            or step.get('wheelDelta') != 0.5 or type(step.get('anchorX')) not in (int, float)
                            or type(step.get('anchorY')) not in (int, float)
                            or not math.isfinite(step['anchorX']) or not math.isfinite(step['anchorY'])):
                        fail()
                    x, y, factor = step['anchorX'], step['anchorY'], math.sqrt(1.2)
                else:
                    x, y, factor = 24 / step['width'], -12 / step['height'], 1.2 ** -0.3
                near(after['zoom'], max(1 / 64, min(64, before['zoom'] * factor)))
                for k in ('yaw', 'pitch'):
                    near(after[k], before[k])
                near((x - after['panX']) / after['zoom'], (x - before['panX']) / before['zoom'])
                near((y - after['panY']) / after['zoom'], (y - before['panY']) / before['zoom'])
            elif action == 'cancel':
                if not equal(before, after) or equal(camera(step.get('gestureCamera')), before):
                    fail()
            elif action == 'frame':
                for k in ('yaw', 'pitch'):
                    near(after[k], before[k])
                for k, expected in (('zoom', 0.8), ('panX', 0), ('panY', 0)):
                    near(after[k], expected)
            elif action == 'reset':
                if not equal(after, dict(yaw=135, pitch=30, zoom=0.8, panX=0, panY=0)):
                    fail()
            elif not equal(after, original):
                fail()
            if action in ('orbit', 'pan', 'dolly', 'wheel') and equal(before, after):
                fail()
            previous, sequence = after, step['drawAfter']
        boundary = row.get('captureBoundary', {})
        if (not isinstance(boundary, dict)
                or any(boundary.get(k) is not True for k in ('complete', 'insideAtPress',
                    'outsideAtDrag', 'downHandled', 'focusedPath', 'dragHandled',
                    'escapeHandled', 'cancelRestored', 'rootRetained', 'sameGraphic'))
                or boundary.get('preparations') != preparations
                or any(type(boundary.get(k)) is not int for k in ('viewportX', 'viewportY',
                                                                 'viewportWidth', 'viewportHeight'))
                or boundary['viewportWidth'] <= 0 or boundary['viewportHeight'] <= 0
                or any(type(boundary.get(k)) not in (int, float) or not math.isfinite(boundary[k])
                       for k in ('pressX', 'pressY', 'dragX', 'dragY'))):
            fail()
        left, top = boundary['viewportX'], boundary['viewportY']
        right, bottom = left + boundary['viewportWidth'], top + boundary['viewportHeight']
        if (not (left <= boundary['pressX'] < right and top <= boundary['pressY'] < bottom)
                or (left <= boundary['dragX'] < right and top <= boundary['dragY'] < bottom)
                or not equal(camera(boundary.get('before')), original)
                or not equal(camera(boundary.get('after')), original)
                or equal(camera(boundary.get('gestureCamera')), original)):
            fail()


def require_semantic_keyboard(data):
    value = data.get('semanticProfiles', {})
    rows = value.get('keyboard', [])
    if (value.get('complete') is not True
            or [r.get('location') for r in rows] != ['appearance', 'profiles']
            or any(value.get(k) != 0 for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Keyboard journey lacks both completed locations')
    for row, count in zip(rows, (2, 4)):
        keys = row.get('keys', [])
        narration = row.get('narration', '')
        if (row.get('complete') is not True or row.get('visits') != 2
                or row.get('leftViewport') is not True
                or row.get('preparations') != count
                or not 2 <= len(keys) <= 160
                or any(k.get('focusChanged') is not True for k in keys)
                or sum(k.get('viewport') is True for k in keys) != 2
                or row.get('visibleCorners') != [True] * 4
                or not all(t in narration for t in (('Appearance preview' if row['location'] == 'appearance' else 'Profile preview'), 'Read-only preview'))
                or 'ready' not in narration.lower()):
            raise RuntimeError('Keyboard lacks actual traversal/reveal/narration without preparation')
        require_capture_frames([row.get('capture', {})], (f"semantic-keyboard-{row['location']}",))


def require_semantic_journey(data):
    require_semantic_layout(data, expected_inputs=18)
    require_semantic_keyboard(data)
    require_semantic_subjects(data)
    value = data['semanticProfiles']
    cameras = value.get('cameraJourneys', [])
    if [row.get('location') for row in cameras] != ['appearance', 'profiles']:
        raise RuntimeError('Connected journey lacks both camera controls')
    for row, count in zip(cameras, (2, 4)):
        actions = ['Zoom in', 'Zoom out', 'Reset view', 'Rotate left' if row['location'] == 'appearance' else 'Rotate right']
        steps = row.get('steps', [])
        if (row.get('complete') is not True or row.get('preparations') != count
                or [step.get('action') for step in steps] != actions
                or any(step.get('sameGraphic') is not True or step.get('preparations') != count
                       or type(step.get('draw')) is not int or type(step.get('baselineDraw')) is not int
                       or step['draw'] <= step['baselineDraw'] for step in steps)
                or steps[-1].get('camera') != row.get('originalCamera')):
            raise RuntimeError('Camera commands lost the prepared scene or edited view')
        require_capture_frames([row.get('resetCapture', {})], (f"semantic-camera-{row['location']}-reset",))
    pending = value.get('pendingReadings', [])
    if (len(pending) < 2 or any('Preview update pending' not in row.get('reading', '')
                              or 'prepare it again' in row['reading'] for row in pending)):
        raise RuntimeError('Connected journey lacks current automatic guidance')


def require_semantic_cancellation(data):
    value = data.get('semanticProfiles', {})
    result = value.get('cancellation', {})
    rows = result.get('cases', [])
    entry = value.get('entryAvailability', [])
    if ([row.get('location') for row in entry] != ['appearance', 'profiles']
            or any(row.get('cancelDisabled') is not True for row in entry)
            or [row.get('providerEntries') for row in entry] != [0, 2]):
        raise RuntimeError('Unprepared entry cancellation availability is missing')
    if (value.get('complete') is not True or result.get('complete') is not True
            or result.get('sameEditor') is not True
            or [row.get('basis') for row in rows] != ['AUDITION', 'DRAFT']
            or len(value.get('capturedInputs', [])) != 13
            or any(value.get(k) != 0 for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))):
        raise RuntimeError('Cancellation lacks both complete bases, exact entries, or retirement')
    for index, row in enumerate(rows):
        facts = ('pendingFeedback', 'pendingNoEntry', 'queuedBeforeCancel', 'queuedNoEntry',
                 'queuedDrainZero', 'firstRecoveryDrawn', 'enteredCancellationRequested',
                 'enteredDrainZero', 'finalRecoveryDrawn', 'readyCancelDisabled', 'cancelledFeedbackBeforeRecovery')
        if (any(row.get(key) is not True for key in facts)
                or row.get('queuedOutcome') != 'CANCELLED' or row.get('enteredOutcome') != 'CANCELLED'
                or not isinstance(row.get('pendingQuietMillis'), (int, float)) or row['pendingQuietMillis'] < 260
                or any(type(row.get(key)) is not int or row[key] <= 0
                       for key in ('oldInputChargedUntilDrain', 'enteredInputChargedUntilDrain'))
                or not row.get('workerThread')):
            raise RuntimeError('Cancellation did not retain real work, truthful outcomes, or recovery')
        for phase in ('queued', 'entered'):
            require_capture_frames([row.get(phase + 'Capture', {})], (f'semantic-cancel-{index}-{phase}',))


def require_semantic_list(data):
    value = data.get('semanticList', {})
    samples = value.get('samples', [])
    gestures = value.get('gestures', [])
    expected = [
        ['Default', 'Inherit resource packs', 'Local inherited profile', 'Search fixture 000'],
        ['Inherit resource packs', 'Local inherited profile', 'Search fixture 000', 'Search fixture 001'],
        [f'Search fixture {i:03d}' for i in range(59, 63)],
        ['Default', 'Inherit resource packs', 'Local inherited profile', 'Search fixture 000'],
    ]
    if (value.get('complete') is not True or type(value.get('identityChecks')) is not int
            or value['identityChecks'] < 1 or value.get('providerCount') != 0
            or any(value.get(k) != 0 for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))
            or [s.get('name') for s in samples] != ['first', 'wheel', 'bar', 'restored']
            or any(any(s.get(k) is not True for k in ('sameList', 'sameQuery', 'sameEditor')) for s in samples)):
        raise RuntimeError('List pointer scope lost owner, controls or retirement evidence')
    sequences = []
    for sample, texts in zip(samples, expected):
        rows = sample.get('rows', [])
        if ([r.get('text') for r in rows] != texts
                or any(type(sample.get(k)) is not int or sample[k] <= 0 for k in ('sequence', 'width', 'height'))
                or any(not sample['x'] <= row.get('x', -1) < sample['x'] + sample['width']
                       or not sample['y'] <= row.get('y', -1) < sample['y'] + sample['height'] for row in rows)):
            raise RuntimeError('List lacks exact four-row themed draw requests in its bounds')
        sequences.append(sample['sequence'])
    if sequences != sorted(set(sequences)):
        raise RuntimeError('List draw receipts are stale or repeated')
    if len({tuple(sample[k] for k in ('x','y','width','height')) for sample in samples}) != 1:
        raise RuntimeError('Child list gestures moved or resized the parent-positioned list')
    if ([g.get('name') for g in gestures] != ['wheel', 'thumb-down', 'thumb-drag', 'thumb-up', 'home']
            or any(any(g.get(k) is not True for k in ('handled', 'active', 'visible')) for g in gestures)
            or any(g.get('focusedPath') is not True for g in gestures[1:])):
        raise RuntimeError('List lacks actual root wheel/scrollbar/focus handlers')
    pages = [e for e in value.get('searchEvents', []) if e.get('kind') == 'backendReturn']
    if (len(pages) != 2 or any(p.get('filter') != '' or p.get('availability') != 'READY' for p in pages)
            or [p.get('offset') for p in pages] != [0, 64]
            or [len(p.get('choices', [])) for p in pages] != [64, 2]
            or [p.get('next') for p in pages] != [True, False]):
        raise RuntimeError('List motion changed or re-searched the original two-page source')
    require_capture_frames(value.get('captures'), LIST_CAPTURES)


def require_semantic_search(data):
    value = data.get('semanticSearch', {})
    names = ('debounced-latest', 'paged-final', 'enter-flush', 'latest-explicit', 'resolved-empty', 'reset')
    rows = value.get('observations', [])
    events = value.get('events', [])
    if (value.get('complete') is not True or value.get('catalogueProfiles') != 66
            or value.get('generatedProfiles') != 63
            or value.get('debounceNanos') != 200_000_000
            or type(value.get('pagingStartNanos')) is not int
            or type(value.get('pagingEndNanos')) is not int
            or not 0 < value['pagingStartNanos'] < value['pagingEndNanos']
            or type(value.get('identityChecks')) is not int or value['identityChecks'] < 1
            or value.get('providerCount') != 0
            or any(value.get(k) != 0 for k in ('retainedInputBytes', 'retainedOutputBytes', 'nativeBytes'))
            or [r.get('kind') for r in rows] != list(names)
            or any(r.get('sameEditor') is not True or r.get('providerCount') != 0 for r in rows)
            or rows[0].get('elapsedNanos', -1) < 200_000_000
            or not 0 <= rows[2].get('elapsedNanos', -1) < 200_000_000
            or not 1 <= len(events) <= 128):
        raise RuntimeError('Search lost timing, owner, preview-idle or terminal evidence')
    def select(kind, text):
        return [e for e in events if e.get('kind') == kind and e.get('filter') == text]
    if any(e.get('match') != 'TEXT' or type(e.get('nanos')) is not int or e['nanos'] <= 0 for e in events):
        raise RuntimeError('Search events lack real TEXT-query timestamps')
    if select('submit', 'Search') or select('submit', 'Search fixture'):
        raise RuntimeError('Superseded debounced query was submitted')
    edits = value.get('edits', [])
    expected_edits = ['Search', 'Search fixture', 'Search fixture 0', '', 'Vanilla',
                      'Search fixture 06', 'Default', 'zzzz_no_profile', '']
    if ([e.get('text') for e in edits] != expected_edits
            or any(e.get('focused') is not True or e.get('caret') != len(e['text'])
                   or e.get('highlighted') != '' or type(e.get('beforeNanos')) is not int
                   or type(e.get('afterNanos')) is not int
                   or not 0 < e['beforeNanos'] <= e['afterNanos'] for e in edits)):
        raise RuntimeError('Search lacks exact native edit/caret/timestamp evidence')
    for index, text, elapsed in ((2, 'Search fixture 0', rows[0]['elapsedNanos']),
                                  (4, 'Vanilla', rows[2]['elapsedNanos'])):
        submits = select('submit', text)
        if not submits or submits[0]['nanos'] - edits[index]['beforeNanos'] != elapsed:
            raise RuntimeError('Search timing does not match actual edit/submission timestamps')
    navigation = value.get('navigation', [])
    if (not navigation or any(any(r.get(k) is not True for k in ('active', 'visible', 'actualFocusLeaf', 'handled')) for r in navigation)
            or not {'key.keyboard.home', 'key.keyboard.end'} <= {r.get('key') for r in navigation}):
        raise RuntimeError('Search lacks active current native list navigation')
    pages = [p for p in select('backendReturn', '')
             if value['pagingStartNanos'] <= p['nanos'] < value['pagingEndNanos']]
    if (len(pages) != 2 or [p.get('offset') for p in pages] != [0, 64]
            or [len(p.get('choices', [])) for p in pages] != [64, 2]
            or [p.get('next') for p in pages] != [True, False]
            or [p.get('exhausted') for p in pages] != [False, True]
            or len({p.get('snapshot') for p in pages}) != 1):
        raise RuntimeError('Search did not traverse the actual two-page catalogue')
    keys = [c.get('key') for p in pages for c in p['choices']]
    expected_keys = ['lootr_styled:default', 'lootr_styled:vanilla', 'lootr_styled_local:default'] + [f'lootr_styled_local:search_fixture_{i:03d}' for i in range(63)]
    if keys != expected_keys:
        raise RuntimeError('Paged search dropped, duplicated or reordered catalogue entries')
    for text in ('Vanilla', 'Search fixture 06', 'Default', 'zzzz_no_profile'):
        if len(select('submit', text)) != 1:
            raise RuntimeError('Search lacks exact explicit submission evidence')
    empty = select('backendReturn', 'zzzz_no_profile')
    if (len(empty) != 1 or empty[0].get('choices') != [] or empty[0].get('next') is not False
            or empty[0].get('exhausted') is not True
            or any(p.get('availability') != 'READY' for p in [*pages, *empty])):
        raise RuntimeError('Search confused resolved-empty with an unavailable source')
    if ('Search fixture 062' not in rows[1].get('listNarration', '')
            or 'Inherit resource packs' not in rows[2].get('listNarration', '')
            or 'Available profiles. Default' not in rows[3].get('listNarration', '')
            or 'No choices in this window' not in rows[4].get('listNarration', '')):
        raise RuntimeError('Search did not expose current native list results')
    require_capture_frames(value.get('captures'), SEARCH_CAPTURES)


def require_state_grid(data, fixture):
    value = data.get('isolatedGraphic', {})
    if (value.get('stateGrid') is not True or value.get('motionGeometry') is not False
            or value.get('settingsUnchanged') is not True
            or value.get('remainingKnownNativeBytes') != 0
            or value.get('remainingNativeObjects') != 0):
        raise RuntimeError('State grid lacks static scope, preserved source, or completed retirement')
    rows = value.get('subjects', [])
    expected = [(container, looted, opened) for container in ('chest', 'trapped_chest', 'barrel')
                for looted in (False, True) for opened in (False, True)]
    if len(rows) != len(expected):
        raise RuntimeError('State grid requires all twelve independent subjects')
    for index, (row, state) in enumerate(zip(rows, expected)):
        if ((row.get('container'), row.get('looted'), row.get('requestedOpen')) != state
                or type(row.get('looted')) is not bool or type(row.get('requestedOpen')) is not bool
                or row.get('evaluatedMotion') is not False
                or row.get('nativeUseObserved') is not True or row.get('actualReleaseConfirmed') is not True
                or type(row.get('triangles')) is not int or row['triangles'] <= 0
                or type(row.get('textures')) is not int or row['textures'] <= 0):
            raise RuntimeError(f'State grid subject {index} is missing, conflated, empty, or unretired')
        for name in ('geometrySha256', 'textureSha256'):
            digest = row.get(name)
            if not isinstance(digest, str) or len(digest) != 64 or any(c not in '0123456789abcdef' for c in digest):
                raise RuntimeError(f'State grid lacks actual {name} for subject {index}')
        container, looted, opened = state
        label = {'chest': 'Chest', 'trapped_chest': 'Trapped chest', 'barrel': 'Barrel'}[container]
        caption = f'{label} / {"Looted" if looted else "Unlooted"} appearance / {"Open" if opened else "Closed"}{" barrel" if container == "barrel" else " lid"}'
        if row.get('caption') != caption or caption not in row.get('narration', ''):
            raise RuntimeError(f'State grid lacks exact state text/narration for subject {index}')
        name = f'isolated-preview-{index}.png'
        if row.get('capture') != name or not (fixture / name).is_file():
            raise RuntimeError(f'State grid lacks actual capture {name}')
    return value


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--target', choices=TARGETS, required=True)
    parser.add_argument('--mode', choices=('native', 'fresh', 'off'), default='native')
    parser.add_argument('--fetch', action='store_true', help='Fetch missing pinned verification inputs, never product runtime content')
    parser.add_argument('--run', action='store_true', help='Launch a GUI after external desktop coordination')
    parser.add_argument('--unavailable-home', action='store_true', help='Check real Home with an invalid startup settings file, without repair or implicit reload')
    parser.add_argument('--preview-host', action='store_true', help='Qualify the actual retained provider/worker host with a test-mounted shared widget')
    parser.add_argument('--production-shutdown', action='store_true', help='Check preview discard, recovery, and normal shutdown after settings checks')
    parser.add_argument('--production-document', action='store_true', help='Check native choice Undo, source conflicts, imported value JSON and staging')
    parser.add_argument('--production-input', action='store_true', help='Check invalid native text and a valid sibling across actual window reflow')
    parser.add_argument('--production-locale', action='store_true', help='Check invalid native input across real language/font reload and restoration')
    parser.add_argument('--production-operation', action='store_true', help='Check running reload/disclosure through actual window reflow, then one real reload')
    parser.add_argument('--semantic-list', action='store_true', help='Check actual list wheel/scrollbar gestures and rendered row windows')
    parser.add_argument('--semantic-search', action='store_true', help='Check real profile search debounce, Enter, paging and empty results')
    parser.add_argument('--semantic-completion-pair', action='store_true', help='Extend completion checks to Models and Artwork on the same retained editor')
    parser.add_argument('--semantic-completion', action='store_true', help='Check actual ID completion, malformed input and generated-source withdrawal/restoration')
    parser.add_argument('--saved-status', action='store_true', help='Check native unsaved/saved/applied field status')
    parser.add_argument('--creator-barrel', action='store_true', help='Use the creator journey for an exported barrel surface/model binding and both roles')
    parser.add_argument('--creator-journey', action='store_true', help='Export, edit, audition, explicitly select, save and reload an owned artwork copy')
    parser.add_argument('--motion-geometry', action='store_true', help='Submit actual detached animated pose samples through the isolated shared mesh viewport')
    parser.add_argument('--semantic-comparison', action='store_true', help='Check automatic current A, conditional selected B, shared camera and retirement')
    parser.add_argument('--motion-comparison', action='store_true', help='Check original independent A/B, chest Play/Pause, projected lid gestures, and shared frame retirement')
    parser.add_argument('--semantic-profiles', action='store_true', help='Check retained header history, inline selection, read-only auditions, domain draws and retirement')
    parser.add_argument('--semantic-viewport', action='store_true', help='Extend the original owner journey with native viewport navigation; no animation or saved edits')
    parser.add_argument('--semantic-journey', action='store_true', help='Connect actual camera, responsive, Tab, subject and Artwork checks')
    parser.add_argument('--semantic-cancellation', action='store_true', help='Extend semantic profiles with real pending/queued/entered Cancel and worker drain')
    parser.add_argument('--semantic-keyboard', action='store_true', help='Extend semantic profiles with actual Tab reach, reveal and focused narration')
    parser.add_argument('--semantic-layout', action='store_true', help='Extend semantic profiles with actual height/width reflow and retained camera/query')
    parser.add_argument('--semantic-subjects', action='store_true', help='Extend semantic profile checks with twelve native subject combinations and independent Artwork acceptance')
    parser.add_argument('--production-chooser', action='store_true', help='Check actual profile search/inspection across real window reflow without choosing')
    parser.add_argument('--production-failure', action='store_true', help='Check actual unsupported tint feedback and explicit healthy preview recovery with an owned local profile')
    parser.add_argument('--production-preparation', action='store_true', help='Check actual task entered-worker cancellation, native reload, hidden return, and late closure')
    parser.add_argument('--production-effects', action='store_true', help='Check saved receipts through failed/cancelled reloads, pending close, and no-write retry')
    parser.add_argument('--production-close', action='store_true', help='Only check dirty production preview close, Keep editing, discard, and actual retirement')
    parser.add_argument('--production-viewport', action='store_true', help='Only check production camera controls, real window resizing, and retirement')
    parser.add_argument('--state-grid', action='store_true', help='With native --graphics-only, capture all twelve ordinary/trapped/barrel loot and pose combinations')
    parser.add_argument('--graphics-only', action='store_true', help='Only draw frozen domain meshes in the shared viewport; excludes editor and world checks')
    parser.add_argument('--startup-missing-settings', action='store_true', help='Start the owned resource fixture without settings.json to check first-install initialization')
    parser.add_argument('--texture-coverage', action='store_true', help='Verify added container texture bytes and block-atlas slots on initial load and reload')
    parser.add_argument('--scene', action='store_true', help='Create and render a disposable native container world')
    parser.add_argument('--gui-scale', type=int, choices=range(5), default=2, help='Native GUI scale for this disposable fixture (0 is Auto)')
    parser.add_argument('--local-profile', type=Path, help='Copy a bounded test-owned profile into the disposable client')
    parser.add_argument('--expected-private-sprites', type=int, help='Require an exact local-fixture private sprite count (0..128); default retains the existing minimum-six control')
    parser.add_argument('--reform-repository', type=Path, help='Staged Maven repository for the pinned unpublished re:form candidate')
    args = parser.parse_args()
    if args.motion_comparison:
        args.semantic_comparison = True
    if args.semantic_journey:
        args.semantic_layout = args.semantic_keyboard = args.semantic_subjects = True
    if args.startup_missing_settings and not args.texture_coverage:
        raise ValueError('--startup-missing-settings requires the resource-only texture case')
    fixture, product, command = prepare(args.target, args.mode, args.fetch, args.scene, args.local_profile, args.expected_private_sprites, args.reform_repository, args.gui_scale, args.graphics_only, args.preview_host, args.production_shutdown, args.production_viewport, args.production_close, args.production_effects, args.production_document, args.production_input, args.production_chooser, args.production_operation, args.production_locale, args.production_preparation, args.production_failure, args.unavailable_home, args.semantic_profiles, args.semantic_subjects, args.semantic_completion, args.semantic_layout, args.semantic_completion_pair, args.semantic_search, args.semantic_list, args.semantic_keyboard, args.semantic_cancellation, args.semantic_journey, semantic_viewport=args.semantic_viewport, semantic_comparison=args.semantic_comparison, motion_geometry=args.motion_geometry, creator_journey=args.creator_journey, saved_status=args.saved_status, creator_barrel=args.creator_barrel, state_grid=args.state_grid, motion_comparison=args.motion_comparison, texture_coverage=args.texture_coverage)
    missing_marker = fixture / '.lootr-styled-startup-missing'
    if args.startup_missing_settings:
        (fixture / 'config/lootr_styled/settings.json').unlink()
        missing_marker.write_text('First-install source creation in the owned fixture\n')
    else:
        missing_marker.unlink(missing_ok=True)
    chooser_choice = None
    if args.production_chooser and args.local_profile:
        title = json.loads((args.local_profile / 'profile.json').read_text())['title']
        if not isinstance(title, str) or not 3 <= len(title) <= 160:
            raise ValueError('The chooser fixture requires a local title of 3 to 160 characters')
        chooser_choice = dict(id='lootr_styled_local:fixture', title=title, query=title[:32])
    if not args.run:
        print(json.dumps({'prepared': str(fixture.relative_to(ROOT)), 'artifact': product.name, 'sha256': digest(product)}))
        return
    with (fixture / 'launcher.log').open('w') as output:
        process = subprocess.Popen(command, cwd=ROOT, stdout=output, stderr=subprocess.STDOUT)
        try:
            result = process.wait(timeout=240)
        except subprocess.TimeoutExpired:
            pid_file = fixture / '.lootr-styled-probe-pid'
            if pid_file.is_file():
                pid = int(pid_file.read_text().strip())
                command_name = subprocess.run(['ps', '-p', str(pid), '-o', 'comm='], text=True, capture_output=True).stdout.strip()
                custody = subprocess.run(['lsof', '-a', '-p', str(pid), '-d', 'cwd', '-Fn'], text=True, capture_output=True).stdout.splitlines()
                if command_name.endswith('/java') and f'n{fixture}' in custody:
                    os.kill(pid, signal.SIGTERM)
                    for _ in range(100):
                        if subprocess.run(['ps', '-p', str(pid)], stdout=subprocess.DEVNULL).returncode != 0:
                            break
                        time.sleep(.1)
            process.terminate()
            process.wait(timeout=15)
            raise RuntimeError('Native fixture timed out; inspect its owned JVM before retrying')
    report = fixture / 'lootr-styled-probe-report.json'
    data = json.loads(report.read_text()) if report.is_file() else None
    if (result != 0 or data is None or data.get('passed') is not True
            or data.get('artifactSha256') != digest(product)
            or ('unavailableHome' in data) != args.unavailable_home
            or ('isolatedGraphic' in data) != args.graphics_only
            or ('sharedGraphicHost' in data) != args.preview_host
            or ('productionViewport' in data) != args.production_viewport
            or ('productionClose' in data) != args.production_close
            or ('productionPreparation' in data) != args.production_preparation
            or ('productionEffects' in data) != args.production_effects
            or ('productionDocument' in data) != args.production_document
            or ('productionInput' in data) != args.production_input
            or ('savedStatus' in data) != args.saved_status
            or ('creatorJourney' in data) != args.creator_journey
            or ('semanticComparison' in data) != (args.semantic_comparison and not args.motion_comparison)
            or ('composedBranches' in data) != args.motion_comparison
            or ('semanticProfiles' in data) != args.semantic_profiles
            or ('semanticList' in data) != args.semantic_list
            or ('semanticSearch' in data) != args.semantic_search
            or ('semanticCompletion' in data) != args.semantic_completion
            or ('productionChooser' in data) != args.production_chooser
            or ('productionFailure' in data) != args.production_failure
            or ('productionOperation' in data) != args.production_operation
            or ('productionLocale' in data) != args.production_locale):
        raise RuntimeError(f'Client did not pass; inspect {fixture.relative_to(ROOT)}/launcher.log and report')
    if args.saved_status:
        status = data['savedStatus']
        for key in ('integrationLocationMatchesDestination', 'dirtyDoesNotWrite', 'hiddenFreshReview', 'hiddenFreshUndo', 'hiddenFreshRedo', 'hiddenFreshDefaults', 'hiddenFreshDefaultsUndo', 'saveDoesNotApply', 'savedReloadNeededVisible', 'matchingAppliedRevisionQuiet', 'combinedDraftDoesNotWriteOrApply', 'combinedActionSavesAndAppliesExactRevision', 'combinedAppliedRevisionQuiet', 'profilesKeepsOwnerAndTaskActions', 'pageHistoryDirtyDraft', 'nativePageBack', 'nativePageForward', 'settingsInspectionRouteRestored', 'sameOwnerAndClosed', 'allFinalLedgersZero'):
            if status.get(key) is not True:
                raise ValueError(f'Saved status did not qualify {key}')
        for name in ('status-saved.png', 'status-applied.png', 'status-combined.png', 'status-profiles.png'):
            if not (fixture / name).is_file():
                raise ValueError(f'Missing actual saved-status image: {name}')
    if args.creator_journey:
        creator = data['creatorJourney']
        if creator.get('subject') != ('barrel' if args.creator_barrel else 'chest'):
            raise ValueError('Creator subject differs from selected fixture')
        if args.creator_barrel:
            for key in ('barrelAcceptedByNativeList', 'artworkAloneDoesNotSelectCustomModelBinding', 'explicitSelectOnlyModels', 'explicitSelectBothRoles', 'modelOnlySurfaceChanged', 'modelsAuditionUsesNewSurface', 'appliedUsesNewSurface'):
                if creator.get(key) is not True:
                    raise ValueError(f'Barrel creator did not qualify {key}')
        for key in ('complete', 'originalCopiesRetained', 'auditionSameOriginalDraftAndFile', 'twoPanesForEditedCopy', 'sourceFileStableBeforeSave', 'explicitSelectOnlyArtwork', 'savedAndAppliedExactSource', 'appliedAOnly', 'allFinalLedgersZero'):
            if creator.get(key) is not True:
                raise RuntimeError(f'Creator journey did not prove {key}')
        if creator.get('markerPixels', 0) <= 0 or creator['textureBeforeSha256'] == creator['textureAfterSha256']:
            raise RuntimeError('Creator marker did not change actual texture content')
        for name in ('creator-export', 'creator-artwork-preview', 'creator-applied'):
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Creator capture missing: {name}')
    if args.state_grid:
        require_state_grid(data, fixture)
    if args.motion_geometry:
        witness = data['isolatedGraphic']
        if witness.get('motionGeometry') is not True or witness.get('remainingKnownNativeBytes') != 0 or witness.get('remainingNativeObjects') != 0:
            raise RuntimeError('Motion geometry witness or actual retirement failed')
        rows = [row for row in witness['subjects'] if row['container'] == 'chest']
        if len(rows) != 2 or not all(row.get('evaluatedMotion') and row.get('nativeUseObserved') and row.get('actualReleaseConfirmed') for row in rows):
            raise RuntimeError('Actual detached motion geometry was not rendered and retired')
    if args.motion_comparison:
        require_composed_motion(data, quiet_equal=True)
        for row in data['composedBranches']['frames']:
            if not (fixture / (row['name'] + '.png')).is_file():
                raise RuntimeError(f"Motion capture missing: {row['name']}")
    elif args.semantic_comparison:
        comparison = data['semanticComparison']
        for key in ('complete', 'automaticCurrentWithoutPrepare', 'equalSelectedHidden', 'changedSelectionShowsTwoPanes', 'bothRenderedWithSharedEditedCamera', 'stackedAtNarrowWindow', 'sideBySideRestored', 'reflowRetainsDraftCameraAndFrozenInputs', 'originalOwnerUndoHidesB', 'sourceAndAppliedGenerationUnchanged', 'allFinalLedgersZero', 'duplicateNavigationTooltipRemoved', 'ordinaryWheelUnconsumedAndCameraUnchanged', 'nativePlainDragOrbits', 'nativeShiftDragPans', 'nativeShiftWheelZoom', 'ordinaryWheelScrollsPageWithoutZoom', 'cameraInputDoesNotPrepareOrRead'):
            if comparison.get(key) is not True:
                raise RuntimeError(f'Comparison did not prove {key}')
        help_text = comparison.get('navigationHelpList', '')
        if len(help_text.splitlines()) < 4 or ';' in help_text:
            raise RuntimeError('Comparison navigation help is not a readable list')
        for name in ('current', 'subject-fraction', 'selected', 'rotated', 'stacked', 'returned', 'navigation-list', 'restored'):
            if not (fixture / f'comparison-{name}.png').is_file():
                raise RuntimeError(f'Comparison capture missing: {name}')
    if args.semantic_profiles and data['semanticProfiles'].get('complete') is not True:
        raise RuntimeError('Semantic profile fixture did not complete')
    if args.semantic_profiles and data['semanticProfiles'].get('header', {}).get('complete') is not True:
        raise RuntimeError('Semantic profile header history did not complete')
    if args.semantic_profiles:
        inspection_feedback = require_semantic_inspection_feedback(data)
        action_help = require_semantic_action_help(data)
    if args.semantic_viewport:
        require_persistent_home(data)
        require_semantic_viewport(data)
        require_captured_parent_reflow(data)
        for name in VIEWPORT_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Viewport capture missing: {name}')
    elif args.semantic_profiles and 'viewportNavigation' in data['semanticProfiles']:
        raise RuntimeError('Unexpected semantic viewport scope')
    if args.semantic_list:
        require_semantic_list(data)
        for name in LIST_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'List capture missing: {name}')
    if args.semantic_search:
        require_semantic_search(data)
        for name in SEARCH_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Search capture missing: {name}')
    if args.semantic_completion_pair:
        require_semantic_completion_pair(data)
        for name in COMPLETION_PAIR_CAPTURES:
            path = fixture / (name + '.png')
            if not path.is_file() or not path.stat().st_size:
                raise RuntimeError(f'Paired completion capture missing: {name}')
    elif args.semantic_completion:
        if data['semanticCompletion'].get('paired') is True:
            raise RuntimeError('Unexpected paired completion scope')
        require_semantic_completion(data)
    if args.semantic_journey:
        require_semantic_journey(data)
        for name in CAMERA_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Camera capture missing: {name}')
    if args.semantic_cancellation:
        require_semantic_cancellation(data)
        for name in CANCELLATION_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Cancellation capture missing: {name}')
    elif args.semantic_profiles and 'cancellation' in data['semanticProfiles']:
        raise RuntimeError('Unexpected semantic cancellation scope')
    if args.semantic_keyboard:
        require_semantic_keyboard(data)
        for name in KEYBOARD_CAPTURES:
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Keyboard capture missing: {name}')
    elif args.semantic_profiles and 'keyboard' in data['semanticProfiles']:
        raise RuntimeError('Unexpected semantic keyboard scope')
    if args.semantic_layout:
        require_semantic_layout(data, expected_inputs=18 if args.semantic_journey else 4)
        for name in LAYOUT_CAPTURES:
            path = fixture / (name + '.png')
            if not path.is_file() or not path.stat().st_size:
                raise RuntimeError(f'Semantic layout capture missing: {name}')
    elif args.semantic_profiles and 'layouts' in data['semanticProfiles']:
        raise RuntimeError('Unexpected semantic layout scope')
    if args.semantic_subjects:
        require_semantic_subjects(data)
    elif args.semantic_profiles and 'subjectMatrix' in data['semanticProfiles']:
        raise RuntimeError('Unexpected semantic subject scope')
    require_runtime_artifacts(data, fixture, args.semantic_viewport, args.motion_comparison)
    if data.get('nativeWidgetsComplete') is True:
        require_header_offers(data)
        require_unopened_home(data)
        require_fresh_captions(data)
        draws = data['nativeWidgets'].get('operationHeaderCaptureDraws')
        if (type(draws) is not int or draws < 4
                or not (fixture / 'reform-operation.png').is_file()):
            raise RuntimeError('Operation header lacks a retained same-root drawn capture')
    if args.unavailable_home:
        require_unavailable_home(data)
        if not (fixture / 'unavailable-home.png').is_file():
            raise RuntimeError('Unavailable Home capture missing')
    if args.preview_host or args.production_shutdown:
        require_renderer_shutdown(data, fixture, product, args.target)
    if args.production_shutdown and data['rendererShutdown'].get('productionTask') is not True:
        raise RuntimeError('Shutdown did not observe the registered production preview')
    if args.production_shutdown:
        require_production_discard(data)
    if args.production_document:
        require_production_document(data)
    if args.production_input:
        require_production_input(data)
        require_filtered_actions(data)
        for name in ('production-input-narrow', 'production-input-returned', 'production-input-filtered', 'production-input-filtered-defaults',
                     'production-input-filtered-redo', 'production-input-filtered-reloaded'):
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Production input capture missing: {name}')
    if args.production_locale:
        require_production_locale(data)
        for name in ('production-locale-changed', 'production-locale-restored'):
            path = fixture / (name + '.png')
            if not path.is_file() or not path.stat().st_size:
                raise RuntimeError(f'Production locale capture missing: {name}')
    if args.production_operation:
        require_production_operation(data)
        for name in ('production-operation-narrow', 'production-operation-returned', 'production-operation-completed'):
            path = fixture / (name + '.png')
            if not path.is_file() or not path.stat().st_size:
                raise RuntimeError(f'Production operation capture missing: {name}')
    if args.production_chooser:
        require_production_chooser(data, chooser_choice)
        for name in ('production-chooser-narrow', 'production-chooser-returned',
                     'production-chooser-missing-narrow', 'production-chooser-missing-returned',
                     'production-inspection-narrow',
                     *(f'production-inspection-comparison-{i}' for i in range(4))):
            if not (fixture / (name + '.png')).is_file():
                raise RuntimeError(f'Production chooser capture missing: {name}')
    if args.production_failure:
        require_production_failure(data)
        if not (fixture / 'production-failure-tint.png').is_file():
            raise RuntimeError('Production preview failure capture missing')
    if args.production_preparation:
        require_production_preparation(data)
    if args.production_effects:
        require_production_effects(data)
        require_effect_captures(fixture)
    if args.production_close:
        require_production_close(data)
    if args.production_viewport:
        require_production_viewport(data)
        require_production_cost(data)
    if args.preview_host:
        require_preview_combinations(data, fixture)
        require_preview_authority(data)
        require_preview_cleanup_failure(data)
        require_preview_cleanup_modes(data)
        require_preview_review(data)
        require_preview_selection_states(data, fixture)
    if args.texture_coverage:
        require_texture_coverage(data)
    summary = {'target': args.target, 'mode': args.mode, 'scope': 'texture-coverage' if args.texture_coverage else 'motion-comparison' if args.motion_comparison else 'saved-status' if args.saved_status else 'creator-journey' if args.creator_journey else 'motion-geometry' if args.motion_geometry else 'semantic-comparison' if args.semantic_comparison else 'semantic-viewport' if args.semantic_viewport else 'semantic-journey' if args.semantic_journey else 'semantic-cancellation' if args.semantic_cancellation else 'semantic-keyboard' if args.semantic_keyboard else 'semantic-list' if args.semantic_list else 'semantic-search' if args.semantic_search else 'semantic-completion-pair' if args.semantic_completion_pair else 'semantic-layout' if args.semantic_layout else 'semantic-completion' if args.semantic_completion else 'semantic-subjects' if args.semantic_subjects else 'semantic-profiles' if args.semantic_profiles else 'unavailable-home' if args.unavailable_home else 'production-failure' if args.production_failure else 'production-preparation' if args.production_preparation else 'production-locale' if args.production_locale else 'production-operation' if args.production_operation else 'production-chooser' if args.production_chooser else 'production-input' if args.production_input else 'production-document' if args.production_document else 'production-effects' if args.production_effects else 'production-close' if args.production_close else 'production-viewport' if args.production_viewport else 'production-shutdown' if args.production_shutdown else 'preview-host' if args.preview_host else 'graphics-only' if args.graphics_only else 'settings-and-resources', 'artifactSha256': digest(product), 'snapshots': len(data.get('snapshots', [])), 'report': str(report.relative_to(ROOT))}
    if args.semantic_profiles:
        summary['inspectionFeedback'] = inspection_feedback
        summary['actionHelp'] = action_help
    print(json.dumps(summary))


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, RuntimeError) as error:
        print(f'Native fixture failed: {error}', file=sys.stderr)
        sys.exit(1)

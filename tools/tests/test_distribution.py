"""Mutate the actual four-target build products to exercise packaging refusals."""

import json
import hashlib
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
from unittest.mock import Mock
import warnings
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from verify_distribution import ARTWORK_MANIFEST, archive_inventory, distribution, verify


class DistributionTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(__file__).resolve().parents[2]
        self.staged = self.root / 'build/distributions'
        selected = next(line.partition('=')[2].strip()
                        for line in (self.root / 'gradle.properties').read_text().splitlines()
                        if line.startswith('mod_version='))
        self.source = self.staged / f'lootr-styled-1.21.1-fabric-{selected}.jar'
        with zipfile.ZipFile(self.source) as archive:
            self.entries = {n: archive.read(n) for n in archive.namelist()}
        self.version = json.loads(self.entries['fabric.mod.json'])['version']
        self.assertEqual(selected, self.version)
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)

    def write(self, entries):
        path = Path(self.temp.name, 'candidate.jar')
        with zipfile.ZipFile(path, 'w') as archive:
            for name, value in entries.items():
                # Preserve the intended raw ZIP name even on Windows.
                member = zipfile.ZipInfo()
                member.filename = member.orig_filename = name
                archive.writestr(member, value)
        return path

    def refused(self, entries, reason):
        with self.assertRaisesRegex(ValueError, reason):
            verify(self.write(entries), '1.21.1', 'fabric', self.version)

    def test_raw_archive_name_cannot_hide_behind_reader_normalization(self):
        for raw, normalized in (('folder\\outside.txt', 'folder/outside.txt'),
                                ('safe.txt\x00outside', 'safe.txt')):
            with self.subTest(raw=raw):
                member = zipfile.ZipInfo(raw)
                member.filename = normalized
                archive = Mock()
                archive.infolist.return_value = [zipfile.ZipInfo('LICENSE'),
                                                zipfile.ZipInfo('NOTICE'), member]
                archive.namelist.return_value = ['LICENSE', 'NOTICE', normalized]
                archive.testzip.return_value = None
                with self.assertRaisesRegex(ValueError, 'unsafe archive path'):
                    archive_inventory(archive, 'normalized reader')

    def test_actual_build_inventory(self):
        self.assertEqual(8, len(distribution(self.staged, self.version)))

    def test_fabric_source_namespace_cannot_depend_on_a_warm_build(self):
        target = Path(self.temp.name)
        for path in self.staged.glob(f'*-{self.version}.jar'):
            shutil.copy2(path, target / path.name)
        for path in self.staged.glob(f'*-{self.version}-sources.jar'):
            shutil.copy2(path, target / path.name)
        source = target / f'lootr-styled-1.21.1-fabric-{self.version}-sources.jar'
        with zipfile.ZipFile(source) as archive:
            entries = {n: archive.read(n) for n in archive.namelist()}
        original = entries['META-INF/MANIFEST.MF']
        for manifest in (b'Manifest-Version: 1.0\r\n\r\n',
                         original.replace(b'Fabric-Mapping-Namespace: intermediary',
                                          b'Fabric-Mapping-Namespace: named')):
            entries['META-INF/MANIFEST.MF'] = manifest
            with zipfile.ZipFile(source, 'w') as archive:
                for name, value in entries.items():
                    archive.writestr(name, value)
            with self.assertRaisesRegex(ValueError, 'remapped Fabric source namespace'):
                distribution(target, self.version)

    def test_foreign_classes(self):
        entries = dict(self.entries)
        entries['noobanidus/mods/lootr/Unexpected.class'] = self.entries[
            'design/inherent/lootr_styled/ResourceId.class']
        self.refused(entries, 'foreign or probe class')

    def test_installable_refuses_unsafe_archive_paths(self):
        for name in ('../outside.txt', '/absolute.txt', 'folder\\outside.txt', 'C:/outside.txt'):
            with self.subTest(name=name):
                entries = dict(self.entries)
                entries[name] = b'not a product resource'
                self.refused(entries, 'unsafe archive path')

    def test_reform_is_required_without_bundling_library_classes(self):
        self.assertFalse(any(n.startswith('design/inherent/reform/') for n in self.entries))
        for version in (None, '0.1.0', '*', '0.5.0', '>=0.5.0'):
            entries = dict(self.entries)
            metadata = json.loads(entries['fabric.mod.json'])
            if version is None:
                del metadata['depends']['reform']
            else:
                metadata['depends']['reform'] = version
            entries['fabric.mod.json'] = json.dumps(metadata).encode()
            self.refused(entries, 'wrong re:form dependency')

    def test_runtime_envelope_cannot_ship_without_its_matching_qualifier_guard(self):
        for key in ('lootr-styled-reform.properties', 'design/inherent/lootr_styled/ReformRuntime.class'):
            entries = dict(self.entries)
            del entries[key]
            self.refused(entries, 'missing re:form')
        entries = dict(self.entries)
        entries['lootr-styled-reform.properties'] += b'\nmaximumExclusive=99.0.0\n'
        self.refused(entries, 'wrong re:form runtime policy')

    def test_superseded_settings_ui_cannot_return_in_a_stale_build(self):
        entries = dict(self.entries)
        entries['design/inherent/lootr_styled/client/StyleScreen.class'] = entries['design/inherent/lootr_styled/ResourceId.class']
        self.refused(entries, 'retired settings/UI type')

    def test_loader_metadata_preserves_the_declared_api_minimum(self):
        entries = dict(self.entries)
        metadata = json.loads(entries['fabric.mod.json'])
        metadata['depends']['fabricloader'] = '>=0.19.5'
        entries['fabric.mod.json'] = json.dumps(metadata).encode()
        self.refused(entries, 'wrong Fabric Loader minimum')

        root = Path(__file__).resolve().parents[2] / 'build/distributions'
        jar = next(p for p in root.glob('lootr-styled-26.3-neoforge-*.jar') if not p.name.endswith('-sources.jar'))
        with zipfile.ZipFile(jar) as archive:
            modern = {name: archive.read(name) for name in archive.namelist()}
        name = 'META-INF/neoforge.mods.toml'
        import tomllib
        version = tomllib.loads(modern[name].decode())['mods'][0]['version']
        parsed = tomllib.loads(modern[name].decode())
        minimum = next(row['versionRange'] for row in parsed['dependencies']['lootr_styled'] if row['modId'] == 'neoforge')
        needle = f'versionRange="{minimum}"'.encode()
        self.assertEqual(1, modern[name].count(needle), 'Mutation must identify the actual packaged minimum')
        modern[name] = modern[name].replace(needle, b'versionRange="[26.3.0.22-beta,)"')
        with self.assertRaisesRegex(ValueError, 'wrong NeoForge minimum'):
            verify(self.write(modern), '26.3', 'neoforge', version)

    def test_pending_artwork_and_rig(self):
        for name in ('assets/lootr/textures/preview.png',
                     'assets/lootr_styled/preview.jem', 'assets/logo.fig', 'upstream.jar'):
            entries = dict(self.entries)
            entries[name] = b'not-admitted'
            self.refused(entries, 'unadmitted artwork/rig/archive')

    def test_menu_images_must_match_the_reviewed_exports(self):
        for name in ('assets/lootr_styled/logo.png', 'assets/lootr_styled/header.png'):
            for replacement in (None, b'not the reviewed export'):
                with self.subTest(image=name, replacement=replacement):
                    entries = dict(self.entries)
                    if replacement is None:
                        del entries[name]
                    else:
                        entries[name] = replacement
                    self.refused(entries, 'missing or changed menu artwork')

    def test_fabric_menu_icon_must_reference_the_packaged_logo(self):
        for replacement in (None, 'assets/lootr_styled/missing.png'):
            entries = dict(self.entries)
            metadata = json.loads(entries['fabric.mod.json'])
            if replacement is None:
                del metadata['icon']
            else:
                metadata['icon'] = replacement
            entries['fabric.mod.json'] = json.dumps(metadata).encode()
            self.refused(entries, 'wrong Fabric menu icon')

    def test_neoforge_menu_fields_match_each_game_version(self):
        for game, field in (('1.21.1', 'logoFile'), ('26.3', 'iconFile'), ('26.3', 'bannerFile')):
            path = self.staged / f'lootr-styled-{game}-neoforge-{self.version}.jar'
            with zipfile.ZipFile(path) as archive:
                entries = {name: archive.read(name) for name in archive.namelist()}
            metadata = 'META-INF/neoforge.mods.toml'
            text = entries[metadata].decode()
            expected = 'header.png' if field == 'bannerFile' else 'logo.png'
            needle = f'{field}="assets/lootr_styled/{expected}"'
            self.assertEqual(1, text.count(needle))
            entries[metadata] = text.replace(needle, f'{field}="missing.png"').encode()
            with self.subTest(game=game, field=field):
                with self.assertRaisesRegex(ValueError, 'wrong NeoForge menu artwork'):
                    verify(self.write(entries), game, 'neoforge', self.version)

    def test_source_archives_also_require_menu_images(self):
        target = Path(self.temp.name)
        for path in self.staged.glob('*.jar'):
            shutil.copy2(path, target / path.name)
        source = target / f'lootr-styled-1.21.1-fabric-{self.version}-sources.jar'
        with zipfile.ZipFile(source) as archive:
            entries = {name: archive.read(name) for name in archive.namelist()
                       if name != 'assets/lootr_styled/header.png'}
        with zipfile.ZipFile(source, 'w') as archive:
            for name, value in entries.items():
                archive.writestr(name, value)
        with self.assertRaisesRegex(ValueError, 'missing or changed menu artwork'):
            distribution(target, self.version)

    def test_default_artwork_cannot_be_missing_or_changed(self):
        image = 'assets/lootr_styled/textures/default/chest.png'
        entries = dict(self.entries)
        del entries[image]
        self.refused(entries, 'missing or duplicate default artwork')
        entries = dict(self.entries)
        entries[image] = b'changed'
        self.refused(entries, 'changed default artwork')

    def test_candidate_cannot_redeclare_its_own_artwork_inventory(self):
        entries = dict(self.entries)
        image = 'assets/lootr_styled/textures/default/chest.png'
        entries[image] = b'changed'
        manifest = json.loads(entries[ARTWORK_MANIFEST])
        manifest['files'][image] = hashlib.sha256(entries[image]).hexdigest()
        entries[ARTWORK_MANIFEST] = json.dumps(manifest).encode()
        self.refused(entries, 'missing or changed default artwork manifest')

    def test_default_model_cannot_be_changed_or_reintroduce_retired_carrier(self):
        entries = dict(self.entries)
        entries['assets/lootr_styled/models/block/barrel/default/unlooted_open.json'] = b'{}'
        self.refused(entries, 'missing or changed Default model')
        entries = dict(self.entries)
        entries['assets/lootr_styled/models/block/barrel_clasps.json'] = b'{}'
        self.refused(entries, 'retired barrel carrier')

    def test_verification_consumer_cannot_ship(self):
        entries = dict(self.entries)
        entries['design/inherent/lootr_styled/verification/NativeProbe.class'] = self.entries[
            'design/inherent/lootr_styled/ResourceId.class']
        self.refused(entries, 'verification-only code')

    def test_vanilla_model_override(self):
        entries = dict(self.entries)
        entries['assets/minecraft/models/block/barrel.json'] = b'{}'
        self.refused(entries, 'vanilla resource override')

    def test_wrong_java_baseline(self):
        entries = dict(self.entries)
        key = 'design/inherent/lootr_styled/ResourceId.class'
        entries[key] = entries[key][:6] + (69).to_bytes(2, 'big') + entries[key][8:]
        self.refused(entries, 'unsupported Java baseline')

    def test_wrong_side_or_dependency(self):
        for update in ({'environment': '*'}, {'depends': {'minecraft': '26.3'}}):
            entries = dict(self.entries)
            metadata = json.loads(entries['fabric.mod.json'])
            metadata.update(update)
            entries['fabric.mod.json'] = json.dumps(metadata).encode()
            self.refused(entries, 'identity or side|dependency scope')

    def test_legacy_renderer_api_is_declared(self):
        entries = dict(self.entries)
        metadata = json.loads(entries['fabric.mod.json'])
        del metadata['depends']['fabric-renderer-api-v1']
        entries['fabric.mod.json'] = json.dumps(metadata).encode()
        self.refused(entries, 'missing required renderer API')

    def test_duplicate_members(self):
        path = self.write(self.entries)
        with warnings.catch_warnings():
            warnings.simplefilter('ignore', UserWarning)
            with zipfile.ZipFile(path, 'a') as archive:
                archive.writestr('fabric.mod.json', self.entries['fabric.mod.json'])
        with self.assertRaisesRegex(ValueError, 'duplicate or corrupt'):
            verify(path, '1.21.1', 'fabric', self.version)

    def test_unadmitted_distribution_artifact(self):
        target = Path(self.temp.name)
        for path in self.staged.glob('*.jar'):
            shutil.copyfile(path, target / path.name)
        shutil.copyfile(self.source, target / 'unadmitted.jar')
        with self.assertRaisesRegex(ValueError, 'missing or unadmitted'):
            distribution(target, self.version)

    def source_fixture(self):
        target = Path(self.temp.name, 'distribution')
        target.mkdir()
        for path in self.staged.glob('*.jar'):
            shutil.copyfile(path, target / path.name)
        sources = target / self.source.name.replace('.jar', '-sources.jar')
        with zipfile.ZipFile(sources) as archive:
            entries = {name: archive.read(name) for name in archive.namelist()}
        return target, sources, entries

    def test_sources_refuse_unsafe_archive_paths(self):
        target, sources, original = self.source_fixture()
        for name in ('../outside.txt', '/absolute.txt', 'folder\\outside.txt', 'C:/outside.txt'):
            with self.subTest(name=name):
                entries = dict(original)
                entries[name] = b'not a source resource'
                shutil.copyfile(self.write(entries), sources)
                with self.assertRaisesRegex(ValueError, 'unsafe archive path'):
                    distribution(target, self.version)

    def test_sources_require_both_license_notices(self):
        target, sources, original = self.source_fixture()
        for name in ('LICENSE', 'NOTICE'):
            with self.subTest(name=name):
                entries = dict(original)
                del entries[name]
                shutil.copyfile(self.write(entries), sources)
                with self.assertRaisesRegex(ValueError, 'missing or duplicate'):
                    distribution(target, self.version)

    def test_sources_refuse_foreign_code_and_compiled_classes(self):
        target, sources, original = self.source_fixture()
        for name in ('foreign/Donor.java', 'design/inherent/lootr_styled/Unexpected.class'):
            with self.subTest(name=name):
                entries = dict(original)
                entries[name] = b'not admitted source code'
                shutil.copyfile(self.write(entries), sources)
                with self.assertRaisesRegex(ValueError, 'foreign or compiled source member'):
                    distribution(target, self.version)

    def test_sources_refuse_duplicate_members(self):
        target, sources, entries = self.source_fixture()
        with warnings.catch_warnings():
            warnings.simplefilter('ignore', UserWarning)
            with zipfile.ZipFile(sources, 'a') as archive:
                archive.writestr('NOTICE', entries['NOTICE'])
        with self.assertRaisesRegex(ValueError, 'duplicate or corrupt'):
            distribution(target, self.version)


if __name__ == '__main__':
    unittest.main()

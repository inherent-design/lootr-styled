"""Candidate intake refuses absent, altered and ambiguous library inputs before native launch."""

import hashlib
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import reform


class ReformInputTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        (self.root / 'gradle').mkdir()
        self.version = '0.2.0-dev.55'
        self.bytes = b'owned candidate test bytes'
        self.pins = {'version': self.version, 'artifacts': {'neoforge-1_21_1': hashlib.sha256(self.bytes).hexdigest()}}
        (self.root / 'gradle/reform.json').write_text(json.dumps(self.pins))
        self.patch = patch.object(reform, 'ROOT', self.root)
        self.patch.start()
        self.addCleanup(self.patch.stop)

    def test_unpublished_candidate_requires_explicit_repository(self):
        with self.assertRaisesRegex(ValueError, '--reform-repository'):
            reform.dependency('neoforge-1_21_1')
        with self.assertRaisesRegex(ValueError, 'Unknown re:form target'):
            reform.dependency('invented-target', self.root)

    def test_exact_module_and_bytes_are_required(self):
        repo = self.root / 'repository'
        path = repo / 'design/inherent/reform-neoforge-1.21.1' / self.version
        path.mkdir(parents=True)
        jar = path / f'reform-neoforge-1.21.1-{self.version}.jar'
        with self.assertRaisesRegex(ValueError, 'Missing or changed'):
            reform.dependency('neoforge-1_21_1', repo)
        jar.write_bytes(self.bytes)
        self.assertEqual(jar.resolve(), reform.dependency('neoforge-1_21_1', repo)['jar'])
        jar.write_bytes(self.bytes + b'changed')
        with self.assertRaisesRegex(ValueError, 'Missing or changed'):
            reform.dependency('neoforge-1_21_1', repo)


class RuntimeAdmissionPolicyTest(unittest.TestCase):
    def pins(self, **changes):
        return {'version': '0.5.0', 'apiMinimum': '0.5.0', 'apiMaximumExclusive': '0.6.0',
                'runtimeDevelopmentVersions': [], **changes}

    def test_stable_envelope_does_not_change_exact_build_inputs(self):
        policy = reform.runtime_policy(self.pins())
        self.assertEqual('>=0.5.0 <0.6.0', policy['fabric'])
        self.assertEqual('[0.5.0,0.6.0)', policy['neoforge'])
        self.assertEqual('0.5.0', policy['properties']['baseline'])

    def test_floor_candidate_exception_uses_fabric_or_without_maven_unions(self):
        policy = reform.runtime_policy(self.pins(version='0.5.0-dev.7', runtimeDevelopmentVersions=['0.5.0-dev.7']))
        self.assertEqual(['>=0.5.0 <0.6.0', '=0.5.0-dev.7'], policy['fabric'])
        self.assertEqual('[0.5.0,0.6.0)', policy['neoforge'])
        policy = reform.runtime_policy(self.pins(version='0.5.1-dev.7', runtimeDevelopmentVersions=['0.5.1-dev.7']))
        self.assertEqual('[0.5.0,0.6.0)', policy['neoforge'])

    def test_reviewed_floor_rc_has_disjoint_exact_maven_alternative(self):
        policy = reform.runtime_policy(self.pins(version='0.5.0-rc.1', runtimeDevelopmentVersions=['0.5.0-rc.1']))
        self.assertEqual(['>=0.5.0 <0.6.0', '=0.5.0-rc.1'], policy['fabric'])
        self.assertEqual('[0.5.0-rc.1],[0.5.0,0.6.0)', policy['neoforge'])
        later = reform.runtime_policy(self.pins(version='0.5.1-rc.1', runtimeDevelopmentVersions=['0.5.1-rc.1']))
        self.assertEqual('[0.5.0,0.6.0)', later['neoforge'])
        with self.assertRaises(ValueError):
            reform.runtime_policy(self.pins(version='0.5.0-rc.1+build.1', runtimeDevelopmentVersions=['0.5.0-rc.1+build.1']))

    def test_unknown_candidate_and_qualifier_schemes_are_not_exceptions(self):
        for changes in ({'version': '0.5.1-dev.7'}, {'runtimeDevelopmentVersions': ['0.5.1-beta.1']},
                        {'runtimeDevelopmentVersions': ['0.6.0-dev.1']}, {'apiMinimum': '0.5.0-rc.1'},
                        {'runtimeDevelopmentVersions': ['0.5.1-dev.1', '0.5.1-dev.1']},
                        {'apiMaximumExclusive': '0.4.0'}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                reform.runtime_policy(self.pins(**changes))

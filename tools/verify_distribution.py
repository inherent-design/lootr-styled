"""Inspect installable artifacts, not development classpaths or upstream metadata labels."""

import argparse
import json
import hashlib
from pathlib import Path, PurePosixPath, PureWindowsPath
import struct
import tomllib
import zipfile

from reform import runtime_policy


TARGET_ROWS = json.loads((Path(__file__).resolve().parents[1] / 'gradle/minecraft-targets.json').read_text())['targets']
TARGETS = {row['game']: row['java'] + 44 for row in TARGET_ROWS}
ARTWORK_MANIFEST = 'lootr-styled-artwork.json'
MODEL_MANIFEST = 'lootr-styled-content.json'
MENU_ARTWORK = {
    'assets/lootr_styled/logo.png': ('logo.png', (1024, 1024)),
    'assets/lootr_styled/header.png': ('header.png', (2048, 512)),
}
REFORM_RUNTIME = runtime_policy()
VERSIONS = tomllib.loads((Path(__file__).resolve().parents[1] / 'gradle/libs.versions.toml').read_text())['versions']
RETIRED_TYPES = (
    'design/inherent/lootr_styled/client/StyleScreen',
    'design/inherent/lootr_styled/client/ProfilePicker',
    'design/inherent/lootr_styled/client/ExportScreen',
    'design/inherent/lootr_styled/client/ReasonScreen',
    'design/inherent/lootr_styled/client/NativePanel',
    'design/inherent/lootr_styled/profile/ClientConfiguration',
)


def retired_settings_inventory(names, label):
    for name in names:
        if any(name == old + suffix or name.startswith(old + '$')
               for old in RETIRED_TYPES for suffix in ('.class', '.java')):
            raise ValueError(f'{label}: retired settings/UI type {name}')


def archive_inventory(archive, label):
    members = archive.infolist()
    names = [member.filename for member in members]
    for member in members:
        name = member.orig_filename
        if (name != member.filename or name.startswith('/') or '\\' in name
                or '..' in PurePosixPath(name).parts or PureWindowsPath(name).drive):
            raise ValueError(f'{label}: unsafe archive path {name}')
    if len(names) != len(set(names)) or archive.testzip() is not None:
        raise ValueError(f'{label}: duplicate or corrupt archive members')
    for required in ('LICENSE', 'NOTICE'):
        if names.count(required) != 1:
            raise ValueError(f'{label}: missing or duplicate {required}')
    return names


def artwork_inventory(archive, label):
    manifest = (Path(__file__).resolve().parents[1] / 'resources' / ARTWORK_MANIFEST).read_bytes()
    names = archive.namelist()
    if names.count(ARTWORK_MANIFEST) != 1 or archive.read(ARTWORK_MANIFEST) != manifest:
        raise ValueError(f'{label}: missing or changed default artwork manifest')
    approved = json.loads(manifest)['files']
    if len(approved) != 14:
        raise ValueError('Default artwork inventory must contain twelve native images and two shared material maps')
    for name, digest in approved.items():
        if names.count(name) != 1:
            raise ValueError(f'{label}: missing or duplicate default artwork {name}')
        if hashlib.sha256(archive.read(name)).hexdigest() != digest:
            raise ValueError(f'{label}: changed default artwork {name}')
    for name, (source, dimensions) in MENU_ARTWORK.items():
        expected = (Path(__file__).resolve().parents[1] / 'assets' / source).read_bytes()
        if (expected[:8] != b'\x89PNG\r\n\x1a\n' or len(expected) < 24
                or struct.unpack('>II', expected[16:24]) != dimensions):
            raise ValueError(f'{label}: invalid menu artwork source {source}')
        if names.count(name) != 1 or archive.read(name) != expected:
            raise ValueError(f'{label}: missing or changed menu artwork {name}')
    for name in names:
        if (name.lower().endswith(('.png', '.jem', '.jpm', '.zip', '.jar', '.fig'))
                and name not in approved and name not in MENU_ARTWORK):
            raise ValueError(f'{label}: unadmitted artwork/rig/archive {name}')
    model_manifest = (Path(__file__).resolve().parents[1] / 'resources' / MODEL_MANIFEST).read_bytes()
    if names.count(MODEL_MANIFEST) != 1 or archive.read(MODEL_MANIFEST) != model_manifest:
        raise ValueError(f'{label}: missing or changed Default model manifest')
    models = json.loads(model_manifest)['files']
    if len(models) != 8:
        raise ValueError('Default model inventory must contain four states and two UV variants')
    for name, entry in models.items():
        if names.count(name) != 1 or hashlib.sha256(archive.read(name)).hexdigest() != entry['sha256']:
            raise ValueError(f'{label}: missing or changed Default model {name}')
    for name in names:
        if name == 'assets/lootr_styled/models/block/barrel_clasps.json':
            raise ValueError(f'{label}: retired barrel carrier')
        if (name.startswith('assets/lootr_styled/models/block/barrel/default/')
                and not name.endswith('/') and name not in models):
            raise ValueError(f'{label}: unadmitted Default model {name}')


def verify(path, minecraft, loader, version):
    with zipfile.ZipFile(path) as archive:
        names = archive_inventory(archive, path.name)
        if names.count('design/inherent/lootr_styled/ResourceId.class') != 1:
            raise ValueError(f'{path.name}: missing or duplicate ResourceId.class')
        artwork_inventory(archive, path.name)
        policy_name = 'lootr-styled-reform.properties'
        if names.count(policy_name) != 1:
            raise ValueError(f'{path.name}: missing re:form runtime policy')
        values = dict(line.split('=', 1) for line in archive.read(policy_name).decode().splitlines() if line)
        if values != REFORM_RUNTIME['properties']:
            raise ValueError(f'{path.name}: wrong re:form runtime policy')
        if 'design/inherent/lootr_styled/ReformRuntime.class' not in names:
            raise ValueError(f'{path.name}: missing re:form qualifier guard')
        retired_settings_inventory(names, path.name)
        for name in names:
            if name.startswith('design/inherent/lootr_styled/verification/'):
                raise ValueError(f'{path.name}: verification-only code {name}')
            if name.startswith('assets/minecraft/'):
                raise ValueError(f'{path.name}: unexpected vanilla resource override {name}')
            if name.endswith('.class'):
                if not name.startswith('design/inherent/lootr_styled/') or '/probe/' in name:
                    raise ValueError(f'{path.name}: foreign or probe class {name}')
                data = archive.read(name)
                if len(data) < 8 or data[:4] != b'\xca\xfe\xba\xbe':
                    raise ValueError(f'{path.name}: malformed class {name}')
                if struct.unpack('>H', data[6:8])[0] > TARGETS[minecraft]:
                    raise ValueError(f'{path.name}: unsupported Java baseline {name}')
        if loader == 'fabric':
            value = json.loads(archive.read('fabric.mod.json'))
            if (value['id'], value['version'], value['environment']) != ('lootr_styled', version, 'client'):
                raise ValueError(f'{path.name}: wrong Fabric identity or side')
            if value.get('icon') != 'assets/lootr_styled/logo.png':
                raise ValueError(f'{path.name}: wrong Fabric menu icon')
            if (value['depends']['minecraft'] != minecraft or not value['depends'].get('lootr')
                    or not value['depends'].get('fabric-command-api-v2')):
                raise ValueError(f'{path.name}: wrong Fabric dependency scope')
            if value['depends'].get('reform') != REFORM_RUNTIME['fabric']:
                raise ValueError(f'{path.name}: wrong re:form dependency')
            if value['depends'].get('fabricloader') != f'>={VERSIONS["minimum-fabric-loader"]}':
                raise ValueError(f'{path.name}: wrong Fabric Loader minimum')
            if minecraft == '1.21.1' and not value['depends'].get('fabric-renderer-api-v1'):
                raise ValueError(f'{path.name}: missing required renderer API')
            if 'META-INF/neoforge.mods.toml' in names:
                raise ValueError(f'{path.name}: mixed loader metadata')
        else:
            value = tomllib.loads(archive.read('META-INF/neoforge.mods.toml').decode())
            mod = value['mods']
            if len(mod) != 1 or (mod[0]['modId'], mod[0]['version']) != ('lootr_styled', version):
                raise ValueError(f'{path.name}: wrong NeoForge identity')
            expected_menu = ({'iconFile': 'assets/lootr_styled/logo.png', 'iconBlur': False,
                              'bannerFile': 'assets/lootr_styled/header.png'}
                             if minecraft == '26.3' else
                             {'logoFile': 'assets/lootr_styled/logo.png', 'logoBlur': False})
            if (any(mod[0].get(key) != entry for key, entry in expected_menu.items())
                    or (minecraft == '26.3' and 'logoFile' in mod[0])):
                raise ValueError(f'{path.name}: wrong NeoForge menu artwork')
            dependencies = {d['modId']: d for d in value['dependencies']['lootr_styled']}
            if set(dependencies) != {'minecraft', 'neoforge', 'lootr', 'reform'}:
                raise ValueError(f'{path.name}: wrong required dependency set')
            if (dependencies['reform']['versionRange'] != REFORM_RUNTIME['neoforge']
                    or dependencies['reform']['type'] != 'required'):
                raise ValueError(f'{path.name}: wrong re:form dependency')
            if dependencies['minecraft']['versionRange'] != f'[{minecraft}]':
                raise ValueError(f'{path.name}: wrong Minecraft dependency')
            minimum = VERSIONS['minimum-neoforge-modern' if minecraft == '26.3' else 'minimum-neoforge-legacy']
            if dependencies['neoforge']['versionRange'] != f'[{minimum},)':
                raise ValueError(f'{path.name}: wrong NeoForge minimum')
            if any(d['side'] != 'CLIENT' for d in dependencies.values()):
                raise ValueError(f'{path.name}: nonclient dependency')
            if 'fabric.mod.json' in names:
                raise ValueError(f'{path.name}: mixed loader metadata')


def distribution(root, version):
    found = []
    for target in TARGET_ROWS:
        minecraft, loader = target['game'], target['loader']
        prefix = f'lootr-styled-{minecraft}-{loader}-{version}'
        path = root / f'{prefix}.jar'
        verify(path, minecraft, loader, version)
        sources = root / f'{prefix}-sources.jar'
        with zipfile.ZipFile(sources) as archive:
            names = archive_inventory(archive, sources.name)
            if minecraft == '1.21.1' and loader == 'fabric':
                manifest = (archive.read('META-INF/MANIFEST.MF').splitlines()
                            if names.count('META-INF/MANIFEST.MF') == 1 else [])
                if (b'Fabric-Jar-Type: sources' not in manifest
                        or b'Fabric-Mapping-Namespace: intermediary' not in manifest):
                    raise ValueError(f'{sources.name}: expected remapped Fabric source namespace')
            retired_settings_inventory(names, sources.name)
            if any(n.startswith('design/inherent/lootr_styled/verification/') for n in names):
                raise ValueError(f'{sources.name}: verification-only sources')
            if 'design/inherent/lootr_styled/ResourceId.java' not in names:
                raise ValueError(f'{sources.name}: missing or corrupt own sources')
            for name in names:
                if name.endswith('.class') or (name.endswith('.java')
                        and not name.startswith('design/inherent/lootr_styled/')):
                    raise ValueError(f'{sources.name}: foreign or compiled source member {name}')
            artwork_inventory(archive, sources.name)
        found.extend((path.name, sources.name))
    if sorted(p.name for p in root.glob('*.jar')) != sorted(found):
        raise ValueError('Distribution contains missing or unadmitted JARs')
    return found


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('version', help='Exact mod_version from gradle.properties')
    args = parser.parse_args()
    files = distribution(Path(__file__).resolve().parents[1] / 'build/distributions', args.version)
    print(f'{len(files)} distribution artifacts verified; native rendering is a separate check')

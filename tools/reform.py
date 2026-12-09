"""Resolve the exact external settings-library input for an isolated native consumer."""

import hashlib
import json
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def dependency(target, repository=None):
    pins = json.loads((ROOT / 'gradle/reform.json').read_text())
    if target not in pins['artifacts']:
        raise ValueError(f'Unknown re:form target: {target}')
    loader, game = target.split('-', 1)
    module = f'reform-{loader}-{game.replace("_", ".")}'
    version = pins['version']
    result = {'module': module, 'version': version, 'sha256': pins['artifacts'][target]}
    if repository is None:
        if '-dev.' in version:
            raise ValueError(f're:form {version} is an unpublished candidate; pass --reform-repository PATH')
        return result
    repository = Path(repository).resolve()
    jar = repository / 'design/inherent' / module / version / f'{module}-{version}.jar'
    if not jar.is_file() or hashlib.sha256(jar.read_bytes()).hexdigest() != result['sha256']:
        raise ValueError(f'Missing or changed re:form input for {target}: {jar}')
    result['repository'] = repository
    result['jar'] = jar
    return result


def runtime_policy(pins=None):
    """One manifest supplies engineering identity and runtime envelope; neither substitutes for the other."""
    pins = pins if pins is not None else json.loads((ROOT / 'gradle/reform.json').read_text())
    stable = r'(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)'
    minimum, maximum = pins['apiMinimum'], pins['apiMaximumExclusive']
    numeric = lambda value: tuple(int(v) for v in value.split('.'))
    if not re.fullmatch(stable, minimum) or not re.fullmatch(stable, maximum) or numeric(minimum) >= numeric(maximum):
        raise ValueError('Invalid re:form runtime bounds')
    development = pins['runtimeDevelopmentVersions']
    if not isinstance(development, list) or not all(isinstance(v, str) for v in development) or len(set(development)) != len(development):
        raise ValueError('Invalid re:form development exceptions')
    for candidate in development:
        if not re.fullmatch(stable + r'-(?:dev|rc)\.(?:0|[1-9][0-9]*)', candidate) or not numeric(minimum) <= numeric(candidate.split('-', 1)[0]) < numeric(maximum):
            raise ValueError('An exact development exception must belong to the re:form API family')
    if not re.fullmatch(stable, pins['version']) and pins['version'] not in development:
        raise ValueError('An engineering development input needs an explicit exception')
    if re.fullmatch(stable, pins['version']) and not numeric(minimum) <= numeric(pins['version']) < numeric(maximum):
        raise ValueError('Engineering baseline must belong to the API family')
    fabric = f'>={minimum} <{maximum}'
    return {'fabric': fabric if not development else [fabric] + [f'={v}' for v in development],
            'neoforge': ','.join([f'[{v}]' for v in development if v.startswith(minimum + '-rc.')] + [f'[{minimum},{maximum})']),
            'properties': {'baseline': pins['version'], 'minimum': minimum, 'maximumExclusive': maximum,
                           'development': ','.join(development)}}

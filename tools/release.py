"""Promote identical checked CI artifacts into a draft; never publish automatically."""

import argparse
import hashlib
import io
from pathlib import Path
import re
import subprocess
import sys
import zipfile

from verify_distribution import TARGETS, archive_inventory

ROOT = Path(__file__).resolve().parents[1]
RUNNERS = ("ubuntu-24.04", "windows-2025", "macos-15-intel")


def git(*args):
    return subprocess.check_output(["git", "-C", str(ROOT), *args], text=True).strip()


def validate_source(tag):
    if not re.fullmatch(r"v[0-9]+\.[0-9]+\.[0-9]+", tag):
        raise ValueError("Release requires v<major>.<minor>.<patch>")
    version = tag[1:]
    properties = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text().splitlines()
                      if line and not line.startswith("#") and "=" in line)
    if properties.get("mod_version") != version:
        raise ValueError("Tag does not match gradle.properties mod_version")
    if git("rev-parse", "HEAD") != git("rev-parse", "--verify", tag + "^{commit}"):
        raise ValueError("Tag must identify the checked-out commit")
    if git("status", "--porcelain", "--untracked-files=normal"):
        raise ValueError("Release source must be clean")
    return version


def asset_names(version):
    return {f"lootr-styled-{game}-{loader}-{version}{suffix}.jar"
            for game in TARGETS for loader in ("fabric", "neoforge")
            for suffix in ("", "-sources")}


def stage(tag):
    version = validate_source(tag)
    expected = asset_names(version)
    baseline = None
    for runner in RUNNERS:
        directory = ROOT / "build/ci" / ("lootr-styled-" + runner)
        entries = list(directory.iterdir())
        if any(not p.is_file() or p.is_symlink() for p in entries):
            raise ValueError(f"Unexpected CI artifact entry for {runner}")
        files = {p.name: p.read_bytes() for p in entries}
        if set(files) != expected:
            raise ValueError(f"Unexpected or missing CI artifacts for {runner}")
        if baseline is not None and files != baseline:
            raise ValueError(f"Non-reproducible CI artifacts for {runner}")
        baseline = files
    for name, data in baseline.items():
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            archive_inventory(archive, name)
    destination = ROOT / "build/release"
    destination.mkdir(parents=True, exist_ok=False)
    for name, data in sorted(baseline.items()):
        (destination / name).write_bytes(data)
    for algorithm in ("sha256", "sha512"):
        lines = [f"{hashlib.new(algorithm, data).hexdigest()}  {name}\n"
                 for name, data in sorted(baseline.items())]
        (destination / (algorithm.upper() + "SUMS")).write_text("".join(lines), encoding="utf-8")
    return destination


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tag")
    parser.add_argument("--stage-only", action="store_true")
    args = parser.parse_args()
    try:
        directory = stage(args.tag)
        if not args.stage_only:
            subprocess.run(["gh", "release", "create", args.tag,
                            "--repo", "mannie-exe/lootr-styled", "--verify-tag", "--draft",
                            "--title", f"Lootr: Styled {args.tag[1:]}", "--generate-notes",
                            *map(str, sorted(directory.iterdir()))], check=True)
        print(f"{'Staged' if args.stage_only else 'Created draft for'} {args.tag}: {directory}")
    except (ValueError, OSError, zipfile.BadZipFile, subprocess.CalledProcessError) as error:
        print(f"Release preparation refused: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

"""Release promotion checks use isolated source and artifacts, never GitHub writes."""

import hashlib
import importlib.util
import io
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile

TOOLS = Path(__file__).resolve().parents[1]
import sys
sys.path.insert(0, str(TOOLS))
SPEC = importlib.util.spec_from_file_location("release", TOOLS / "release.py")
RELEASE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(RELEASE)


class ReleasePromotion(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory(prefix="styled-release-test-")
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.addCleanup(patch.stopall)
        patch.object(RELEASE, "ROOT", self.root).start()
        self.command("init", "-q")
        for key, value in [("user.name", "Fixture"), ("user.email", "fixture@example.invalid"),
                           ("commit.gpgsign", "false"), ("tag.gpgsign", "false")]:
            self.command("config", key, value)
        (self.root / ".gitignore").write_text("build/\n")
        (self.root / "gradle.properties").write_text("mod_version=1.2.3\n")
        self.command("add", ".")
        self.command("commit", "-qm", "fixture")
        self.command("tag", "-a", "v1.2.3", "-m", "fixture")
        data = io.BytesIO()
        with zipfile.ZipFile(data, "w") as archive:
            archive.writestr("LICENSE", "fixture")
            archive.writestr("NOTICE", "fixture")
        self.files = {name: data.getvalue() for name in RELEASE.asset_names("1.2.3")}
        for runner in RELEASE.RUNNERS:
            directory = self.root / "build/ci" / ("lootr-styled-" + runner)
            directory.mkdir(parents=True)
            for name, value in self.files.items():
                (directory / name).write_bytes(value)

    def command(self, *args):
        return subprocess.check_output(["git", "-C", str(self.root), *args], stderr=subprocess.STDOUT)

    def test_identical_three_runners_stage_eight_and_both_manifests(self):
        directory = RELEASE.stage("v1.2.3")
        self.assertEqual(len(list(directory.iterdir())), 10)
        for algorithm in ("sha256", "sha512"):
            for line in (directory / (algorithm.upper() + "SUMS")).read_text().splitlines():
                digest, name = line.split("  ", 1)
                self.assertEqual(digest, hashlib.new(algorithm, self.files[name]).hexdigest())
        with self.assertRaises(FileExistsError):
            RELEASE.stage("v1.2.3")

    def test_runner_difference_refused_before_staging(self):
        directory = self.root / "build/ci/lootr-styled-windows-2025"
        next(directory.iterdir()).write_bytes(b"different")
        with self.assertRaisesRegex(ValueError, "Non-reproducible"):
            RELEASE.stage("v1.2.3")
        self.assertFalse((self.root / "build/release").exists())

    def test_missing_artifact_refused(self):
        next((self.root / "build/ci/lootr-styled-ubuntu-24.04").iterdir()).unlink()
        with self.assertRaisesRegex(ValueError, "missing CI artifacts"):
            RELEASE.stage("v1.2.3")

    def test_unexpected_artifact_refused(self):
        (self.root / "build/ci/lootr-styled-ubuntu-24.04/unexpected.txt").write_text("extra")
        with self.assertRaisesRegex(ValueError, "Unexpected"):
            RELEASE.stage("v1.2.3")

    def test_corrupt_identical_archives_refused(self):
        for directory in (self.root / "build/ci").iterdir():
            for path in directory.iterdir():
                path.write_bytes(b"not a jar")
        with self.assertRaises(zipfile.BadZipFile):
            RELEASE.stage("v1.2.3")

    def test_dirty_source_refused(self):
        (self.root / ".gitignore").write_text("build/\nother/\n")
        with self.assertRaisesRegex(ValueError, "clean"):
            RELEASE.stage("v1.2.3")

    def test_snapshot_tag_refused(self):
        with self.assertRaisesRegex(ValueError, "v<major>"):
            RELEASE.stage("v1.2.3-dev.1")

    def test_mismatched_version_refused(self):
        (self.root / "gradle.properties").write_text("mod_version=1.2.4\n")
        with self.assertRaisesRegex(ValueError, "mod_version"):
            RELEASE.stage("v1.2.3")


if __name__ == "__main__":
    unittest.main()

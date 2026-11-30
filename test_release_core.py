import dataclasses
import hashlib
import io
import pathlib
import tempfile
import unittest
import zipfile
from unittest.mock import patch

from update_cores import CORES, sync_release_core


class ReleaseCoreTests(unittest.TestCase):
    def archive(self, abi="arm64-v8a", machine=183):
        elf = bytearray(64)
        elf[:6] = b"\x7fELF\x02\x01"
        elf[18:20] = machine.to_bytes(2, "little")
        data = io.BytesIO()
        with zipfile.ZipFile(data, "w") as archive:
            archive.writestr(f"{abi}/opencdi_libretro_android.so", elf)
        return data.getvalue(), bytes(elf)

    def test_verified_release_is_installed_and_reused_without_network(self):
        archive, binary = self.archive()
        spec = dataclasses.replace(CORES["opencdi"], release_sha256=hashlib.sha256(archive).hexdigest())
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            with patch("update_cores.fetch_url", return_value=archive) as fetch:
                self.assertEqual(sync_release_core(spec, "arm64-v8a", root / "out", root / "cache"), len(binary))
                self.assertIn("/v0.4.3/", fetch.call_args.args[0])
            self.assertEqual((root / "out" / spec.target_so_name).read_bytes(), binary)
            with patch("update_cores.fetch_url", side_effect=AssertionError("cached archive should be reused")):
                sync_release_core(spec, "arm64-v8a", root / "out", root / "cache")

    def test_bad_checksum_cannot_replace_an_installed_library(self):
        archive, _ = self.archive()
        spec = CORES["opencdi"]
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            destination = root / spec.target_so_name
            destination.write_bytes(b"previous verified core")
            with patch("update_cores.fetch_url", return_value=archive), self.assertRaisesRegex(ValueError, "checksum mismatch"):
                sync_release_core(spec, "arm64-v8a", root, root / "cache")
            self.assertEqual(destination.read_bytes(), b"previous verified core")

    def test_wrong_elf_architecture_is_rejected_even_with_a_matching_archive_hash(self):
        archive, _ = self.archive(machine=62)
        spec = dataclasses.replace(CORES["opencdi"], release_sha256=hashlib.sha256(archive).hexdigest())
        with tempfile.TemporaryDirectory() as temp:
            root = pathlib.Path(temp)
            with patch("update_cores.fetch_url", return_value=archive), self.assertRaisesRegex(ValueError, "arm64-v8a ELF"):
                sync_release_core(spec, "arm64-v8a", root / "out", root / "cache")
            self.assertFalse((root / "out" / spec.target_so_name).exists())

    def test_android_release_only_advertises_published_abis(self):
        spec = CORES["opencdi"]
        self.assertEqual(spec.supported_abis, ("arm64-v8a", "armeabi-v7a"))
        self.assertEqual(spec.dummy_abis, ("x86", "x86_64"))

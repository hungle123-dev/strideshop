import unittest
from unittest.mock import patch
from retention import candidates, protected


def build(n):
    return {"id": n, "name": f"sha256:{n:064x}", "created_at": f"2026-12-{n:02d}",
            "metadata": {"container": {"tags": [f"sha-{n:040x}"]}}}


class RetentionTest(unittest.TestCase):
    def test_keep_live_rollback_release_and_ten_newest(self):
        versions = [build(i) for i in range(1, 18)]
        versions[2]["metadata"]["container"]["tags"].append("v0.6.0")
        versions[3]["metadata"]["container"]["tags"] = []
        versions[4]["metadata"]["container"]["tags"] = ["latest"]
        pinned = {versions[0]["name"], versions[1]["name"]}
        self.assertEqual([v["id"] for v in candidates(versions, pinned, {f"{6:040x}"})], [7])

    def test_incomplete_registry_stops_cleanup(self):
        with self.assertRaises(ValueError):
            list(candidates([build(1)], {build(2)["name"]}, set()))

    @patch("retention.subprocess.check_output", return_value="unexpected")
    @patch("retention.Path.read_text", return_value="BACKEND_IMAGE=broken")
    def test_refuse_missing_digest(self, *_):
        with self.assertRaises(ValueError):
            protected("backend")


if __name__ == "__main__":
    unittest.main()

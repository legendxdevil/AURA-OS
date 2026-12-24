"""Numeric fixtures only. No audio or model download in CI."""
import unittest
from speaker import GROUPS, benchmark, unit

class SpeakerTest(unittest.TestCase):
    def setUp(self):
        self.data = {k:[[1,0],[1,.01],[1,-.01]] for k in GROUPS}
        for k in ("other_cal","other_test"):
            self.data[k] = [[0,1],[.01,1],[-.01,1]]

    def test_separate_errors(self):
        self.data["owner_test"][0] = [0,1]
        self.data["other_test"][0] = [1,0]
        result = benchmark(self.data)
        self.assertTrue(result["calibrated"])
        self.assertEqual(result["owner_rejected"]["errors"],1)
        self.assertEqual(result["outsider_accepted"]["errors"],1)
        self.assertEqual(result["replay_accepted"]["rate"],1)

    def test_overlap(self):
        self.data["other_cal"][1] = [1,0]
        self.assertFalse(benchmark(self.data)["calibrated"])

    def test_invalid(self):
        for vector in ([0,0],[float("nan"),1],[float("inf"),1]):
            with self.assertRaises(ValueError):
                unit(vector)
        self.data["other_test"][1] = [1,1,1]
        with self.assertRaises(ValueError):
            benchmark(self.data)
        del self.data["other_test"]
        with self.assertRaises(ValueError):
            benchmark(self.data)

if __name__ == "__main__":
    unittest.main()

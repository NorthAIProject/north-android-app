"""Tests for medals_to_kotlin.py. Run: python3 -m unittest discover -s tools -p 'test_*.py'"""

import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import medals_to_kotlin as medals  # noqa: E402


class MedalsTest(unittest.TestCase):
    def setUp(self):
        self.source = json.loads(medals.SOURCE.read_text())

    def test_the_committed_catalog_is_what_the_source_gives(self):
        self.assertEqual(medals.generate(self.source), medals.OUT.read_text())

    def test_both_kinds_of_colour(self):
        self.assertEqual(medals.colour("#c2410c"), "Color(0xFFC2410C)")
        self.assertEqual(medals.colour("rgba(0,0,0,0.18)"), "Color(0x2E000000)")

    def test_a_malformed_colour_is_rejected(self):
        self.source["areas"]["mind"]["rim"] = "mauve"
        with self.assertRaisesRegex(ValueError, "mauve"):
            medals.generate(self.source)

    def test_a_badge_with_no_glyph_is_rejected(self):
        self.source["glyphs"]["pr_1"] = []
        with self.assertRaisesRegex(ValueError, "pr_1"):
            medals.generate(self.source)

    def test_text_drawn_another_way_is_rejected(self):
        self.source["monthly"]["text"]["anchor"] = "start"
        with self.assertRaisesRegex(ValueError, "monthly text"):
            medals.generate(self.source)


if __name__ == "__main__":
    unittest.main()

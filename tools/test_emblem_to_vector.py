"""Tests for emblem_to_vector.py."""

import tempfile
import unittest
from pathlib import Path

from emblem_to_vector import convert

SVG = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="10 20 100 100"><defs>
<linearGradient id="a" x1="1" y1="2" x2="3" y2="4" gradientUnits="{units}"><stop offset="0" stop-color="#112233" stop-opacity="0.5"/>
<stop offset="1" stop-color="#445566"/></linearGradient></defs>
<path d="M0 0h1v1Z" fill="url(#a)" fill-rule="evenodd"/><rect width="5" height="6" fill="#FFFFFF"/></svg>"""


def converted(units: str) -> str:
    with tempfile.TemporaryDirectory() as folder:
        path = Path(folder) / "a.svg"
        path.write_text(SVG.format(units=units))
        return convert(path)


class ConvertTest(unittest.TestCase):
    def test_gradient_on_a_path(self):
        xml = converted("userSpaceOnUse")
        self.assertIn('android:type="linear" android:startX="1" android:startY="2" android:endX="3" android:endY="4"', xml)
        self.assertIn('android:color="#80112233"', xml)
        self.assertIn('android:color="#445566"', xml)
        self.assertIn('android:fillType="evenOdd"', xml)
        self.assertIn('android:translateX="-10" android:translateY="-20"', xml)

    def test_rectangle(self):
        self.assertIn('android:pathData="M0,0h5v6h-5z"', converted("userSpaceOnUse"))

    def test_gradient_in_box_units_is_refused(self):
        with self.assertRaises(ValueError):
            converted("objectBoundingBox")


if __name__ == "__main__":
    unittest.main()

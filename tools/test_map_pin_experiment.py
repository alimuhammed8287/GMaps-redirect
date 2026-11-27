import unittest
from map_pin_experiment import fit, estimate, mercator, inverse, distance


class CalibrationTests(unittest.TestCase):
    def test_projection_roundtrip(self):
        for point in [(12.9, 77.6), (-30, -70), (50, 10)]:
            self.assertLess(distance(inverse(*mercator(*point)), point), 0.001)

    def test_scale_rotation_and_translation_on_independent_point(self):
        a, b, tx, ty = 8, 2, *mercator(12.9, 77.6)
        def coordinate(x, y):
            return inverse(a*x + b*y + tx, b*x - a*y + ty)
        anchors = [{"pixel": [x, y], "coordinate": coordinate(x, y)} for x, y in [(0, 0), (300, 0), (0, 400), (300, 400)]]
        self.assertLess(distance(estimate(fit(anchors), [170, 210]), coordinate(170, 210)), .001)

    def test_too_few_landmarks_rejected(self):
        with self.assertRaises(ValueError): fit([])

    def test_collinear_landmarks_rejected(self):
        with self.assertRaises(ValueError):
            fit([{"pixel": [i, i], "coordinate": [12.9+i*.001, 77.6]} for i in range(4)])


if __name__ == "__main__": unittest.main()

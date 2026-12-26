import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from build_status import render, newer, historical_failure, tests_from
class BuildStatusTest(unittest.TestCase):
    def test_success_is_scoped_to_source_and_run(self):
        text = render('success', 'abc123', 900, 1, 'org/repo', {'tests': 24}, 'aabb')
        self.assertIn('SUCCESS', text)
        self.assertIn('abc123', text)
        self.assertIn('/runs/900', text)
        self.assertIn('historical evidence', text)
    def test_failure_does_not_claim_new_jar(self):
        self.assertIn('No jar from this run', render('failure', 'def123', 901, 1, 'org/repo'))
    def test_newer_guard(self):
        self.assertTrue(newer(render('success', 's', 900, 2, 'org/repo'), 900, 1))
        self.assertFalse(newer(render('success', 's', 900, 1, 'org/repo'), 901, 1))
    def test_old_errors_remain_visible_without_accumulating_banners(self):
        once = historical_failure('old error detail', 'old', 1)
        twice = historical_failure(once, 'new', 2)
        self.assertEqual(1, twice.count('<!-- historical-build-failure -->'))
        self.assertIn('old error detail', twice)
        self.assertNotIn('`old`', twice)
    def test_counts_only_junit_suite_files(self):
        with TemporaryDirectory() as temp:
            p = Path(temp) / 'build/test-results/test'
            p.mkdir(parents=True)
            (p / 'TEST-one.xml').write_text('<testsuite tests="3" failures="0" errors="0" skipped="0"/>')
            self.assertEqual(3, tests_from(temp)['tests'])
if __name__ == '__main__':
    unittest.main()

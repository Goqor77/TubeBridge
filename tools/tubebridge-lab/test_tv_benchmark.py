import unittest
from tv_benchmark import parse_start,parse_pss,stats
class Test(unittest.TestCase):
    def test_start(self): self.assertEqual(parse_start('Status: ok\nTotalTime: 432\nWaitTime: 450\n'),432)
    def test_failed(self):
        with self.assertRaises(ValueError):parse_start('Status: timeout\nTotalTime: 1000\n')
    def test_missing(self):
        with self.assertRaises(ValueError):parse_start('Status: ok\n')
    def test_pss(self):self.assertEqual(parse_pss('TOTAL PSS: 172345 TOTAL RSS: 222222'),172345)
    def test_legacy(self):self.assertEqual(parse_pss('   TOTAL   12345  4321  0'),12345)
    def test_no_pss(self):self.assertIsNone(parse_pss('No process found'))
    def test_stats(self):self.assertEqual(stats(list(range(1,11))),{'n':10,'median':5.5,'p90':9})
    def test_empty(self):self.assertIsNone(stats([]))
if __name__=='__main__':unittest.main()

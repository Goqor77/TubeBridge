import unittest,copy
from compare_tv import compare
class CompareTests(unittest.TestCase):
    def setUp(self):
        self.a={'model':'TV','abi':'arm','sdk':'30','settle_seconds':8,'runs':[{'total_ms':1000,'pss_kib':100000} for _ in range(10)]}
        self.b=copy.deepcopy(self.a)
    def test_gain(self):
        for r in self.b['runs']:r.update(total_ms=800,pss_kib=75000)
        result=compare(self.a,self.b);self.assertEqual(result['total_ms']['median_reduction_pct'],20);self.assertEqual(result['pss_kib']['p90_reduction_pct'],25)
    def test_regression(self):
        for r in self.b['runs']:r['total_ms']=1200
        self.assertEqual(compare(self.a,self.b)['total_ms']['median_reduction_pct'],-20)
    def test_model(self):
        self.b['model']='other'
        with self.assertRaises(ValueError):compare(self.a,self.b)
    def test_missing(self):
        self.b['runs'][0]['pss_kib']=None
        with self.assertRaises(ValueError):compare(self.a,self.b)
    def test_runs(self):
        self.b['runs'].pop()
        with self.assertRaises(ValueError):compare(self.a,self.b)
if __name__=='__main__':unittest.main()

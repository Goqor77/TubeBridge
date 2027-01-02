import unittest
from frame_stats import parse

def fixture(rows,window='TV'):
    return 'Window: '+window+'\n---PROFILEDATA---\nFlags,IntendedVsync,FrameCompleted,\n'+'\n'.join(rows)+'\n---PROFILEDATA---\n'
class Test(unittest.TestCase):
    def test_summary(self):
        a=parse(fixture(['0,1000000,11000000,','0,2000000,22000000,','0,3000000,33000000,']),60)['windows'][0]
        self.assertEqual((a['frames'],a['median_ms'],a['p90_ms'],a['over_budget']),(3,20,30,2))
    def test_invalid(self):
        a=parse(fixture(['1,1,100000000,','0,0,1000,','0,100,10,','0,100,9223372036854775807,','bad,1,2,','0,100,10000100,']),60)
        self.assertEqual(a['windows'][0]['frames'],1)
    def test_dup(self):
        self.assertEqual(parse(fixture(['0,100,200,','0,100,200,']),60)['windows'][0]['frames'],1)
    def test_windows(self):
        a=parse(fixture(['0,100,200,'],'A')+fixture(['0,100,200,'],'B'),60)
        self.assertEqual([x['window'] for x in a['windows']],['A','B'])
    def test_empty(self):
        with self.assertRaises(ValueError):parse('',60)
    def test_refresh(self):
        with self.assertRaises(ValueError):parse('',0)
    def test_columns(self):
        with self.assertRaises(ValueError):parse('---PROFILEDATA---\nFlags,Other\n',60)
    def test_30hz(self):
        self.assertEqual(parse(fixture(['0,100,20000100,']),30)['windows'][0]['over_budget'],0)
if __name__=='__main__':unittest.main()

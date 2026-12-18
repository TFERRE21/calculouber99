import unittest
from server.pedal_rules import earned
class Rules(unittest.TestCase):
    def test_levels(self):
        now=1703000000
        for m,off in [(99999,0),(100000,5),(200000,10),(300000,15),(400000,20),(499999,20),(500000,25),(600000,25)]:
            self.assertEqual(earned([dict(m=m,id=now*1000,ms=36000000)],now),off)
        self.assertEqual(earned([dict(m=250000,id=(now-i*86400)*1000,ms=18000000) for i in range(2)],now),25)
    def test_invalid(self):
        r=dict(m=100000,id=1701500000000,ms=18000000)
        for rows in [[r,r],[dict(r,ms=100)],[dict(r,m=-1)],[dict(r,id=1)]]:
            with self.assertRaises(ValueError):earned(rows,1701500000)

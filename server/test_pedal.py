import unittest
from server.pedal_rules import earned
class Rules(unittest.TestCase):
    def test_levels(self):
        for m,off in [(99999,0),(100000,5),(200000,10),(300000,15),(400000,15)]:
            self.assertEqual(earned([dict(m=m,id=1701500000000,ms=36000000)],1701500000),off)
    def test_invalid(self):
        r=dict(m=100000,id=1701500000000,ms=18000000)
        for rows in [[r,r],[dict(r,ms=100)],[dict(r,m=-1)],[dict(r,id=1)]]:
            with self.assertRaises(ValueError):earned(rows,1701500000)

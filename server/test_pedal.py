import unittest
from server.pedal_rules import earned
class Rules(unittest.TestCase):
    def test_levels(self):
        now=1703000000
        def days(n,m):
            return [dict(m=m,id=(now-i*86400)*1000,ms=7200000) for i in range(n)]
        for n,m,off in [(1,100000,0),(4,24999,0),(4,25000,5),(8,31250,10),(11,40000,10),(12,33334,15),(15,45000,15)]:
            self.assertEqual(earned(days(n,m),now),off)
        r=days(3,40000)
        r.append(dict(m=4999,id=(now-4*86400)*1000,ms=600000))
        self.assertEqual(earned(r,now),0)
        r.append(dict(m=1000,id=(now-4*86400-3600)*1000,ms=600000))
        self.assertEqual(earned(r,now),5)
    def test_invalid(self):
        r=dict(m=100000,id=1701500000000,ms=18000000)
        for rows in [[r,r],[dict(r,ms=100)],[dict(r,m=-1)],[dict(r,id=1)]]:
            with self.assertRaises(ValueError):earned(rows,1701500000)

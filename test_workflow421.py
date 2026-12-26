import unittest,os,csv
from pathlib import Path
from workflow421 import Kitchen,heat
from mesh418 import sample
from dairy421 import DATA,conductivity,FAT
from parcel415 import eat


class Workflow(unittest.TestCase):
    def test_transfer(self):
        p=sample([('milk',10000)])
        p.cells[p.face].reacted=12
        w=Kitchen.start(a=p)
        w.split('a','b',2500)
        self.assertEqual(w.parts['b'].cells[p.face].reacted,3)
        w.combine('a','b')
        q=Kitchen.load(w.save()).parts['a']
        self.assertEqual(sum(c.reacted for c in q.cells.values()),12)
        rem=eat(q,8,4)['remainder']
        self.assertAlmostEqual(sum(c.reacted for c in rem.cells.values()),6)

    def test_contact(self):
        for t in (10,20):
            for f,k in zip(FAT,DATA[t]):
                self.assertLess(abs(conductivity(t,f)-k),.005)
        with self.assertRaises(ValueError):conductivity(80,3.5)

    def test_runs(self):
        with Path(__file__).with_name('runs421.csv').open() as f:rows=list(csv.DictReader(f))
        self.assertEqual(set(range(2048)),{int(r['seed']) for r in rows})
        self.assertEqual(len({(r['first'],r['second']) for r in rows}),25)

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_reheat(self):
        p=sample([('milk',10000)])
        p.cells[p.face].reacted=12
        w=Kitchen.start(a=p)
        heat([(w,'a','pan',130,10)])
        self.assertEqual(w.parts['a'].cells[p.face].reacted,12)

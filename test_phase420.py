import csv
from pathlib import Path
import unittest
import os
from mesh418 import sample,wrap,mix
from parcel415 import fry


def read(name):
    with Path(__file__).with_name(name).open() as f:
        return list(csv.DictReader(f))


class Phase420(unittest.TestCase):
    def test_mass_heat(self):
        rows=read('results420.csv')
        self.assertEqual(len(set(r['case'] for r in rows)),12)
        for row in rows:
            gas,film,up,down=[float(row[k]) for k in ('gas_ug','film_ug','up_ug','down_ug')]
            self.assertEqual(gas,up-down)
            self.assertEqual((gas+film)%1000,0)
            self.assertTrue(0<=film<1000)
            self.assertLess(float(row['drift_J']),1e-6)
        hot,cold,fine=[float(r['gas_ug']) for r in rows if r['case']=='dumpling']
        self.assertTrue(0<cold<1000<hot)
        self.assertLessEqual(abs(cold-fine),2)

    def test_classes(self):
        rows=read('dispersion420.csv')
        self.assertEqual(len(rows),9)
        for r in rows:
            v=[int(r[k]) for k in ('small_ug','medium_ug','large_ug','separated_ug')]
            self.assertEqual(sum(v),int(r['input_ug']))
            self.assertGreaterEqual(min(v),0)

    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_resume(self):
        p=wrap(sample([('water',8000)]),[(mix([('flour',4000),('water',3000)],'d'),2)],2)
        args=dict(plans=[(p,100,120,80,.01,0,.25)],devices=[('steam',False)],pockets=[(2,150,.28)])
        a=[];b=[];s=[]
        first=fry(**args,stop=400,snapshots=s,metrics=a)[0]
        last=fry(**args,resume=s,metrics=b)[0]
        self.assertEqual(a,b)
        self.assertEqual(first[0].save(),last[0].save())
        self.assertEqual(first[1:3],last[1:3])

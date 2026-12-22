import os
import unittest
from copy import deepcopy
from random import Random

from kitchen import parse
from meal40 import audit,portion
from suite40 import menu,batch,evaluate_all


class Plates(unittest.TestCase):
    def test_apportionment(self):
        rng=Random(40)
        for _ in range(1000):
            stock={i:rng.randrange(1000000) for i in range(7)}
            size=rng.randint(1,sum(stock.values()))
            picked=portion(stock,size)
            self.assertEqual(sum(picked.values()),size)
            for k in stock:
                self.assertTrue(0<=picked[k]<=stock[k])
                self.assertLess(abs(stock[k]*size/sum(stock.values())-picked[k]),1)

    def test_syntax(self):
        for cmd in ('add flour 100\nwhip 30','add rice 10\nserve broth',
                    'add water 50\nserve broth\nadd salt 1','add flour 50\nknead 30 2'):
            with self.assertRaises(ValueError):
                parse('pan iron 20 1 26 16 cells meal\n'+cmd)


@unittest.skipUnless(os.getenv('JAVA_TEST'),'requires Java 21')
class Integrated(unittest.TestCase):
    def test_menu(self):
        results=list(evaluate_all())
        self.assertEqual(len(set(r['name'] for r in results)),38)
        for r in results:
            with self.subTest(r['name']):
                self.assertEqual(r['end'],'auto')
                self.assertTrue(r['passed'])
                self.assertEqual(r['food_mg'],r['bite_mg']+r['left_mg'])
                self.assertEqual(r['bolus_mg'],r['bite_mg']+r['saliva_mg'])
                self.assertLess(r['max_error_J'],.001)
                self.assertLessEqual(r['mouth_C'],50)

    def test_bridge(self):
        dishes=list(menu())
        n,c,s=dishes[0]
        tests=[dishes[0],(n,c,s.replace('fire 100 3750','fire 40 3750 0.9\nfire 60 3750')),
               dishes[25],dishes[36],('control','dough',dishes[36][2].replace('knead 28 600\n',''))]
        a,b,broth,dough,control=[rows[-1] for rows in batch(tests)]
        self.assertEqual(a['meal'],b['meal'])
        self.assertEqual(a['title'],b['title'])
        self.assertEqual(a['title'],'炒飯')
        self.assertGreater(sum(broth['meal']['withheld_mg'].values()),0)
        self.assertEqual(broth['meal']['food_mg']['water'],broth['parts'][0]['water_mg'])
        self.assertGreater(broth['bite'][0]['euc'],0)
        self.assertGreater(dough['bite'][0]['area_mm2'],control['bite'][0]['area_mm2'])
        for field in ('food_mg','remaining_mg','bolus_mg','withheld_mg'):
            z=deepcopy(a)
            z['meal'][field]['salt']+=1
            with self.assertRaises(ValueError):
                audit(z)

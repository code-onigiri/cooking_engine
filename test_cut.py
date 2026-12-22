import unittest
import os
import kitchen as k
import sensitivity33


class CutSyntax(unittest.TestCase):
    def test_invalid(self):
        for body in ('add oil 10\ncut oil', 'add chicken 30\ncut chicken side',
                     'add chicken 40\ncut chicken\ncut chicken', 'add rice 50\ncut pork'):
            with self.assertRaises(ValueError):
                list(k.compile_trials(k.parse('pan iron 185 1 26 16 cells\n'+body)))


@unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
class Cut(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source=(k.engine.ROOT/'trials33.txt').read_text()
        cls.rows=list(k.run(source+'---\n'+source.split('---')[2].replace(
            'fire 30 900','fire 10 900 0.1\nfire 20 900')))

    def test_snapshot(self):
        for i,r in enumerate(self.rows):
            if r['action'][0]!='cut':
                continue
            before=self.rows[i-1]
            for a,b in zip(before['parts'],r['parts'],strict=True):
                for field in ('shell_mg','core_mg','mass_mg','cells'):
                    self.assertEqual(a.get(field),b.get(field))
                if 'cut' in b:
                    self.assertEqual(a['core_C'],b['cut']['face_C'])
                    self.assertEqual(a['mm'],b['mm']*2)
                    self.assertEqual(b['cut']['drip_mg'],0)
            self.assertEqual(before['pan']['stored_J'],r['pan']['stored_J'])
            self.assertEqual(before['vapor_mg'],r['vapor_mg'])

    def test_reheat(self):
        a,b,c,d=[r for r in self.rows if 'bite' in r]
        up,down,split=[x['parts'][1] for x in (b,c,d)]
        self.assertGreater(down['cut']['face_C'],up['cut']['face_C'])
        self.assertGreater(down['cut']['drip_mg'],0)
        self.assertEqual(down['cells'],split['cells'])
        self.assertEqual(down['cut'],split['cut'])
        self.assertNotIn('cut',a['parts'][1])
        for x in (a,b,c,d):
            self.assertEqual(sum(p['mass_mg'] for p in x['parts'])+x['vapor_mg'],151000)
            self.assertEqual(sum(p['salt_mg'] for p in x['parts']),1000)

    def test_resolution(self):
        rows=list(sensitivity33.evaluate())
        self.assertLess(abs(rows[2]['drip_mg']-rows[-1]['drip_mg']),100)
        self.assertLess(abs(rows[2]['mid_C']-rows[-1]['mid_C']),1.5)

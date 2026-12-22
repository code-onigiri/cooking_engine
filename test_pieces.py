import os
import unittest
import kitchen as k


class Structure(unittest.TestCase):
    def test_sizes_and_cap(self):
        self.assertEqual(k.thickness('jp01088'), 3)
        self.assertEqual(k.thickness('jp11221'), 14)
        self.assertEqual(k.thickness('egg'), 0)
        with self.assertRaises(ValueError):
            list(k.compile_trials(k.parse('add rice 10\n'*33), True))

    @unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
    def test_pieces(self):
        text = (k.engine.ROOT/'trials28.txt').read_text()
        text += '\n---\nadd chicken 100\nheat 200 150 .3\nadd chicken 40 5'
        results = list(k.run(text, pieces=True))
        for row in results:
            self.assertEqual(sum(p['mass_mg'] for p in row['parts']), row['state']['mass_mg'])
            for p in row['parts']:
                self.assertTrue(0 <= p['coat'] <= 1)
        final = [r for r in results if 'bite' in r]
        a, b, c, soup, potato, egg, late = final
        self.assertEqual([x['title'] for x in (a,b,soup,potato,egg)],
                         ['炒飯','炒飯','鶏スープ','じゃがいものソテー','炒り卵'])
        for row in (a, b, c):
            self.assertEqual(row['state']['mass_mg'] + row['vapor_mg'], 312500)
            self.assertGreater(row['state']['area_mm2'], 0)
            self.assertGreater(row['parts'][1]['core_C'], row['parts'][2]['core_C'])
            self.assertLess(row['aroma'][0]['oil_fraction'], row['aroma'][1]['oil_fraction'])
            for x in row['aroma']:
                self.assertAlmostEqual(x['dose'], x['retained']+x['nose']+x['vent'])
        just_added = next(x for x in results if x['trial']==2 and x['action'][1]=='egg')
        self.assertLess(just_added['parts'][0]['shell_den'], .02)
        self.assertGreater(a['parts'][1]['coat'], b['parts'][1]['coat'])
        self.assertGreater(a['parts'][1]['coat'], c['parts'][1]['coat'])
        self.assertEqual(sum(p['salt_mg'] for p in soup['parts']), 2000)
        self.assertGreater(soup['parts'][1]['salt_mg'], 0)
        self.assertEqual(late['parts'][-1]['core_C'], 5)
        self.assertEqual(late['parts'][-1]['hot_s'], 0)

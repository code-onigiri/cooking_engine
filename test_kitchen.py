import os
import tempfile
import unittest
from pathlib import Path

import kitchen as k


class Inputs(unittest.TestCase):
    def test_ledger(self):
        self.assertEqual(len(k.FOODS), 2595)
        for key, r in k.FOODS.items():
            parts = [float(r[x]) for x in 'water fat protein starch sugar salt other'.split()]
            self.assertGreaterEqual(min(parts), 0, key)
            self.assertAlmostEqual(sum(parts), 100, places=5, msg=key)
        self.assertEqual(k.FOODS['jp01088']['starch'], '34.5')
        self.assertIn('?', k.FOODS['jp01088']['coverage'])

    def test_reject(self):
        for s in ('', 'add rice nan', 'add rice inf', 'add xxx 1', 'heat 30 180 1',
                  'add egg 50\nheat 60 200 2', 'add salt 1\n---', 'ham 100 2'):
            with self.assertRaises(ValueError, msg=s):
                k.parse(s)

    def test_pairs(self):
        for pair in k.PAIRS:
            self.assertEqual(sum(round(x[2]*1000) for x in k.parse(pair+' 100.003 .33')[0]), 100003)


@unittest.skipUnless(os.getenv('JAVA_TEST'), 'requires Java 21')
class Integration(unittest.TestCase):
    def test_catalog(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp)/'audit.mouth'
            path.write_text(''.join(f'@{key}\nadd main {key} 100 0 20\nchew main 6.2 1.2 1 1.5 1\n'
                                    for key in k.FOODS))
            records = {key: rows[0]['mass_mg'] for key, _, rows in
                       k.engine.series(k.engine.physics(path, kitchen=True))}
            self.assertEqual(records, dict.fromkeys(k.FOODS, 100000))

    def test_trials(self):
        text = (k.engine.ROOT/'trials27.txt').read_text()
        text += '\n---\nadd oil 10\nheat 100 180 1\nadd rice 150\nadd egg 50'
        out = [x for x in k.run(text) if 'bite' in x]
        self.assertEqual([x['title'] for x in out[:6]],
                         ['炒飯', '炒飯', '雑炊', 'ピラフ', '親子丼風', 'チキンライス'])
        self.assertEqual(out[10]['title'], '炒飯')
        self.assertLess(out[10]['state']['water'], out[4]['state']['water'])
        self.assertFalse(out[-1]['candidates'])
        self.assertLess(out[0]['state']['pepper'], out[1]['state']['pepper'])
        self.assertGreater(out[7]['state']['acidGel'], out[6]['state']['acidGel'])
        self.assertAlmostEqual(out[7]['state']['lactic_mg'], 700, places=4)
        self.assertGreater(out[8]['state']['water'], out[9]['state']['water'])
        self.assertTrue(all(x['bite'][-1]['stage']=='after' for x in out))

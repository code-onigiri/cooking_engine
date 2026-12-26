import csv,os,subprocess,unittest
from pathlib import Path

ROOT=Path(__file__).parent


class PhaseTests(unittest.TestCase):
    @unittest.skipUnless(os.getenv('JAVA_TEST'),'Java')
    def test_phase(self):
        output=subprocess.check_output(['sh',str(ROOT/'physics/forge24.sh'),'--phase419'],text=True)
        for line in output.splitlines():
            kind,a,b=line.split()
            if kind=='sugar':
                self.assertLess(abs(float(b)-{0:100,60:103,80:111}[int(a)]),.25)
            else:
                self.assertGreater(float(a),0)
                self.assertEqual(float(b),0)

    def test_report(self):
        with (ROOT/'results419.csv').open() as f:rows=list(csv.DictReader(f))
        self.assertEqual(len(rows),12)
        for r in rows:
            self.assertEqual(int(r['gas_mg']),int(r['evaporated_mg'])-int(r['condensed_mg']))
            self.assertLess(float(r['max_step_error_J']),1e-7)
            if r['case']=='dumpling' and r['rest_s']=='0':self.assertGreater(int(r['gas_mg']),0)

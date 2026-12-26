import unittest
from mesh418 import pressure,wrap,sample,mix,Pocket,Stock


class TestMesh(unittest.TestCase):
    def test_reference(self):
        for t,kpa in [(80,47.414),(85,57.867)]:
            self.assertLess(abs(pressure(t)/kpa-1),.001)

    def test_storage(self):
        core=sample([('water',2000)])
        p=wrap(core,[(mix([('flour',3000)],'w'),2)],4)
        self.assertEqual(p.stock().mass(),5000)
        p.cells[p.cavity].temp=95
        gas=Stock()
        gas['water']['test']=100
        pocket=Pocket(10)
        pocket.update(p,gas,.5,1)
        self.assertEqual(gas.mass(),50)
        self.assertEqual(pocket.gas.mass()+pocket.condensate.mass(),50)
        self.assertGreater(pocket.damage,0)

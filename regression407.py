"""Re-run the alpha6 suite through the current Java and Python bridge."""
from trials406 import simulate,ROOT
from validate35 import save

if __name__=='__main__':
    data=list(simulate())
    save('regression407.csv',data)
    if len(data)!=38 or (ROOT/'regression407.csv').read_bytes()!=(ROOT/'results406.csv').read_bytes():
        raise RuntimeError('alpha6 regression changed')
    print('38 rows reproduced exactly')

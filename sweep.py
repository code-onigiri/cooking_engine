"""Compare identical recipes under four hypotheses, without changing the inputs."""
import csv
from cooking_engine import ROOT, physics, series, release


def sweep():
    for gain in (0, .25, .5, 1):
        text = physics(ROOT / 'demo.mouth', gain)
        for trial, op, rows in series(text):
            samples = list(release(rows))
            i = next(i for i, r in enumerate(samples) if r['stage'] != 'chew')
            end = samples[i]
            yield [trial, op, gain, end['stage'], end['sec'], end['chews'],
                   end['area_mm2'], end['blocked'] or samples[max(0,i-1)]['blocked']]


if __name__ == '__main__':
    with open('sensitivity.csv', 'w', newline='') as f:
        writer = csv.writer(f, lineterminator="\n")
        writer.writerow(['trial','op','gain','stage','seconds','chews','area_mm2','last_constraint'])
        writer.writerows(sweep())

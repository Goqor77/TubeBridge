#!/usr/bin/env python3
"""Compare phase timings from two independent TubeBridge logcat captures."""
import argparse
import math
import re
import statistics
from pathlib import Path

KEYS = ('format_ms', 'prepare_to_ready_ms', 'prepare_to_first_frame_ms')
PATTERN = re.compile(r'\b(' + '|'.join(KEYS) + r')=(\d+)\b')
def read(path):
    raw = Path(path).read_bytes()
    encoding = 'utf-16' if raw.startswith((b'\xff\xfe', b'\xfe\xff')) else 'utf-8-sig'
    out = {k: [] for k in KEYS}
    for line in raw.decode(encoding, errors='replace').splitlines():
        if 'TubeFastStart' not in line and 'TubeSpeed' not in line:
            continue
        for k, v in PATTERN.findall(line):
            if 0 <= int(v) <= 120000:
                out[k].append(int(v))
    return out

def summary(values):
    if not values:
        return None
    return (len(values), statistics.median(values), sorted(values)[math.ceil(.9*len(values))-1])

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('before'); p.add_argument('after')
    a = p.parse_args(); before, after = read(a.before), read(a.after)
    print('phase | before n/median/p90 ms | after n/median/p90 ms | median reduction')
    for k in KEYS:
        b, c = summary(before[k]), summary(after[k])
        if not b or not c:
            print(f'{k} | {b} | {c} | unavailable'); continue
        delta = f'{(b[1]-c[1])/b[1]*100:+.1f}%' if min(b[0],c[0])>=10 and b[1]>0 else 'insufficient samples (need >=10 per version)'
        print(f'{k} | {b} | {c} | {delta}')
    print('Phases are independent; do not add their medians. Failed starts and stalls require separate review.')
if __name__ == '__main__':
    main()

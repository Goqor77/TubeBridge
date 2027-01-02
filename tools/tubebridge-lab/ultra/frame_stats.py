#!/usr/bin/env python3
"""Offline analysis of Android dumpsys gfxinfo framestats. Not video frame drops."""
import argparse,csv,json,math,statistics
from pathlib import Path

def parse(text, hz):
    if not math.isfinite(hz) or not 1 <= hz <= 240: raise ValueError('invalid display refresh rate')
    budget=1000/hz
    windows=[]; window='unknown'; inside=False; header=None; samples=[]; seen=set()
    def finish():
        if samples:
            ordered=sorted(samples)
            windows.append(dict(window=window,frames=len(samples),median_ms=round(statistics.median(samples),3),
                p90_ms=round(ordered[math.ceil(.9*len(ordered))-1],3),over_budget=sum(x>budget for x in samples),
                over_budget_pct=round(100*sum(x>budget for x in samples)/len(samples),2)))
        samples.clear();seen.clear()
    for line in text.splitlines():
        line=line.strip()
        if line.startswith('Window:'):
            finish();window=line.partition(':')[2].strip();inside=False;header=None
        elif line=='---PROFILEDATA---':
            if inside: finish()
            inside=not inside;header=None
        elif inside and line.startswith('Flags,'):
            header=next(csv.reader([line])); required={'Flags','IntendedVsync','FrameCompleted'}
            if not required.issubset(header): raise ValueError('missing frame columns')
        elif inside and header and line:
            row=next(csv.reader([line]));
            if len(row)!=len(header): continue
            try:
                data=dict(zip(header,row)); flags=int(data['Flags']); start=int(data['IntendedVsync']); end=int(data['FrameCompleted'])
            except ValueError: continue
            if flags!=0 or start<=0 or end<start or end>=2**63-1 or (start,end) in seen: continue
            seen.add((start,end));samples.append((end-start)/1e6)
    finish()
    if not windows: raise ValueError('no valid frame samples')
    return dict(refresh_hz=hz,budget_ms=round(budget,3),windows=windows,
                note='UI frame duration from intended vsync to completion; not official Android jank classification or video decoder FPS. Recent ring-buffer samples only.')

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('file');p.add_argument('--hz',required=True,type=float);a=p.parse_args()
    raw=Path(a.file).read_bytes();enc='utf-16' if raw.startswith((b'\xff\xfe',b'\xfe\xff')) else 'utf-8-sig'
    print(json.dumps(parse(raw.decode(enc,errors='replace'),a.hz),indent=2))
if __name__=='__main__':main()

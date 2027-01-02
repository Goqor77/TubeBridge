#!/usr/bin/env python3
"""Compare two actual tv_benchmark.py JSON outputs. Never invent measurements."""
import argparse,json,statistics,math
from pathlib import Path

def compare(before,after):
    for key in ('model','abi','sdk','settle_seconds'):
        if before.get(key) is None or before[key]!=after.get(key):
            raise ValueError('Incompatible comparison: '+key)
    if len(before['runs']) != len(after['runs']) or len(before['runs'])<10:
        raise ValueError('Use same number of launches, at least 10 each')
    out={}
    for metric in ('total_ms','pss_kib'):
        pair=[]
        for data in (before,after):
            values=[r.get(metric) for r in data['runs']]
            if any(not isinstance(x,(int,float)) or isinstance(x,bool) or not math.isfinite(x) or x<=0 for x in values):
                raise ValueError('Missing or invalid metric: '+metric)
            pair.append({'median':statistics.median(values),'p90':sorted(values)[math.ceil(.9*len(values))-1]})
        out[metric]={'before':pair[0],'after':pair[1], 'median_reduction_pct':round(100*(1-pair[1]['median']/pair[0]['median']),2), 'p90_reduction_pct':round(100*(1-pair[1]['p90']/pair[0]['p90']),2)}
    return out

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('before');p.add_argument('after');a=p.parse_args()
    before,after=(json.loads(Path(x).read_text(encoding='utf-8')) for x in (a.before,a.after))
    print(json.dumps({'before_version':before.get('version'),'after_version':after.get('version'),'results':compare(before,after)},indent=2))
    print('Positive % = lower time / memory. Activity startup is not catalog ready. Match cache, account, network, thermal and ART compilation conditions manually.')
if __name__=='__main__':main()

#!/usr/bin/env python3
"""Collect comparable, non-root Android TV startup and memory data. No app data reset."""
import argparse, json, re, statistics, math, subprocess, time
from pathlib import Path
PKG='app.tubebridge.tv'
def parse_start(s):
    if not re.search(r'^Status:\s*ok\s*$',s,re.M): raise ValueError('activity startup not successful')
    m=re.search(r'^TotalTime:\s*(\d+)\s*$',s,re.M)
    if not m: raise ValueError('TotalTime unavailable')
    return int(m[1])
def parse_pss(s):
    m=re.search(r'\bTOTAL PSS:\s*(\d+)',s) or re.search(r'^\s*TOTAL\s+(\d+)\s+',s,re.M)
    return int(m[1]) if m else None
def stats(v):
    return {'n':len(v),'median':statistics.median(v),'p90':sorted(v)[math.ceil(.9*len(v))-1]} if v else None
def main():
    p=argparse.ArgumentParser(description=__doc__); p.add_argument('--serial'); p.add_argument('--runs',type=int,default=10); p.add_argument('--out',required=True); p.add_argument('--settle',type=int,default=8); p.add_argument('--adb',default='adb'); a=p.parse_args()
    if not 10<=a.runs<=30 or not 5<=a.settle<=60:p.error('10–30 runs, settle 5–60 seconds')
    out=Path(a.out); out.mkdir(parents=True,exist_ok=False)
    def adb(*args):
        return subprocess.check_output([a.adb]+(['-s',a.serial] if a.serial else [])+list(args),text=True,encoding='utf-8',errors='replace',timeout=90)
    device=adb('get-state').strip()
    if device!='device':raise RuntimeError('ADB not ready')
    component=adb('shell','cmd','package','resolve-activity','--brief','-a','android.intent.action.MAIN','-c','android.intent.category.LEANBACK_LAUNCHER',PKG).strip().splitlines()[-1]
    if not component.startswith(PKG+'/'):raise RuntimeError('TubeBridge TV launcher not resolved')
    pkginfo=adb('shell','dumpsys','package',PKG)
    version=re.search(r'\bversionName=([^\s]+)',pkginfo); code=re.search(r'\bversionCode=(\d+)',pkginfo)
    result={'version':version[1] if version else None,'code':int(code[1]) if code else None,'model':adb('shell','getprop','ro.product.model').strip(),'abi':adb('shell','getprop','ro.product.cpu.abilist').strip(),'sdk':adb('shell','getprop','ro.build.version.sdk').strip(),'settle_seconds':a.settle,'runs':[]}
    for i in range(a.runs):
        start=adb('shell','am','start','-W','-S','-n',component); (out/f'start-{i+1}.txt').write_text(start,encoding='utf-8')
        total=parse_start(start); time.sleep(a.settle)
        mem=adb('shell','dumpsys','meminfo',PKG); pss=parse_pss(mem)
        result['runs'].append({'total_ms':total,'pss_kib':pss}); (out/'result.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
        print(f'{i+1}/{a.runs}: activity={total} ms; PSS={pss} KiB',flush=True)
    result['startup']=stats([r['total_ms'] for r in result['runs']]); result['memory']=stats([r['pss_kib'] for r in result['runs'] if r['pss_kib'] is not None]); (out/'result.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    print(json.dumps({k:result[k] for k in ('version','startup','memory')},indent=2)); print('Activity startup is not time to fully loaded catalog; compare same TV/network/account/cache state.')
if __name__=='__main__':main()

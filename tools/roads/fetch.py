import os,subprocess as s,concurrent.futures as cf,shutil,time,sys,hashlib
from pathlib import Path
base='https://download.openstreetmap.fr/extracts/asia/china/'
def get(p):
 remote='shanghai' if p=='sh' else p
 url=base+remote+'-latest.osm.pbf'
 size=int(s.check_output(['curl','-fsSIL','--max-time','30','--retry','3',url]).lower().split(b'content-length: ')[-1].splitlines()[0])
 md=s.check_output(['curl','-fsSL','--max-time','30','--retry','3',base+remote+'.osm.pbf.md5']).split()[0].decode()
 print(p,size,md,flush=True)
 return (p,url,size,md)
def dl(t):
 url,a,b,path=t
 for _ in range(10):
  start=a+(path.stat().st_size if path.exists() else 0)
  if start==b:return
  tmp=path.with_suffix(".tmp")
  tmp.unlink(missing_ok=True)
  s.run(['curl','-fsL','--connect-timeout','10','--max-time','70','--max-filesize',str(b-start),'-r',str(start)+'-'+str(b-1),url,'-o',str(tmp)])
  if tmp.exists():
   with path.open('ab') as o,tmp.open('rb') as f:shutil.copyfileobj(f,o)
   tmp.unlink()
  if path.exists() and path.stat().st_size==b-a:return
  time.sleep(1)
 raise ValueError(t)

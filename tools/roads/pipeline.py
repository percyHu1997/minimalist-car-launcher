"""Build multiple provinces concurrently. Cache verified inputs and resume individual ranges."""
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path
from provinces import keys
import os, sys, subprocess as sp, hashlib, time, json, re, shutil
from fetch import get,dl
inputs = {}
if Path("fetch.log").exists():
 for line in Path("fetch.log").read_text().splitlines():
  if re.fullmatch(r'[a-z_]+ [0-9]+ [0-9a-f]{32}',line):
   p,count,digest=line.split()
   inputs[p]=(p,'https://download.openstreetmap.fr/extracts/asia/china/'+p+'-latest.osm.pbf',int(count),digest)
def fetch(p):
 dest=Path(p+'.osm.pbf')
 if dest.exists():return
 p,url,size,md=inputs.get(p) or get(p)
 print('download',p,size,flush=True)
 Path(p).mkdir(exist_ok=True)
 tasks=[(url,i,min(i+750000,size),Path(p)/str(i)) for i in range(0,size,750000)]
 with ThreadPoolExecutor(int(os.getenv('STREAMS','5'))) as pool:
  list(pool.map(dl,tasks))
 h=hashlib.md5()
 with open(p+'.part','wb') as out:
  for t in tasks:
   data=t[-1].read_bytes()
   h.update(data);out.write(data)
 if h.hexdigest()!=md:raise ValueError('checksum '+p)
 os.replace(p+'.part',dest)
 print('verified',p,flush=True)
def process(p):
 fetch(p)
 if not Path(p+'.ways').exists():sp.run([sys.executable,'extract23.py',p],check=True)
 print('packing',p,flush=True)
 sp.run([sys.executable,'pack.py','maps',p],check=True)
 print('done',p,flush=True)
if __name__=='__main__':
 with ThreadPoolExecutor(int(os.getenv('WORKERS','4'))) as pool:
  jobs={pool.submit(process,p):p for p in sys.argv[1:] or keys}
  errors=[]
  for job in as_completed(jobs):
   if job.exception():
    errors.append(jobs[job])
    print('error',jobs[job],job.exception(),flush=True)
 if errors:sys.exit(str(errors))

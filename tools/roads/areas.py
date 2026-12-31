from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import subprocess as s,json,time,sys
def load(id):
 p=Path("borders")/(str(id)+".json")
 if not p.exists():
  res=s.run(['curl','-fsSL','--max-time','25','--retry','2','https://geo.datav.aliyun.com/areas_v3/bound/'+str(id)+'_full.json','-o',str(p)])
  if res.returncode:print('failed',id,flush=True);return []
  time.sleep(.12)
 return json.loads(p.read_bytes())['features']
single=[110000,120000,310000,500000,810000,820000]
if __name__=='__main__':
 Path("borders").mkdir(exist_ok=True)
 with ThreadPoolExecutor(4) as pool:
  provs=[r['properties']['adcode'] for r in load(100000) if r['properties'].get('childrenNum')]
  if "--east" in sys.argv:provs=[310000,320000,330000,340000]
  places=[]
  for prov,records in zip(provs,pool.map(load,provs)):
   if prov in single:continue
   for rec in records:
    if rec['properties'].get('childrenNum'):places.append(rec['properties']['adcode'])
  print(len(places),flush=True)
  print(sum(len(f) for f in pool.map(load,places)))

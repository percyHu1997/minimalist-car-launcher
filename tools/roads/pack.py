"""Build independent per-city streams in WGS84. Coordinates use half-pixels in the chosen frame."""
import sys,math,pickle,gzip,struct,io,os
from pathlib import Path
import numpy as np, shapely as sh
def gz(data): return gzip.compress(data,compresslevel=9,mtime=0)
def number(a):
 z=2*a if a>=0 else -2*a-1
 while z>=128:
  yield (z&127)|128
  z>>=7
 yield z
def i32(*vals):return struct.pack('>'+len(vals)*'i',*vals)
def f64(*vals):return struct.pack('>'+len(vals)*'d',*vals)
def border(polygon):
 rings=[]
 for p in sh.get_parts(polygon.simplify(.00045,preserve_topology=True)):
  if p.area<.000001:continue
  for ring in sh.get_rings(p):
   arr=np.rint(sh.get_coordinates(ring)[:-1]*100000).astype('>i4')
   deltas=np.diff(arr,axis=0,prepend=[[0,0]]).ravel()
   rings.append(i32(len(arr))+bytes(b for delta in deltas.tolist() for b in number(delta)))
 return i32(len(rings))+b''.join(rings)
def keep_secondary(strokes):
 # Rank whole merged paths by length within the visible frame. Preserve the original
 # geometry and encoding order. Never cut a road at the length budget.
 if len(strokes)<2:return strokes
 lines=sh.from_ragged_array(sh.GeometryType.LINESTRING,
     np.concatenate(strokes).astype(float), (np.cumsum([0]+[len(s) for s in strokes]),))
 lengths=sh.length(sh.clip_by_rect(lines,0,0,2560,1440))
 order=np.argsort(-lengths,kind="stable")
 totals=np.cumsum(lengths[order])
 if totals[-1]==0:return []
 limit=int(np.argmin(np.abs(totals-totals[-1]/2)))+1
 return [strokes[i] for i in sorted(order[:limit])]

def frame(cx,cy,km,wide,isles=False):
 sx=111.32*math.cos(math.radians(cy))*1280/km;sy=110.89*1280/km
 clip=(cx-642/sx,cy-386/sy,cx+642/sx,cy+386/sy)
 ids=tree.query(sh.box(*clip))
 if isles:ids=ids[sh.bounds(roads[ids])[:,1]<17.5]
 arr=roads[ids];kinds=levels[ids]
 # Coordinates are projected before line simplification.
 out=bytearray();counts=[]
 for k in range(2,7):
  data=arr[kinds==k]
  cropped=sh.clip_by_rect(data,*clip)
  pieces=sh.get_parts(cropped)
  if len(pieces)==0:
   counts.append(0);continue
  joined=sh.line_merge(sh.multilinestrings(pieces))
  paths=sh.get_parts(joined)
  def project(xy):return (xy-[cx,cy])*[sx,-sy]+[640,360]
  paths=sh.transform(paths,project)
  minlen=1.6 if wide else 0.60
  if not isles:paths=paths[sh.length(paths)>minlen]
  paths=sh.simplify(paths,(.95 if wide else .45) if k<3 else (.65 if wide else .33),preserve_topology=False)
  coords,indices=sh.get_coordinates(paths,return_index=True)
  coords=np.rint(coords*2).astype('i4')
  lines=np.split(coords,np.where(np.diff(indices))[0]+1)
  strokes=[]
  for a in lines:
   points=[]
   for x,y in a.tolist():
    if not points or points[-1]!=(x,y):points.append((x,y))
   if len(points)<2:continue
   if points[-1]<points[0]:points.reverse()
   strokes.append(tuple(points))
  prevX=prevY=0
  strokes=sorted(set(strokes),key=lambda p:(p[0][0]//64,p[0][1],p[0][0],p))
  if k==2:strokes=keep_secondary(strokes)
  counts.append(len(strokes))
  for pts in strokes:
   out.extend(number(len(pts)))
   for x,y in pts:
    out.extend(number(x-prevX));out.extend(number(y-prevY));prevX=x;prevY=y
 return f64(cx,cy,sx,sy),gz(i32(*counts)+out),counts
import json
from provinces import provinces
from areas import single
from add_areas import xisha,islands
def string(s):
 b=s.encode('utf8')
 return i32(len(b))+b
def rows(code):return json.loads(Path(f'wgs/{code}.json').read_bytes())
def polygon(f):
 p=sh.geometry.shape(f['geometry'])
 return p if p.is_valid else p.buffer(0)
def bounds(file):
 return f64(*file.bounds)+border(file)
def cities(east=False):
 regions={f['properties']['adcode']:f for f in rows(100000)}
 for prov,code in provinces.items():
  if east and code not in (31,32,33,34):continue
  code*=10000
  for f in ([regions[code]] if code in single else rows(code)):
   t=f['properties']
   code2=t['adcode']
   districts=rows(code2) if t['childrenNum'] else []
   children=[(d['properties']['name'],polygon(d)) for d in districts]
   if code2==460300:
    centerIsle,extra=xisha()
    children=[(n,geom.union(extra) if n=='西沙区' else geom) for n,geom in children]
   if code2==350100:
    offshore=next(z[4] for z in islands() if z[2]=='连江县')
    children=[(n,g.difference(offshore) if n=='连江县' else g) for n,g in children]
   if code2==350500:children=[c for c in children if c[0]!='金门县']
   poly=sh.union_all([p for name,p in children]) if children else polygon(f)
   center=tuple(t['center'])
   if code2==460300:center=centerIsle
   if code2==310000:center=(121.477,31.236)
   if not poly.contains(sh.Point(center)):
    point=sh.point_on_surface(max(sh.get_parts(poly),key=lambda g:g.area))
    print('adjust',t['name'],center,point,flush=True)
    center=(point.x,point.y)
   name={810000:'香港',820000:'澳门'}.get(code2,t['name'])
   yield prov,code2,name,center,poly,children
 if not east:yield from islands()
def areas():
 dest=Path('compiled'); dest.mkdir(exist_ok=True)
 records=[]
 for idx,(prov,code,name,center,poly,children) in enumerate(cities("--east" in sys.argv)):
  data=border(poly)+i32(len(children))+b''.join(string(n)+bounds(p) for n,p in children)
  (dest/f'{idx}_area.bin').write_bytes(gz(data))
  x0,y0,x1,y1=poly.bounds
  midx=(x0+x1)*.5;midy=(y0+y1)*.5
  km=max((x1-x0)*111.32*math.cos(math.radians(midy)),(y1-y0)*110.89*1280/720)*1.1
  records.append([idx,prov,code,name,center,poly.bounds,[midx,midy,km],len(children)])
 (dest/'regions.json').write_text(json.dumps(records,ensure_ascii=False,indent=1))
 print(len(records),sum(r[-1] for r in records))
def maps(prov):
 global roads,levels,tree
 dest=Path('compiled')
 with open(prov+'.ways','rb') as fp:roads,levels,_=pickle.load(fp)
 tree=sh.STRtree(roads)
 for idx,p,code,name,center,box,overview,count in json.loads((dest/'regions.json').read_bytes()):
  if p!=prov: continue
  stats=[]
  for detail,(x,y,w) in enumerate([(*center,46),overview]):
   # Avoid showing mainland Hainan in the island inset.
   if code==460300:
    w=5 if detail==0 else w
    projection,data,counts=frame(x,y,w,detail==1,True)
   else:projection,data,counts=frame(x,y,w,detail==1)
   (dest/f'{idx}_{detail}.bin').write_bytes(data)
   stats.append([projection.hex(),len(data),counts])
  (dest/f'{idx}.json').write_text(json.dumps(stats))
  print(idx,name,*[sum(r[2]) for r in stats],*[r[2][0] for r in stats],flush=True)
def combine(target,allowed):
 import shutil
 out=Path(target);out.mkdir(parents=True,exist_ok=True)
 dest=Path('compiled')
 records=json.loads((dest/'regions.json').read_bytes())
 if allowed:
  records=[r for r in records if r[1] in allowed]
  assert [r[0] for r in records]==list(range(len(records))), 'compact build requires initial regions'
 index=bytearray(b'RDM6'+i32(len(records)))
 n=0
 with open(out/'catalog.tsv','w') as report:
  for idx,p,code,name,center,box,overview,count in records:
   area=f'{idx}_area.bin'
   shutil.copyfile(dest/area,out/area)
   index.extend(i32(idx)+string(name)+f64(*box))
   info=dest/f'{idx}.json'
   stats=json.loads(info.read_bytes()) if info.exists() and (not allowed or p in allowed) else []
   if stats and any(len(r[2])!=5 for r in stats):raise ValueError('Rebuild old road frames for '+name)
   ready=bool(stats) and all(sum(s[2]) for s in stats)
   index.extend(bytes([ready]))
   if ready:
    n+=1
    for k,rec in enumerate(stats):
     index.extend(bytes.fromhex(rec[0]))
     road=f'{idx}_{k}.bin'
     shutil.copyfile(dest/road,out/road)
   else:
    stats=[['',0,[0]]]*2
    for k in (0,1):(out/f'{idx}_{k}.bin').unlink(missing_ok=True)
   print(idx,name,*center,*[r[1] for r in stats],*[sum(r[2]) for r in stats],round(overview[-1],2),code,count,p,*[r[2][0] for r in stats],file=report,sep='\t')
 (out/'index.bin').write_bytes(gz(bytes(index)))
 print(n,'of',len(records),'bytes',sum(p.stat().st_size for p in out.glob('*')))
if __name__=='__main__':
 if sys.argv[1]=='areas':areas()
 elif sys.argv[1]=='maps':
  for p in sys.argv[2:]:maps(p)
 else:combine(sys.argv[1],sys.argv[2:])

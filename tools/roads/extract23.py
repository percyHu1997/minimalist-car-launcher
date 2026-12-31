from pathlib import Path
import sys, re, json, pickle, gzip
import numpy as np, shapely as sh, osmium as o
from classify import tier

def read(prov):
 path=prov+'.osm.pbf'
 rels={}; centres=set(); lineids=set()
 for r in o.FileProcessor(path,o.osm.RELATION).with_filter(o.filter.TagFilter(('boundary','administrative'))):
  t=r.tags
  level=t.get('admin_level','')
  if level not in ('4','5','6') and not (level in ('7','8','9') and prov in ('hong_kong','macau','guangdong','hainan')):continue
  name=t.get('name:zh-Hans',t.get('name:zh',t.get('name','')))
  if not name:continue
  refs=[(m.ref,m.role=='inner') for m in r.members if m.type=='w' and m.role in ['outer','inner','']]
  subs=[m.ref for m in r.members if m.type=='r' and m.role in ['subarea']]
  pos=[m.ref for m in r.members if m.type=='n' and m.role in ['admin_centre','label']]
  centres.update(pos)
  lineids.update(k for k,_ in refs)
  rels[r.id]=dict(name=name,lv=int(level),code=t.get('division_code',''),lines=refs,subs=subs,pos=pos)
 coords={}; places={}
 for n in o.FileProcessor(path,o.osm.NODE).with_filter(o.filter.KeyFilter('place','name')):
  if n.id in centres:coords[n.id]=(n.location.lon,n.location.lat)
  if n.tags.get('place') in ('city','town','county','state','municipality'):
   name=n.tags.get('name:zh-Hans',n.tags.get('name:zh',n.tags.get('name','')))
   if name:places.setdefault(name,[]).append((n.location.lon,n.location.lat))
 borders={};roads=[];tags=[];ways=[]
 for w in o.FileProcessor(path,o.osm.NODE|o.osm.WAY).with_locations('flex_mem').with_filter(o.filter.EntityFilter(o.osm.WAY)):
  k=tier(w.tags)
  if k is None and w.id not in lineids: continue
  pts=[(n.lon,n.lat) for n in w.nodes if n.location.valid()]
  if len(pts)<2:continue
  shape=sh.LineString(pts)
  if w.id in lineids:borders[w.id]=shape
  if k is not None and w.tags.get('area')!='yes':
   roads.append(shape);tags.append(k);ways.append(w.id)
 with open(prov+'.admin','wb') as f:pickle.dump((rels,coords,places,borders),f,protocol=5)
 with open(prov+'.ways.tmp','wb') as f:pickle.dump((np.array(roads),np.array(tags,dtype='u1'),np.array(ways)),f,protocol=5)
 Path(prov+'.ways.tmp').replace(prov+'.ways')
 print(prov,len(roads),len(rels),flush=True)
if __name__=='__main__':
 for p in sys.argv[1:]:read(p)

import numpy as np, shapely as sh, struct, sys, pickle
from classify import tier
src=sys.stdin.buffer
roads=[]; levels=[];seen=set()
def integer():return struct.unpack('>i',src.read(4))[0]
while True:
 n=integer()
 if n==0:break
 tags=dict(s.split('=',1) for s in src.read(n).decode().split('\t') if '=' in s)
 data=src.read(integer()*8)
 k=tier(tags)
 if k is None or data in seen or tags.get('area')=='yes':continue
 seen.add(data)
 roads.append(sh.LineString(np.frombuffer(data,dtype='>i4').reshape(-1,2)/1e6))
 levels.append(k)
print('Taiwan',len(roads),np.bincount(levels))
with open('taiwan.ways','wb') as f:pickle.dump((np.array(roads),np.array(levels,dtype='u1'),np.arange(len(levels))),f,protocol=5)

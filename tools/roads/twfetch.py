from fetch import dl,Path,s,cf,shutil
for host in ['ftp-stud.hs-esslingen.de/pub/Mirrors/download.mapsforge.org','download.mapsforge.org']:
 url='https://'+host+'/maps/v5/asia/taiwan.map'
 try:
  header=s.check_output(['curl','-fsSIL','--max-time','18',url]).lower()
  size=int(header.split(b'content-length: ')[-1].splitlines()[0])
  assert size>100000000
  print(url,size,flush=True);break
 except Exception as e:print(e,flush=True)
else:raise IOError()
Path('tw').mkdir(exist_ok=True)
tasks=[(url,i,min(i+750000,size),Path('tw')/str(i)) for i in range(0,size,750000)]
with cf.ThreadPoolExecutor(8) as pool:
 with open('taiwan.part','wb') as out:
  for _,t in zip(pool.map(dl,tasks),tasks):
   out.write(t[-1].read_bytes())
assert Path('taiwan.part').stat().st_size==size
Path('taiwan.part').rename('taiwan.map')

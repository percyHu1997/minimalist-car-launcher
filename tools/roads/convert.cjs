const fs=require("fs"),ct=require("coordtransform")
fs.mkdirSync('wgs',{recursive:true})
function convert(a) {
  if(typeof a[0]!=='number') return a.map(convert)
  const w=ct.gcj02towgs84(...a)
  const g=ct.wgs84togcj02(...w)
  return w.map((v,i)=>+(v+a[i]-g[i]).toFixed(6))
}
for (const file of fs.readdirSync('borders').filter(n=>n.endsWith('.json'))) {
  let rows=JSON.parse(fs.readFileSync('borders/'+file)).features
  for(const f of rows){
    if(f.properties.center)f.properties.center=convert(f.properties.center)
    if(f.geometry)f.geometry.coordinates=convert(f.geometry.coordinates)
  }
  fs.writeFileSync('wgs/'+file,JSON.stringify(rows))
}

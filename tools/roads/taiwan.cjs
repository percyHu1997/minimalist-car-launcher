const fs=require('fs'), t=require('taiwan-atlas/towns-10t.json'), topo=require('topojson-client')
const convert=require('opencc-js').Converter({from:'tw',to:'cn'})
const byCounty=new Map()
for(const f of topo.feature(t,t.objects.towns).features){
 const name=convert(f.properties.COUNTYNAME), town=convert(f.properties.TOWNNAME)
 if(!byCounty.has(name))byCounty.set(name,[])
 f.properties={name:town}
 byCounty.get(name).push(f)
}
for(const [k,v] of byCounty)console.log(k,v.map(t=>t.properties.name).join(' '))
fs.writeFileSync('wgs/tw.json', JSON.stringify(Object.fromEntries(byCounty)))

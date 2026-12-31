from pathlib import Path
import json, pickle
import shapely as sh

def xisha():
    with open('hainan.admin','rb') as f:
        rels, points, places, edges = pickle.load(f)
    rings = sh.polygonize([edges[i] for i, inner in rels[6753150]['lines'] if not inner])
    return places['三沙市'][0], sh.union_all(sh.get_parts(rings))

def islands():
    seats = '台东市 屏东市 斗六市 彰化市 苗栗市 竹北市 太保市 苓雅区 宜兰市 南竿乡 金城镇 西区 马公市 南投市 花莲市 仁爱区 信义区 板桥区 中西区 桃园区 西区 北区'.split()
    towns = json.loads(Path('wgs/tw.json').read_bytes())
    for n,((name,fs),seat) in enumerate(zip(towns.items(),seats)):
        children=[(f['properties']['name'],sh.geometry.shape(f['geometry']).buffer(0)) for f in fs]
        center=sh.point_on_surface(dict(children)[seat])
        poly=sh.union_all([p for _,p in children])
        yield 'taiwan',710001+n,name,(center.x,center.y),poly,children

"""Low to high: rural connectors, secondary, provincial, arterial, urban express, motorway."""
import re
def major(tags):
    category=tags.get('highway')
    if category=='motorway':return 5
    if category not in ('trunk','primary','secondary','tertiary','unclassified'):return None
    name=tags.get('name:zh',tags.get('name',''))
    ref=tags.get('ref','').upper().replace(' ','')
    if category in ('trunk','primary','secondary') and (
       tags.get('expressway')=='yes' or tags.get('motorroad')=='yes' or
       any(t in name for t in ('高架','快速路','快速通道','中环路','快速干道')) or
       (category=='trunk' and (tags.get('bridge') in ('viaduct','yes') or tags.get('layer') in ('2','3','4')))):
        return 4
    if re.search(r'(^|;)G[0-9]',ref) or '国道' in name:return 3
    if re.search(r'(^|;)S[0-9]',ref) or '省道' in name:return 2
    if re.search(r'(^|;)Y[0-9]',ref) or '乡道' in name:return 0
    if category in ('primary','trunk'):return 3
    if category=='secondary':return 1
    if category=='tertiary' and (re.search(r'(^|;)X[0-9]',ref) or '县道' in name):return 0
    return None


def tier(tags):
    kind=tags.get("highway")
    if not kind or tags.get("access") in ("no","private") or tags.get("motor_vehicle")=="no": return None
    higher=major(tags)
    if higher is not None and higher>0:return higher+1
    return None

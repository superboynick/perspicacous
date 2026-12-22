"""Pure standard-library layout and bounds. All units are metres, +X east, +Z south."""
from pathlib import Path
from collections import defaultdict
import math
import json

ROOT=Path(__file__).resolve().parent


def read():
    maps={}
    for line in (ROOT/'geometry.txt').read_text(encoding='utf8').splitlines():
        typ,*values=line.split()
        if typ=='map':
            key,w,d=values
            data=maps[key]=defaultdict(list)
            data['size']=(float(w),float(d))
            data['id']=key
        elif typ=='row':
            data[typ].append(values[0])
        elif typ in ('cell','ice'):
            data[typ]=float(values[0])
        elif typ in ('leg','solid'):
            data[typ].append((values[0],*(float(v) for v in values[1:])))
        elif typ=='stats':
            counted=tuple(len(data[t]) for t in ('step','trace','split'))
            assert counted==tuple(map(int,values))
        else:
            data[typ].append(tuple(map(float,values)))
    assert len(maps)==18
    return maps


def offset(x,z,dx,dz):
    return lambda u,v:(x+u*dx-v*dz,z+u*dz+v*dx)


def box(pt,x0,z0,x1,z1):
    return pt(x0,z0),pt(x1,z0),pt(x1,z1),pt(x0,z1)


def bounds(m):
    if m['id'][0]=='3':
        points=[]
        for x,z,y,r in m['hub']:
            points.extend(((x-r,z-r),(x+r,z+r)))
        for x,z,endx,endz,dx,dz,w,y,side in m['deck']:
            points.extend(box(offset(x,z,dx,dz),0,-w/2,math.hypot(endx-x,endz-z),w/2))
    else:
        points=[(0,0),m['size']]
        for kind,x,z,a,b,c,s,h in m.get('solid',[]):
            points.extend(box(offset(x,z,c,-s),-a,-b,a,b))
    xx,zz=zip(*points)
    x0=math.floor(min(xx)*100+1e-6)/100-2
    z0=math.floor(min(zz)*100+1e-6)/100-2
    x1=math.ceil(max(xx)*100-1e-6)/100+2
    z1=math.ceil(max(zz)*100-1e-6)/100+2
    for track in ('step','trace','split'):
        for x,z in m[track]:
            if not (x0<=x<=x1 and z0<=z<=z1):
                raise ValueError((m['id'],track,x,z,x0,z0,x1,z1))
    return [round(v,2) if v%1 else int(v) for v in (x0,z0,x1-x0,z1-z0)]


def index(maps):
    data={key:bounds(m) for key,m in maps.items()}
    (ROOT/'bounds.json').write_text(json.dumps(data,separators=(',',':'))+'\n',encoding='utf8')
    return data


if __name__=='__main__':
    maps=read()
    for key,extents in index(maps).items():print(key,extents)
    print(*[(tag,sum(len(m[tag]) for m in maps.values())) for tag in ('step','trace','split')])

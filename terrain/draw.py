"""Draw three families of overhead SVGs in game metres. No hand-authored route data."""
from math import sin,cos,hypot,pi
from survey import ROOT,read,index,offset,box


def fmt(value):
    s=f'{value:.3f}'.rstrip('0').rstrip('.')
    return '0' if s=='-0' else s


def coords(p):
    return fmt(p[0])+' '+fmt(p[1])


def path(points,closed=True):
    return 'M'+' '.join(coords(p) for p in points)+('Z' if closed else '')


def shifted(points,dx,dz):
    return [(x+dx,z+dz) for x,z in points]


def ring(x,z,r,n=12):
    return [(x+r*cos(i*2*pi/n),z+r*sin(i*2*pi/n)) for i in range(n)]


def center(p,q,f=.5):
    return p[0]+(q[0]-p[0])*f,p[1]+(q[1]-p[1])*f


def mix(a,b,k):
    k=max(0,min(1,k))
    return ''.join(f'{round((1-k)*int(a[i:i+2],16)+k*int(b[i:i+2],16)):02x}' for i in (0,2,4))


class Art:
    def __init__(self,extent):
        self.extent=extent
        self.out=['<svg xmlns="http://www.w3.org/2000/svg" viewBox="'+' '.join(fmt(v) for v in extent)+'">']

    def paths(self,d,fill=None,stroke=None,weight=0,opacity=1,more=''):
        if not d:return
        attrs=' fill="'+('#'+fill if fill else 'none')+'"'
        if stroke:attrs+=' stroke="#'+stroke+'" stroke-width="'+fmt(weight)+'" stroke-linejoin="bevel"'
        if opacity!=1:attrs+=' opacity="'+fmt(opacity)+'"'
        self.out.append('<path'+attrs+more+' d="'+d+'"/>')

    def poly(self,p,color,edge=None,width=0,alpha=1):
        self.paths(path(p),color,edge,width,alpha)

    def line(self,p,color,width,alpha=1):
        self.paths(path(p,False),None,color,width,alpha)

    def lines(self,segments,color,width,alpha=1):
        self.paths(''.join(path(s,False) for s in segments),None,color,width,alpha)

    def save(self,name):
        (ROOT/'svg'/name).write_text('\n'.join(self.out+['</svg>','']),encoding='ascii')


# Walk each boundary clockwise, retaining holes. Turn right at diagonal contacts
# to avoid joining two corridors that only touch at a corner of the grid.
def contour(rows,cell,include):
    filled={(x,z) for z,s in enumerate(rows) for x,ch in enumerate(s) if include(ch)}
    dirs=[(1,0),(0,1),(-1,0),(0,-1)]
    edges=set()
    for x,z in filled:
        for direction,(u,v,i,j) in enumerate([(x,z,x,z-1),(x+1,z,x+1,z),(x+1,z+1,x,z+1),(x,z+1,x-1,z)]):
            if (i,j) not in filled:edges.add((u,v,direction))
    parts=[]
    side=[[] for _ in dirs]
    while edges:
        start=min(edges)
        x,z,d=start
        pts=[]
        while True:
            a=(x*cell,z*cell)
            pts.append(a)
            while True:
                edges.remove((x,z,d))
                dx,dz=dirs[d]
                x+=dx
                z+=dz
                if (x,z,d) not in edges:break
            side[d].append([a,(x*cell,z*cell)])
            if (x,z)==start[:2]:break
            d=next((d+t)%4 for t in (1,-1,2) if (x,z,(d+t)%4) in edges)
        parts.append(path(pts))
    return ''.join(parts),side


def town(art,m):
    cell=m['cell']
    rows=m['row']
    floors,edges=contour(rows,cell,lambda ch:ch!='#')
    # Recessed streets with charcoal sides. Each outline follows an actual wall.
    art.paths(floors,'191926','1d1c2b',2.5,1,' fill-rule="evenodd" transform="translate(.28 .56)"')
    art.paths(floors,'50495f','28253b',1.6,1,' fill-rule="evenodd"')
    # South-east cast shadows from the north and west wall faces.
    shadows=''
    for (x,z),(u,v) in edges[0]:
        shadows+=path([(x,z),(u,v),(u,v+1.26),(x+.68,z+1.26)])
    for (x,z),(u,v) in edges[3]:
        shadows+=path([(x,z),(u,v),(u+.68,v+1.26),(x+.68,z)])
    art.paths(shadows,'343149')
    art.lines(edges[0]+edges[3],'26233a',.38)
    art.lines(edges[1]+edges[2],'8d8197',.43)
    art.lines(edges[0]+edges[3],'635979',.21)
    raised,r=contour(rows,cell,lambda ch:ch=='=')
    art.paths(raised,'776481','30293e',.52)
    art.lines(r[0]+r[3],'b89a9f',.45)
    art.lines(r[1]+r[2],'483851',.5)
    for row,line in enumerate(rows):
        for col,ch in enumerate(line):
            if ch not in 'vc%^g':continue
            x,z=(col+.5)*cell,(row+.5)*cell
            horiz=(rows[row-1][col]!='#')+(rows[row+1][col]!='#') >= (line[col-1]!='#')+(line[col+1]!='#')
            pt=offset(x,z,1,0) if horiz else offset(x,z,0,1)
            if ch=='g':
                art.poly(ring(x,z,1.06,8),'32304b','afa1c4',.34)
                art.line([(x-.38,z),(x+.38,z)],'77648e',.25)
            elif ch=='^':
                art.poly(box(pt,-1.78,-1.78,1.78,1.78),'645293','312b49',.4)
                for d in [-.6,.65]:
                    art.line([pt(-1.2,d+.42),pt(0,d-.4),pt(1.2,d+.42)],'b7a3de',.48)
            elif ch=='%':
                art.poly(box(pt,-1.98,-1.75,1.98,1.75),'885642','302438',.45)
                art.lines([[pt(-1.55,s*1.38),pt(1.55,-s*1.38)] for s in (1,-1)],'d8a177',.55)
            elif ch=='v':
                art.poly(box(pt,-2,-1.2,2,1.2),'875e52','342535',.38)
                art.line([pt(-2,-.64),pt(2,-.64)],'d29c7c',.45)
            elif ch=='c':
                art.poly(box(pt,-2,-1.36,2,1.36),'332e46','907da4',.36)
                art.lines([[pt(u,-1.26),pt(u,1.26)] for u in (-1.46,1.46)],'bc8eae',.62)


def basin(art,m):
    w,d=m['size']
    art.poly([(0,0),(w,0),(w,d),(0,d)],'354b64')
    # The colour of each snow facet follows a local rise of the real height map.
    samples=m['sample']
    facets={}
    for j in range(8):
        for i in range(6):
            a,b,c,e=[samples[j*7+i+k] for k in (0,1,8,7)]
            tris=((a,b,c),(a,c,e)) if b[2]+e[2]<a[2]+c[2] else ((a,b,e),(e,b,c))
            for t in tris:
                tilt=(t[2][2]-t[0][2])+.29*(t[1][2]-t[0][2])
                colour=mix('304358','425e77',round(max(0,min(1,.52+tilt*.28))*5)/5)
                facets[colour]=facets.get(colour,'')+path(t)
    for colour,shape in sorted(facets.items()):art.paths(shape,colour)
    if m.get('ice'):
        width=m['ice']
        stream=m['river']
        left,right=[[(x+k*width,z) for x,z in stream] for k in (-1,1)]
        art.poly(left+right[::-1],'226184')
        for i in range(0,len(stream)-1,12):
            end=min(len(stream)-1,i+12)
            art.poly([left[i],right[i],left[end]],'327da0',None,0,.54)
        art.line(left,'61a5b9',.42)
        art.line(right,'639bb4',.5)
    shadows=''
    for kind,x,z,a,b,c,s,h in m['solid']:
        if kind in ('RIDGE','DECK','RADAR','SHED'):
            corners=box(offset(x,z,c,-s),-a,-b,a,b)
            shadows+=path(shifted(corners,min(1.05,h*.13),min(1.18,h*.17)))
        if kind in ('PINE','SPRING'):
            shadows+=path([(x-1.05,z+.68),(x+.5,z-.5),(x+2.3,z+2.68),(x+.7,z+2)])
    art.paths(shadows,'122133',opacity=.58)
    for x1,z1,x2,z2 in m['cable']:
        art.line([(x1,z1),(x2,z2)],'152737',.73)
        art.line([(x1,z1),(x2,z2)],'91a5b7',.27)
    priority=['RIDGE','DECK','SHED','RADAR','CASE','LOG','SLIT','PYLON','PINE','SPRING']
    for kind,x,z,a,b,c,s,h in sorted(m['solid'],key=lambda p:priority.index(p[0])):
        pt=offset(x,z,c,-s)
        p,q,r,t=box(pt,-a,-b,a,b)
        if kind=='RIDGE':
            art.poly([p,q,r,t],'182939','14212c',.46)
            peak=pt(-a*.12,-b*.15)
            ledge=pt(-a*.63,b*.27)
            art.poly([p,q,peak,ledge],'53718d')
            art.poly([p,ledge,t],'3c526d')
            art.poly([q,r,peak],'263952')
            art.poly([t,ledge,peak,r],'21344c')
            art.poly([q,peak,ledge,pt(-a*.05,-b*.31)],'8caac0')
            art.line([p,q],'758fa9',.42)
        elif kind in ('SHED','DECK','RADAR'):
            art.poly([p,q,r,t],{'SHED':'784436','DECK':'465870','RADAR':'485f83'}[kind],'152536',.59)
            if kind=='SHED':
                mid1,mid2=(pt(-a,0),pt(a,0)) if a>=b else (pt(0,-b),pt(0,b))
                art.poly([p,q,mid2,mid1] if a>=b else [p,mid1,mid2,t],'a76649')
                art.line([mid1,mid2],'d99d75',.44)
                art.line([p,q],'d0a183',.29)
            elif kind=='DECK':
                art.line([t,p,q],'8da4b7',.48)
                art.lines([[pt(-a,l*b),pt(a,l*b)] for l in (-.5,0,.5)],'2c3b50',.28)
            else:
                art.poly(ring(x,z,2.27,10),'24374d','88aeca',.46)
                art.poly([pt(-1.75,.85),pt(-1,-1.34),pt(1.6,-.75),pt(0,.34)],'a8c3d0')
        elif kind=='CASE':
            art.poly([p,q,r,t],'507b78','1b313b',.36)
            art.line([pt(-a*.9,0),pt(a*.9,0)],'71b098',.34)
        elif kind in ('LOG','SLIT'):
            art.poly([p,q,r,t],'7c5541' if kind=='LOG' else '9b6040','1f2c3c',.38)
            art.line([p,q],'cd9470',.35)
            if kind=='SLIT':
                art.lines([[pt(u-.65,-b),pt(u+.65,b)] for u in (-a*.5,0,a*.5)],'503c39',.62)
        elif kind=='PYLON':
            art.poly(ring(x,z,max(a,.58),4),'a5b4ba','192832',.29)
        else:
            spring=kind=='SPRING'
            radius=1.87 if spring else 1.32+(h-12)*.035
            def tree(u,v):return x+u*radius,z+v*radius
            art.poly([tree(0,-1.29),tree(.75,-.04),tree(.46,-.04),tree(1,.86),
                      tree(0,.61),tree(-1,.86),tree(-.46,-.04),tree(-.75,-.04)],
                     'ab7143' if spring else '1d514f','10232b',.46)
            art.poly([tree(0,-1.29),tree(0,.61),tree(-1,.86),tree(-.46,-.04),tree(-.75,-.04)],
                     'dfab6b' if spring else '609588')
            art.line([tree(-.66,-.05),tree(0,-1.26),tree(.42,-.63)],'d7b185' if spring else '95b3ad',.21)


def connection(art,leg):
    kind,x,z,dx,dz,n,a,b,side,y,tip=leg
    pt=offset(x,z,dx,dz)
    if kind=='WALL':
        v=-2.36*side
        art.line([pt(a,v),pt(b,v)],'131923',3.2)
        art.line([pt(a,v),pt(b,v)],'ae7844',2.25)
        art.line([pt(a,v+.65*side),pt(b,v+.65*side)],'dbb775',.62)
        art.lines([[pt(u-1,v-.9),pt(u+.4,v+.9)] for u in range(7,int(b),4)],'564435',.62)
    if kind=='RAIL':
        art.line([pt(tip,0),pt(n-tip,0)],'122032',3.85)
        art.line([pt(tip,0),pt(n-tip,0)],'326c98',2.95)
        art.lines([[pt(tip,v),pt(n-tip,v)] for v in (-1.15,1.15)],'549dbf',.62)
        art.lines([[pt(u,-1.76),pt(u,1.76)] for u in range(4,int(n-tip),3)],'6eb9cd',.93)
        art.line([pt(tip,0),pt(n-tip,0)],'427da2',.78)
    if kind in ('GAP','LIFT'):
        art.poly(box(pt,a-.9,-4.56,a,4.56),'c49358','242635',.28)
        art.line([pt(b+.36,-4.9),pt(b+.36,4.9)],'a9abb2',.79)
        art.lines([[pt(a-.89,j-.48),pt(a,j+.26)] for j in (-4,-2,0,2,4)],'54453d',.45)
        if kind=='LIFT':
            u=a-2.3
            art.poly(box(pt,u-1.65,-4.35,u+1.65,4.35),'35749e','192732',.47)
            for k in (-2.78,0,2.78):
                xx,zz=pt(u,k)
                art.poly(ring(xx,zz,1.24,8),'192d41','6bb2cd',.28)
                for i in range(3):
                    th=i*2*pi/3
                    art.poly([(xx,zz),(xx+cos(th),zz+sin(th)),(xx+.83*cos(th+.9),zz+.83*sin(th+.9))],'74acc1')
    if kind=='LOW':
        art.poly(box(pt,a,-5.2,b,5.2),'92534b','1b2531',.47)
        art.lines([[pt(a,k-.75),pt(b,k+.75)] for k in (-4,-2,0,2,4)],'d09880',.64)
        art.lines([[pt(a,j),pt(b,j)] for j in (-4.75,4.75)],'482f36',1.04)


def port(art,m):
    stack=[]
    for x,z,endx,endz,dx,dz,w,h,side in m['deck']:
        length=hypot(endx-x,endz-z)
        pt=offset(x,z,dx,dz)
        stack.append((h,'deck',box(pt,0,-w/2,length,w/2),side))
    for x,z,h,r in m['hub']:
        stack.append((h,'hub',ring(x,z,r,12),r<6))
    for leg in m['leg']:
        stack.append((leg[-2],'leg',leg,False))
    stack.sort(key=lambda item:item[0])
    while stack:
        layer=[]
        floor=stack[0][0]
        while stack and stack[0][0]<floor+4:layer.append(stack.pop(0))
        for h,kind,pts,side in layer:
            if kind!='leg':art.poly(shifted(pts,.33,.75),'0a0c15','0a0c15',1.27)
        for h,kind,pts,side in layer:
            if kind!='leg':art.poly(pts,'253948' if side else '304264','101823',.9)
        for h,kind,pts,side in layer:
            if kind=='leg':continue
            k=(h-6)/24
            color=mix('2f5168','48788a',k) if side else mix('435576','7383a4',k)
            art.poly(pts,color)
            if kind=='deck':
                p,q,r,t=pts
                edges=[(p,q),(t,r)]
                art.lines(edges,'80a3ae' if side else '92a5c4',.58)
                art.line([t,r],'26384c',.7)
                if hypot(p[0]-q[0],p[1]-q[1])>9:
                    for frac in (.25,.75):
                        v=center(p,q,frac)
                        a=center(t,r,frac)
                        art.line([v,center(v,a,.18)],'31445b',.48)
                        art.line([a,center(a,v,.18)],'31445b',.48)
            else:
                art.line(pts[6:11],'77a4ac' if side else '92a3bf',.58)
                art.line(pts[1:5],'253949',.73)
                art.poly([pts[6],pts[8],pts[9],pts[10],pts[11],center(pts[3],pts[9])],
                         'aac6da',None,0,.12)
        for h,kind,pts,side in layer:
            if kind=='leg':connection(art,pts)


def render():
    maps=read()
    extents=index(maps)
    (ROOT/'svg').mkdir(exist_ok=True)
    for k,m in maps.items():
        image=Art(extents[k])
        {'1':town,'2':basin,'3':port}[k[0]](image,m)
        image.save(k+'.svg')


if __name__=='__main__':render()

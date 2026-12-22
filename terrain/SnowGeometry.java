package bell.whiteout;

import bell.Session;
import bell.Terrain;

/** Same package as Valley so all dimensions are checked at compile time. */
public final class SnowGeometry {
    public static void export(Terrain to,Session s) {
        Valley v=((Whiteout)s.other).valley;
        for(Valley.Solid b:v.solids) {
            if(b.kind==Valley.Kind.POST || b.kind==Valley.Kind.ARCH)continue;
            to.row("solid",b.kind,b.x,b.z,b.halfX,b.halfZ,b.cos,b.sin,b.top-b.floor);
            // Check the inverse orientation used below to draw roof and cliff polygons.
            for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}) {
                float x=b.x+i*b.halfX*b.cos+j*b.halfZ*b.sin;
                float z=b.z-i*b.halfX*b.sin+j*b.halfZ*b.cos;
                if(Math.abs(b.localX(x,z)-i*b.halfX)>.0001f || Math.abs(b.localZ(x,z)-j*b.halfZ)>.0001f)
                    throw new AssertionError("Bad rotation");
            }
        }
        for(Valley.Cable c:v.cables)to.row("cable",c.x1(),c.z1(),c.x2(),c.z2());
        if(v.hasIce()) {
            to.row("ice",Valley.ICE_HALF_WIDTH);
            for(int z=0;z<v.depth;z++)to.row("river",v.riverX(z),z);
            to.row("river",v.riverX(v.depth),v.depth);
        }
        // Sample the actual snow slope to shade the basin's large facets.
        for(int z=0;z<=8;z++)for(int x=0;x<=6;x++) {
            float px=x*v.width/6,pz=z*v.depth/8;
            to.row("sample",px,pz,v.ground(px,pz));
        }
    }
}

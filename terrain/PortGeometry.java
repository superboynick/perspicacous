package bell.breakline;

import bell.Session;
import bell.Terrain;

/** Export real 3D deck edges and apply the game's right-hand side convention. */
public final class PortGeometry {
    public static void export(Terrain to,Session s) {
        Course c=((Breakline)s.other).course;
        for(Course.Point p:c.hubs)to.row("hub",p.x(),p.z(),p.y(),Course.HUB);
        for(Course.Deck d:c.decks) {
            to.row("deck",d.a.x(),d.a.z(),d.b.x(),d.b.z(),d.dx,d.dz,d.width,
                    (d.a.y()+d.b.y())*.5f,d.bypass?1:0);
            if(Math.abs(d.x(d.length,0)-d.b.x())>.0001f || Math.abs(d.z(d.length,0)-d.b.z())>.0001f)
                throw new AssertionError("Bad deck");
        }
        for(Course.Leg e:c.legs) {
            if(e.detourA!=null)for(Course.Point p:new Course.Point[]{e.detourA,e.detourB})
                to.row("hub",p.x(),p.z(),p.y(),4.6f);
            to.row("leg",e.kind,e.a.x(),e.a.z(),e.dx,e.dz,e.length,e.entry,e.exit,e.side,
                    (e.a.y()+e.b.y())*.5f,Course.RAIL_TIP);
        }
    }
}

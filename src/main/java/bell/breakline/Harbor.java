package bell.breakline;

import bell.render.InkMesh;
import bell.render.Palette;
import java.util.function.Consumer;

import static bell.breakline.Breakline.YELLOW;
import static bell.breakline.Course.*;
import static bell.breakline.Raceworks.*;
import static java.lang.Math.*;

/** Environment, pace craft and moving checkpoint machinery. */
final class Harbor {
    // Opposite edges of a single italic S stroke, from the upper tip down.
    private static final float[][] STENCIL={
            {.136f,.110f,.224f,.158f},
            {.111f,.162f,.175f,.238f},
            {.072f,.170f,.082f,.270f},
            {-.040f,.171f,-.060f,.269f},
            {-.088f,.145f,-.160f,.215f},
            {-.102f,.112f,-.202f,.118f},
            {-.096f,.107f,-.164f,.033f},
            {-.051f,.085f,-.085f,-.009f},
            {.119f,.030f,.077f,-.060f},
            {.179f,-.034f,.087f,-.074f},
            {.189f,-.128f,.093f,-.100f},
            {.128f,-.215f,.064f,-.139f},
            {.040f,-.255f,.026f,-.155f},
            {-.114f,-.255f,-.102f,-.155f},
            {-.209f,-.216f,-.143f,-.140f},
            {-.252f,-.143f,-.164f,-.095f}
    };
    private final Course course;
    private final Port port;

    Harbor(Course course) { this.course = course; port = new Port(course); }

    void staticWorld(InkMesh m, Consumer<InkMesh> flush) {
        sea(m);
        flush.accept(m);
        for (int i=0; i<course.hubs.size(); i++) {
            Point p=course.hubs.get(i);
            hub(m,p,false,overlapsRoad(p));
            if (i>0) gate(m,course.legs.get(i-1),i,i==course.legs.size());
            if (i<course.legs.size()) {
                Leg leg=course.legs.get(i);
                equipment(m,leg);
                wayfinding(m,leg,i==0);
                if (leg.detourA!=null) {
                    hub(m,leg.detourA,true,overlapsRoad(leg.detourA));
                    hub(m,leg.detourB,true,overlapsRoad(leg.detourB));
                }
            }
            flush.accept(m);
        }
        for (Deck deck : course.decks) {
            deck(m,deck);
            flush.accept(m);
        }
        port.build(m,flush);
    }

    private boolean overlapsRoad(Point p) {
        for (Deck deck : course.decks) {
            float height=deck.surface(p.x(),p.z(),5.4f);
            if (Float.isFinite(height) && height<p.y()-6) return true;
        }
        for (Leg leg : course.legs) {
            float u=leg.along(p.x(),p.z());
            if (u<0 || u>leg.length || abs(leg.side(p.x(),p.z()))>10) continue;
            if (leg.y(u)<p.y()-6) return true;
        }
        return false;
    }

    private void sea(InkMesh m) {
        int base=course.colors.paving();
        m.mat(InkMesh.PLAIN);
        int dark=Palette.tint(base,.84f), light=Palette.tint(base,1.16f);
        float cx=course.width/2, cz=course.depth/2;
        m.quad(cx-650,-.23f,cz+650, cx+650,-.23f,cz+650,
                cx+650,-.23f,cz-650,cx-650,-.23f,cz-650,base);
        // Large angular patches and fine wind rows read at different heights.
        for(int x=-15;x<16;x++) for(int z=-17;z<18;z++) {
            float wx=cx+13*x+4*(float)sin(x+z*51.7);
            float wz=cz+10*z+3*(float)cos(7.1*x+z*8.4);
            float wave=(float)sin(x*7.1+z*13.8);
            float w=4.6f+wave*2;
            m.tri(wx-w,-.18f,wz,wx+1,-.18f,wz+3+wave,wx+w+1,-.18f,wz-.85f,
                    (x+z)%2==0 ? dark : light);
            m.tri(wx-w,-.18f,wz,wx+w+1,-.18f,wz-.85f,wx,-.18f,wz-1.8f,light);
            m.tri(wx-w,-.12f,wz,wx+w*.35f,-.1f,wz-.39f,wx-1,-.12f,wz-.74f,
                    wave>.15f ? SEAFOAM : BLUE);
            if (wave>.6f) m.tri(wx,-.09f,wz+.2f,wx+w*.56f,-.09f,wz+.18f,
                    wx+.9f,-.09f,wz+.08f,WHITE);
        }
    }

    void draw(InkMesh m, Breakline run, float time, float pulse, float reset) {
        glints(m,time);
        for (int i=0;i<course.legs.size();i++) {
            Leg leg=course.legs.get(i);
            lights(m,leg,time,i-run.gates,i+1==course.legs.size(),run.gates==i+1 ? pulse : 0);
            machinery(m,leg,time);
        }
        if(run.hasPaceCraft())paceCraft(m,run,time);
        port.animate(m,time);
        if (run.grinding() || run.wallRunning()) {
            m.glow(.83f);
            for (int i=0;i<12;i++) {
                float u=(time*3+i*.35f)%1;
                float x=run.player.x + (i%2==0 ? .42f : -.42f) - run.player.vx*.08f*u;
                float z=run.player.z - run.player.vz*.08f*u;
                m.rod(x,run.player.y+.23f+u,z,x,run.player.y+.07f+u,z+.14f,.026f,0,3,
                        i%3==0 ? WHITE : YELLOW);
            }
            m.glow(0);
        }
        if (reset>0) {
            m.push();
            m.translate(run.player.x,run.player.y+.15f,run.player.z);
            m.rotateX(-90);
            m.glow(.7f);
            m.ring(0,0,0,1.3f+(.72f-reset)*6,reset*.23f,28,SEAFOAM);
            m.glow(0);
            m.pop();
        }
        m.mat(InkMesh.PLAIN);
    }

    private void glints(InkMesh m,float time) {
        m.mat(InkMesh.PLAIN);
        m.glow(.42f);
        for(int i=0;i<180;i++) {
            float phase=(time*.31f+i*.618f)%1;
            float r=1-abs(2*phase-1);
            float x=(i*79.41f)%(course.width+30)-15+phase*6;
            float z=(i*133.113f)%(course.depth+30)-15+phase;
            m.tri(x-4.8f*r,-.045f,z,x+r,-.04f,z+.15f,x+1.3f*r,-.045f,z-.24f,
                    i%3==0 ? WHITE : SEAFOAM);
        }
        m.glow(0);
    }

    private void paceCraft(InkMesh m, Breakline run, float time) {
        float progress=(float)run.time()/course.target;
        if (progress>=1.035f) return;
        float distance=course.total*progress;
        int i=0;
        Leg leg=course.legs.get(i);
        while(i+1<course.legs.size() && distance>leg.startDistance+leg.length)
            leg=course.legs.get(++i);
        // The craft waits in view to the right, merging onto its pace line
        // before the first gate. It banks through the centre of each bend.
        float staging=max(0,1-distance/15);
        float u=max(0,min(leg.length,distance-leg.startDistance))+5.4f*staging*staging;
        float approach=max(0,1-(leg.length-u)/5.7f);
        float departure=max(0,1-u/5.7f);
        float h=leg.y(u)+2.13f+.2f*(float)sin(time*4.1f);
        if(leg.kind==Kind.LIFT || leg.kind==Kind.GAP)
            h+=2.5f*max(0,1-abs(u-leg.length/2)/10);
        float side=leg.kind==Kind.WALL ? leg.side*2.25f : 2.68f;
        side*=1-max(approach,departure);
        float turn=leg.turn*approach+(i==0 ? 0 : course.legs.get(i-1).turn*departure);
        float x=leg.x(u,side), z=leg.z(u,side);
        float separation=min(1,run.player.dist(x,z)*.49f);
        if(separation<.02f) return;
        m.push();
        m.mat(InkMesh.METAL);
        m.translate(x,h,z);
        float scale=.83f*separation;
        m.scale(scale,scale,scale);
        m.rotateY(leg.yawDegrees()+(float)toDegrees(turn*.5f)*(approach>0 ? -1 : 1));
        m.rotateZ((float)sin(time*2.8)*6-13*turn);
        m.rotateX(-6);
        m.rod(0,0,.73f,0,0,-.55f,.34f,.51f,7,INK);
        m.rod(0,.04f,.66f,0,.04f,-.71f,.32f,.48f,7,RED);
        m.rod(0,.04f,-.7f,0,-.08f,-1.46f,.48f,.033f,7,RED);
        m.rod(0,.36f,-.23f,0,.22f,-1.05f,.29f,.1f,7,NAVY);
        for(int s=-1;s<=1;s+=2) {
            m.tri(s*.22f,.1f,-.9f,s*1.24f,.08f,.56f,s*.22f,.08f,.23f,RED);
            m.tri(s*.24f,.13f,-.68f,s*.89f,.1f,.45f,s*.44f,.12f,.27f,WHITE);
            m.tri(s*.34f,.12f,.24f,s*.64f,.78f,.84f,s*.34f,.14f,.88f,RED);
            m.rod(s*.85f,.02f,-.6f,s*.85f,.02f,.71f,.16f,.23f,8,INK);
            m.rod(s*.85f,.02f,-.44f,s*.85f,.02f,.53f,.2f,.246f,8,RED);
            m.glow(.85f);
            m.rod(s*.85f,.02f,.72f,s*.85f,.02f,.79f,.18f,.17f,8,LEMON);
            float tail=run.ticks>0 ? 1.57f*separation : .34f;
            m.rod(s*.85f,.02f,.82f,s*.85f,.02f,.92f+tail+.2f*(float)sin(time*42),.15f,0,5,RED);
            m.glow(0);
        }
        m.box(0,.02f,.75f,.83f,.7f,.12f,RED);
        m.box(0,.02f,.82f,.71f,.6f,.06f,INK);
        m.glow(1);
        // A stencilled S marks the drone as the target time.
        m.translate(0,.01f,.864f);
        for(int k=1;k<STENCIL.length;k++) {
            float[] a=STENCIL[k-1],b=STENCIL[k];
            m.quad(a[0],a[1],0,a[2],a[3],0,b[2],b[3],0,b[0],b[1],0,LEMON);
        }
        m.glow(0);
        m.pop();
    }
}

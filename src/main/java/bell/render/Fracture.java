package bell.render;

import bell.game.Chain.Defeat;
import bell.game.Run;
import static java.lang.Math.*;

/** The shell opens along its old seam, a small star marks the point of contact
 * and ink strips carry the energy outward. Age is measured in simulation ticks,
 * so seeking to a kill and watching it from a different FPS give the same pose. */
final class Fracture {
    private static final int INK=0x110e22, IVORY=0xfff3c9, GOLD=0xff9d20;
    private Fracture() {}

    static void draw(InkMesh m,Run run,Apparition mask) {
        for(Defeat hit:run.chainMoves.defeats) {
            if(hit==null)continue;
            int age=run.ticks-hit.tick();
            if(age<0 || age>49)continue;
            float flat=run.player.dist(hit.x(),hit.z());
            float dy=hit.y()-run.player.eyeY();
            float dist=(float)sqrt(flat*flat+dy*dy);
            if(dist<.64f && age>5 || dist>49)continue;
            int accent=switch(hit.by()) {
                case KNIFE,CUT -> 0x1effe3;
                case HEAD,SHOT -> GOLD;
                case DEMON -> 0xff381d;
                default -> 0xff6528;
            };
            boolean stomp=hit.by()==bell.game.Chain.Finish.STOMP;
            float a=age/50f;
            m.push();
            m.translate(hit.x(),hit.y(),hit.z());
            m.rotateY(-(float)toDegrees(hit.yaw()));
            float sweep=1-(1-a)*(1-a);
            // Keep fragments readable when the player runs into the hit.
            // Vertical separation counts for a plunge onto a guard below.
            float fade=min(1,(1-a)*2.65f)*min(1,max(.20f,dist*.64f));
            float flash=max(0,1-age*.23f);
            for(int side=-1;side<=1;side+=2){
                m.push();
                m.translate(side*(.062f+1.68f*sweep),(.94f+side*.18f)*sweep-1.94f*a*a,
                        (.8f+side*.23f)*sweep);
                m.rotateZ(-side*(8+215*sweep));
                m.rotateX((side<0?91:-148)*a);
                m.rotateY(side*208*a);
                float size=.01f*fade;
                m.scale(size,hit.hunter()?size:size*1.1f,size);
                mask.fragment(m,side,flash);
                m.pop();
            }

            if(age<26) {
                float f=age/26f;
                m.glow(.92f);
                // Tattered pieces of the cloak follow different ballistic arcs.
                for(int i=0;i<13;i++) {
                    m.push();
                    m.rotateY(i*137.5f);
                    m.translate(0,(i%5-4)*.26f+1.14f*f-1.44f*f*f,.1f+f*(1.14f+.24f*(i%4)));
                    m.rotateZ((i%3-1)*24+f*260);
                    m.rotateX(25+i*27+f*145);
                    float size=(1-f)*fade;
                    m.scale(size,size,size);
                    m.tri(-.11f,-.45f,0,.18f,-.14f,0,-.04f,.31f,.09f,INK);
                    m.tri(-.11f,-.45f,.002f,.08f,.044f,.08f,-.04f,.31f,.09f,i%3==1?accent:0x6f1b29);
                    m.pop();
                }
                m.glow(0);
            }
            if(age<17){
                m.push();
                m.translate(0,-.04f,-.16f);
                if(stomp)m.rotateX(54);
                float offset=switch(hit.by()){
                    case KNIFE,CUT -> -32;
                    case KICK,STOMP -> 72;
                    case SHOT,HEAD -> 13;
                    default -> -9;
                };
                m.rotateZ(offset);
                float extent=min(1,dist*.30f);
                m.scale(extent,extent,extent);
                burst(m,age/17f,accent);
                m.pop();
            }
            m.pop();
        }
    }

    private static void burst(InkMesh m,float t,int accent){
        float energy=1-t;
        m.glow(1);
        for(int i=0;i<16;i++) {
            float h=(i*13%17)/17f;
            float start=.045f+t*(.6f+h*.61f);
            float end=start+energy*(i%8==0?1.79f:.32f+1.04f*h);
            float width=energy*(i%4==0?.153f:.038f+.062f*h);
            m.push();
            m.rotateZ(i*22.5f+(i%4==0?0:h*11));
            m.tri(start,-width*1.36f,.014f,start,width*1.36f,.014f,end+.12f*energy,.02f,.014f,INK);
            m.tri(start,-width,0,start,width,0,end,.02f,0,i%3==1?IVORY:accent);
            if(i%4==0)m.tri(start,-width*.61f,-.01f,start,width*.33f,-.01f,end*.91f,.02f,-.01f,IVORY);
            m.pop();
        }
        m.glow(0);
    }
}

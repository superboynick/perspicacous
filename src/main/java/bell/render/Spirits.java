package bell.render;

import bell.game.Aim;
import bell.game.Maze;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Shade;
import bell.game.Stage;

import static bell.render.InkMesh.*;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** Dynamic geometry in the mountain stages and the Well. */
final class Spirits {
    private final Apparition apparition = new Apparition();
    private InkMesh m;
    private Runner player;
    private float time;
    private Maze ground;

    void build(InkMesh mesh, Run run, float seconds) {
        m=mesh;
        player=run.player;
        time=seconds;
        Maze map=ground=run.maze;
        for(int i=0;i<run.taken.length;i++) if(!run.taken[i]) seal(map.seals.get(i),i);
        for(int i=0;i<run.spent.length;i++) if(!run.spent[i]) token(map.tokens.get(i),i);
        for(Maze.Point ring:map.rings) ring(ring);
        for(Maze.Point gate:map.gates) if(map.at(gate.col(),gate.row())=='%') gate(gate);
        portal(map.exit,run.open());
        for(Shade s:run.shades) if(s.alive()) {
            float groundY=s.fallSpeed>0?map.floorAt(s.x,s.z,0,s.y):s.y;
            float radius=s.hunter || s.warden?.69f:.49f;
            footprint(s.x,groundY,s.z,radius/(1+.22f*max(0,s.y-groundY)));
            m.push(); m.translate(s.x,0,s.z);
            m.rotateY((float)-toDegrees(s.yaw));
            apparition.draw(m,s,time);
            m.pop(); m.glow(0); m.mat(PLAIN);
            if (!s.hunter && s.windup>0 && (!s.warden || s.weapon!=null && s.weapon.ammo()>0)) {
                m.glow(.93f);
                if(s.warden)warning(s);
                else m.rod(s.x,s.eye(),s.z,s.aimX,s.aimY,s.aimZ,.012f,.017f,3,0xfe3127);
                m.glow(0);
            }
        }
        for (Shade.Bolt b:run.bolts) {
            m.glow(1);
            if(run.depth!=null)ember(b);
            else{
                m.rod(b.x,b.y,b.z,b.x-b.dx*.065f,b.y-b.dy*.065f,b.z-b.dz*.065f,.18f,.051f,7,RED);
                m.rod(b.x,b.y-.18f,b.z,b.x,b.y+.18f,b.z,.125f,.125f,6,0xffdb4d);
            }
            m.glow(0);
        }
        if(run.depth!=null) {
            Underkeep.bars(m,run);
            Fracture.draw(m,run,apparition);
            WeaponArt.items(m,run,time);
        }
        else weather(run.stage);
    }

    /** Show the guard's committed aim. Clip the sight at cover and keep
     * it out of the viewer's eye even during a head-on dash. */
    private void warning(Shade s){
        float[] tip=apparition.muzzle;
        float x=tip[0],y=tip[1],z=tip[2];
        float dx=s.aimX-x,dy=s.aimY-y,dz=s.aimZ-z;
        float range=(float)sqrt(dx*dx+dy*dy+dz*dz);
        if(range<.02f)return;
        dx/=range;dy/=range;dz/=range;
        float end=ground.cast(x,y,z,dx,dy,dz,range);
        float a=player.x-x,b=player.eyeY()-y,c=player.z-z;
        float along=max(0,min(end,a*dx+b*dy+c*dz));
        a-=along*dx;b-=along*dy;c-=along*dz;
        if(a*a+b*b+c*c<.64f)end=max(0,along-.86f);
        if(end>.02f)m.rod(x,y,z,x+dx*end,y+dy*end,z+dz*end,.017f,.009f,4,0xfe3127);
        float flash=1-min(1,s.windup/.42f);
        m.rod(x,y,z,x+dx*.13f,y+dy*.13f,z+dz*.13f,.032f+.055f*flash,.017f,6,0xffbd49);
    }

    /** The nearer end never expands into a solid cone across the screen.
     * Both this spark and its taper stay on the incoming velocity vector. */
    private void ember(Shade.Bolt b){
        float px=b.x-player.x,py=b.y-player.eyeY(),pz=b.z-player.z;
        float d=(float)sqrt(px*px+py*py+pz*pz);
        float scale=min(1,d*.245f);
        if(d<.24f)return;
        float length=min(.063f,(d-.20f)/19f);
        float r=.105f*scale;
        m.rod(b.x,b.y,b.z,b.x-b.dx*length,b.y-b.dy*length,b.z-b.dz*length,r,.008f*scale,5,RED);
        float tip=.014f*scale;
        m.rod(b.x,b.y,b.z,b.x+b.dx*tip,b.y+b.dy*tip,b.z+b.dz*tip,r,.008f*scale,6,0xffd440);
        m.rod(b.x+b.dx*tip,b.y+b.dy*tip,b.z+b.dz*tip,
                b.x+b.dx*tip*1.28f,b.y+b.dy*tip*1.28f,b.z+b.dz*tip*1.28f,
                r*.54f,.004f,5,0xfff3be);
    }

    private void face(float x,float z) { m.rotateY((float)toDegrees(atan2(player.x-x,player.z-z))); }

    private void footprint(float x,float y,float z,float r) {
        m.mat(SHADOW);
        m.push(); m.translate(x,y+.022f,z); m.rotateX(-90); m.scale(1,.78f,1);
        m.ring(0,0,0,r,r,10,0x3b2b40);
        m.pop(); m.mat(PLAIN);
    }

    private void seal(Maze.Point point,int i) {
        float t=time*2.8f+i;
        float x=point.x(),z=point.z();
        m.push();
        m.translate(x, ground.deck(point)+Aim.SEAL_Y+.13f*(float)sin(t),z);
        face(x,z);
        m.glow(.94f);
        m.ring(0,0,-.025f,.96f,.126f,24,0x052d35);
        m.ring(0,0,0,.891f,.044f,24,MINT);
        m.push();
        m.rotateZ(time*-38);
        for(int s=0;s<4;s++) {
            m.rotateZ(90);
            m.tri(-.1f,1,.02f,.1f,1,.02f,0,1.29f,.02f,CYAN);
            m.box(.25f,.99f,.01f,.058f,.132f,.04f,PAPER);
        }
        m.pop();
        m.rotateZ(45);
        m.box(0,0,.05f,1.04f,1.04f,.18f,0x092c40);
        m.box(0,0,.15f,.94f,.94f,.042f,MINT);
        m.box(0,0,.187f,.72f,.72f,.04f,0x08384a);
        m.rotateZ(-45);
        m.rotateY((float)sin(t)*32);
        m.glow(1);
        for(int k=0;k<4;k++) {
            m.tri(0,.54f,.23f,-.295f,0,.23f,0,0,.43f,k%2==0?0xddfff6:MINT);
            m.tri(0,-.54f,.23f,-.295f,0,.23f,0,0,.43f,k%2==0?MINT:0x00bcda);
            m.translate(0,0,.23f); m.rotateY(90); m.translate(0,0,-.23f);
        }
        m.glow(0);
        m.pop();
        m.push(); m.translate(x,ground.deck(point)+.043f,z); m.rotateX(90);
        m.glow(1); m.ring(0,0,0,1.29f,.046f,24,MINT);
        m.glow(0); m.pop();
    }

    private void token(Maze.Point point,int i) {
        float y=ground.deck(point)+.94f+.135f*(float)sin(time*3.4f+i);
        m.push(); m.translate(point.x(),y,point.z()); m.rotateY(time*98+i*43);
        m.glow(.88f);
        m.rod(0,-.38f,0,0,.063f,0,.01f,.21f,4,0xbf58ff);
        m.rod(0,.063f,0,0,.38f,0,.21f,.012f,4,0xf6bdff);
        m.glow(0); m.pop();
    }

    private void ring(Maze.Point point) {
        m.push(); m.translate(point.x(), ground.deck(point)+Aim.RING_Y,point.z()); face(point.x(),point.z());
        m.glow(.86f);
        m.ring(0,0,0,.74f,.24f,14,INK);
        m.ring(0,0,.02f,.682f,.11f,14,GOLD);
        m.rotateZ(time*48);
        for(int j=0;j<3;j++){
            m.rotateZ(120);
            m.box(0,.586f,.08f,.15f,.36f,.074f,PAPER);
        }
        m.glow(0); m.pop();
    }

    private void gate(Maze.Point point) {
        if(ground.terrain!=null){Underkeep.barricade(m,ground,point);return;}
        m.push(); m.translate(point.x(),ground.deck(point),point.z());
        m.mat(WOOD); m.box(0,1.4f,0,3.994f,2.8f,3.994f,0x854236);
        m.mat(PLAIN);
        for(int j=0;j<4;j++) {
            m.rotateY(90);
            for (int s=-1;s<=1;s+=2) {
                m.box(1.7f*s,1.41f,2.024f,.17f,2.78f,.09f,DARK);
                m.box(0,1.4f+s*1.23f,2.06f,3.81f,.19f,.12f,DARK);
                m.push(); m.translate(0,1.4f,2.09f); m.rotateZ(s*32);
                m.box(0,0,0,3.7f,.25f,.066f,0xee9b40); m.pop();
            }
            m.glow(.62f);
            m.ring(0,1.4f,2.167f,.51f,.113f,12,0xffecaa);
            m.glow(0);
        }
        m.pop();
    }

    private void portal(Maze.Point pt,boolean open) {
        float x=pt.x(),z=pt.z();
        float distance=player.dist(x,z);
        m.push(); m.translate(x,ground.deck(pt)+1.81f,z); face(x,z);
        m.glow(open?1:.48f);
        m.ring(0,0,0,1.74f,.125f,36,open?GOLD:0x795043);
        m.ring(0,0,.02f,1.47f,.045f,36,open?PAPER:0x8b6949);
        if(open) {
            // The light spreads outward over the last few metres. Leave
            // the centre clear so the bell remains readable at speed.
            float near=max(0,1-distance/10f);
            m.push(); m.rotateZ(time*49);
            for(int i=0;i<18;i++) {
                m.rotateZ(20);
                float length=i%3==0?.92f:.34f;
                m.tri(-.009f,1.51f,.05f,.072f,1.54f,.05f,.17f,1.98f+near*length,.04f,
                        i%3==0?IVORY:GOLD);
            }
            m.pop();
        }
        // A locked exit can be crossed on the way to a seal.
        float size=open?1:min(1,(distance-.73f)/1.36f);
        if(size>0) {
            m.scale(size,size,size);
            bell(open);
        }
        m.glow(0); m.pop();
    }

    private void bell(boolean open) {
        int gold=open?GOLD:0x9a6342;
        int light=open?0xffec8b:0xc18c5c;
        int dark=open?0xee7823:0x643736;
        m.glow(open?.94f:.45f);
        m.ring(0,.59f,0,.211f,.071f,12,light);
        m.rod(0,.39f,0,0,.49f,0,.25f,.2f,8,INK);
        m.rod(0,.29f,0,0,.42f,0,.413f,.26f,12,light);
        m.rod(0,.23f,0,0,.30f,0,.42f,.416f,12,dark);
        // Split the brass into broad ink planes. Their screen-space contrast
        // stays stable when the camera swings from the sun into deep shade.
        for(int i=0;i<12;i++) {
            double a=(i-3)*PI/6,b=a+PI/6;
            float ax=(float)sin(a),az=(float)cos(a),bx=(float)sin(b),bz=(float)cos(b);
            int face=i<2?light:i==4?dark:i==5?0x973328:gold;
            m.quad(.42f*ax,.24f,.42f*az,.42f*bx,.24f,.42f*bz,
                    .51f*bx,-.26f,.51f*bz,.51f*ax,-.26f,.51f*az,face);
        }
        m.rod(0,-.34f,0,0,-.25f,0,.59f,.512f,12,light);
        m.rod(0,-.44f,0,0,-.34f,0,.60f,.59f,12,INK);
        m.rod(0,-.475f,0,0,-.44f,0,.60f,.60f,12,gold);
        // The central crest echoes the triangle on the street banners.
        m.tri(-.166f,-.118f,.515f,.166f,-.118f,.515f,0,.148f,.451f,INK);
        m.tri(-.071f,-.061f,.515f,.071f,-.061f,.515f,0,.053f,.49f,light);
        if(open){
            m.tri(-.315f,.194f,.286f,-.263f,.194f,.345f,-.38f,-.16f,.299f,IVORY);
            m.tri(-.35f,.19f,.243f,-.332f,.19f,.265f,-.385f,.015f,.226f,IVORY);
        }
        if(open)m.rotateZ(12*(float)sin(time*7.3f));
        m.rod(0,-.655f,0,0,-.39f,0,.102f,.13f,8,dark);
        m.rod(0,-.72f,0,0,-.56f,0,.086f,.144f,8,gold);
    }

    private static float wrap(float n,float span) { return n-span*(float)floor(n/span); }
    private void weather(Stage stage) {
        boolean snow=stage==Stage.SNOW;
        boolean rising=stage==Stage.FOUNDRY;
        int count=snow?360:158;
        int leaf=Palette.of(stage).leaf();
        m.glow(rising?.94f:.35f);
        for (int i=0;i<count;i++) {
            float wind=(float)sin(time*1.45f+i);
            float x=player.x+wrap(i*12.727f+time*1.5f-player.x+wind,38)-19;
            float z=player.z+wrap(i*i*1.6625f-time*.79f-player.z,38)-19;
            float y=wrap(i*8.631f+(rising?1:-1)*time*(.84f+(i%9)*.12f),14);
            float r=(snow?.022f:.062f)*(1+i%4*.17f);
            m.tri(x-r,y,z,x+r,y+wind*r,z+r,x+wind*r,y+1.42f*r,z-r,(i&3)==0?PAPER:leaf);
        }
        m.glow(0);
    }
}

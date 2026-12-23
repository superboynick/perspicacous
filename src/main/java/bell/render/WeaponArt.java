package bell.render;

import bell.game.Armory;
import bell.game.Chain;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Weapon;

import static bell.render.InkMesh.*;
import static java.lang.Math.*;

/** Centimetre-scale pickup and enemy models. The magazine windows read the
 * same live weapon instance as the player's counter. */
final class WeaponArt {
    private static final int INK=0x101123,EMBERS=0xef3319,BRASS=0xffa633,BONE=0xffe9be,JADE=0x27ffdf;

    static void pistol(InkMesh m,Weapon weapon) {
        m.mat(METAL);
        m.rod(0,-10.8f,2.8f,0,6,0,3.72f,4.16f,7,INK);
        m.rod(0,-9.64f,2.64f,0,-7.93f,2.44f,4.24f,4.14f,7,BRASS);
        m.box(0,4.62f,-5.11f,6.94f,7.2f,21,INK);
        m.box(0,8.4f,-11.36f,7.1f,5.13f,34.83f,BONE);
        m.box(0,11.24f,-14,6.17f,1.21f,25.21f,EMBERS);
        m.box(0,8.27f,-21.56f,7.52f,6.16f,8.48f,EMBERS);
        m.rod(0,7.8f,-27,0,7.8f,-31,4.75f,4.28f,8,INK);
        m.rod(0,7.8f,-28.4f,0,7.8f,-29.5f,4.77f,4.9f,8,BRASS);
        m.rod(0,7.8f,-31,0,7.8f,-31.28f,2.9f,2.93f,8,EMBERS);
        for(int s=-1;s<=1;s+=2) {
            m.box(s*3.51f,7.34f,-8.24f,1,4.2f,15.3f,INK);
            m.rod(s*2.75f,10.66f,2.4f,s*4.75f,15.86f,.43f,1.79f,.1f,4,BRASS);
            m.glow(.98f);
            for(int i=0;i<Weapon.CAPACITY;i++)m.box(s*4.07f,7.4f,-2.42f-i*2.24f,.3f,2.85f,1.54f,
                    i<weapon.ammo()?JADE:0x50272d);
            m.glow(0);
        }
        m.mat(PLAIN);
    }

    static void items(InkMesh m, Run run,float time){
        Runner p=run.player;
        Chain chain=run.chainMoves;
        Armory pack=chain.weapons;
        for(Weapon w:pack.items) {
            boolean ground=w.place()==Weapon.Place.GROUND;
            boolean flying=w.place()==Weapon.Place.THROWN;
            if(!ground && !flying && w.place()!=Weapon.Place.FALLING)continue;
            float distance=p.dist(w.x,w.z);
            float dy=w.y-p.eyeY(),range=(float)sqrt(distance*distance+dy*dy);
            if(range<.55f)continue;
            int high=w.pistol()?0xffaf35:JADE;
            m.push();
            m.translate(w.x,w.y,w.z);
            // Join the departing object to the releasing hand over the
            // first two metres. Collision and aim stay in simulation space.
            float release=flying?max(0,1-w.age*17f):0;
            float settled=ground?min(1,(run.ticks-w.landedAt)/18f):0;
            settled=settled*settled*(3-2*settled);
            if(release>0) {
                float right=.23f*release;
                m.translate(right*(float)cos(w.facing),-.028f*release,right*(float)sin(w.facing));
            }
            if(ground){
                m.push();
                m.translate(0,-.21f,0);
                m.rotateX(-90);
                m.scale(.52f+.48f*settled,.52f+.48f*settled,1);
                m.glow(.87f);
                m.ring(0,0,0,.56f,.043f,12,high);
                m.rotateZ(time*63);
                for(int i=0;i<3;i++){
                    m.rotateZ(120);
                    m.tri(-.07f,.68f,0,.07f,.68f,0,0,.81f,0,high);
                }
                m.pop();
                float direction=(float)atan2(p.x-w.x,p.z-w.z);
                float rest=w.pistol()?11:-52;
                m.translate(0,settled*(.47f+.045f*(float)sin(4*time+w.id))-.13f*(1-settled),0);
                m.rotateY((float)toDegrees(w.facing+settled*IEEEremainder(direction-w.facing,PI*2)));
                m.rotateZ(w.spin+settled*(float)IEEEremainder(rest-w.spin,360));
                if(w.pistol()){m.translate(-.19f*settled,0,0);m.rotateY(-81-5*settled);}
            }else {
                float d=max(.2f,(float)sqrt(w.vx*w.vx+w.vy*w.vy+w.vz*w.vz));
                // An eye-level trail may never extend back through the near plane.
                float stroke=min(range-.91f,flying?min(1.83f,w.age*d):.53f);
                m.glow(1);
                if(stroke>.04f)for(int i=-1;i<=1;i++){
                    float h=i*.072f;
                    float s=(i==0?1:i<0?.78f:.55f)*stroke/d;
                    m.tri(-.034f,h,.017f,.034f,h+.025f,-.017f,-w.vx*s,-w.vy*s+h,-w.vz*s,
                            i==0?0xfff6e1:high);
                }
                m.rotateY((float)toDegrees(w.facing));
                m.rotateZ(w.spin-release*17);
                if(w.pistol())m.rotateY(-81);
            }
            m.glow(.49f+.27f*settled);
            float scale=flying?.016f-.0066f*release:.014f+.010f*settled;
            m.scale(scale,scale,scale);
            if(w.pistol())pistol(m,w);
            else {
                Moonblade.draw(m);
                if(flying)Moonblade.spin(m,min(1,w.age*8f));
            }
            m.pop();
            m.glow(0);
        }
        int age=run.ticks-chain.shotAt;
        if(age>=0 && age<6){
            float a=age/6f,b=1-a;
            float startX=chain.muzzleX*b+chain.shotX*a;
            float startY=chain.muzzleY*b+chain.shotY*a;
            float startZ=chain.muzzleZ*b+chain.shotZ*a;
            m.glow(1);
            m.rod(startX,startY,startZ,chain.shotX,chain.shotY,chain.shotZ,.013f*b,.008f,3,0xffde70);
            m.glow(0);
        }
    }
}

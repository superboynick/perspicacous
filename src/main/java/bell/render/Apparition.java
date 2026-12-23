package bell.render;

import bell.game.Shade;

/**
 * The two spirits are drawn in their own local coordinates, facing -Z.
 * Model space is in centimetres and centred on the gameplay weak point.
 * The tilt and recoil pivots stay on the eye, even during a strike.
 */
public final class Apparition {
    private static final int BLACK = 0x0c0916, DARK = 0x1d152a, INK = 0x302238;
    private static final int RUST = 0x811125, RED = 0xe71b20, HOT = 0xff3921;
    private static final int PAPER = 0xffeccc, BONE = 0xe1bea0, GOLD = 0xffb340;

    private InkMesh m;
    private Shade actor;
    final float[] muzzle=new float[3];
    private float t, charge, attack, stun, hit, gait, phase, tremor, fall, plant;
    private int black, dark, ink, rust, red, hot, paper, bone, gold;

    public void draw(InkMesh mesh, Shade s, float time) {
        m = mesh;
        actor=s;
        // The spawn-dependent offset keeps groups from moving in unison.
        t = time + .037f * s.spawnX + .153f * s.spawnZ;
        float windup=s.hunter?.32f:s.warden?.42f:.53f;
        charge = s.windup <= 0 ? 0 : .18f + .82f * clamp(1 - s.windup / windup);
        stun = clamp(s.stun / .42f);
        hit = clamp(s.flash / .115f);
        float since = (s.hunter ? 1.18f : 1.22f) - s.cooldown;
        // A hunter also has a grace cooldown at the start. It is not a strike.
        boolean waking = s.hunter && s.age < 1.5f;
        attack = waking || since < 0 || since > .27f ? 0 : (1 - since / .27f) * (1 - stun);
        phase = s.age * 13.5f;
        gait = clamp((s.age - 1.5f) * 5) * (1 - charge) * (1 - stun) * (1 - attack);
        fall=clamp(s.fallSpeed*.18f);
        plant=sin(clamp(s.landing/.16f)*(float)Math.PI);
        gait*=1-Math.max(fall,plant);
        tremor = hit * sin(t * 67);
        black = lit(BLACK);
        dark = lit(DARK);
        ink = lit(INK);
        rust = lit(RUST);
        red = lit(RED);
        hot = lit(HOT);
        paper = lit(PAPER);
        bone = lit(BONE);
        gold = lit(GOLD);

        m.push();
        m.translate(0, s.eye(), 0);
        m.scale(.01f, s.warden && !s.hunter?.011f:.01f, .01f);
        if(s.warden){
            gait=s.hunter || s.weapon==null || s.weapon.ammo()==0?gait:0;
            if(!s.hunter) {
                dark=lit(0x682332);ink=lit(0xc23127);
                rust=lit(0xef3218);red=lit(0xff4a1c);
            }
            m.glow(.31f);
        }
        if (s.hunter || s.warden) hunter(s.health);
        else sentry();
        m.pop();
        m.glow(0);
        m.mat(0);
        m = null;
    }

    private void hunter(int health) {
        float bounce = 3.3f * sin(phase * 2) * gait + 1.6f * sin(t * 4);
        float lift = bounce + 7 * charge - 5 * attack + 4 * fall - 8 * plant;
        // The hunch moves independently from the face so a head shot stays fair.
        m.push();
        m.translate(0,lift,5 * stun + 8 * charge);
        m.rotateY(8 * sin(phase) * gait);
        m.rod(0,-63,43, 0,-17,29, 13,25,7, black);
        m.rod(0,-27,32, 0,-3,26, 26,21,7, dark);
        m.rod(0,-58,42, 0,-50,39, 17.5f,16.5f,7, rust);
        m.rod(0,-53,40, 0,-49,39, 17.1f,16.8f,7, red);
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s,1,1);
            // A torn haori narrows to the red waist tie.
            m.quad(0,-19,1, 32,-11,19, 14,-50,35, 0,-53,21, dark);
            m.tri(3,-42,19, 27,-14,14, 12,-38,17, ink);
            m.tri(7,-64,28, 15,-52,32, 30,-90+lift,56, black);
            m.tri(0,-52,21, 15,-57,28, 4,-94+lift,42, dark);
            m.tri(13,-55,35, 19,-51,39, 42,-78,65, ink);
            m.tri(13,-59,34, 19,-50,40, 48,-64 + 8*sin(t*8),80, rust);
            // Steep shoulder silhouette, split into ink-brush feathers.
            m.rod(12,-8,30, 39,-10,26, 16,11,6, black);
            m.tri(17,-21,13, 25,5,31, 53,16,54, dark);
            m.tri(27,-16,21, 35,2,46, 60,5,66, ink);
            m.tri(33,-22,35, 47,-7,26, 55,8,35, black);
            m.tri(31,-7,15, 47,-19,20, 54,-2,41, dark);
            m.tri(31,-9,14, 46,-17,18, 40,-5,17, ink);
            if(actor.weapon!=null && (actor.weapon.pistol() || s==1))armed(s);
            else arm(s);
            streamer(s);
            m.pop();
        }
        m.pop();
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s,1,1);
            leg(s,lift);
            m.pop();
        }

        // High collar, visible from both the front and behind.
        m.rod(0,-25,21, 0,-14,18, 25,29,9, rust);
        m.rod(0,-17,19, 0,-11,18, 28,26,9, red);
        m.push();
        m.rotateZ(2 * sin(t * 3) + 19 * stun + 4 * tremor);
        m.rotateX(10 * stun - 8 * charge + 7 * attack);
        face(health);
        m.pop();
    }

    private void leg(int side, float lift) {
        float stride = side * sin(phase) * gait;
        float back = Math.max(0,-stride);
        float stance = 1 - gait;
        float toe = -145 + 19 * back + (side > 0 ? 15 * attack : 0);
        float knee = -101 + 9 * Math.max(0,stride) + lift * .6f + side * 4 * stance;
        float forward = 25 - 27 * stride - side * 19 * stance;
        float ankle = 42 - 39 * stride + 17 * back - side * 28 * stance;
        toe+=(side>0?10:21)*fall;
        knee+=11*fall+3*plant;
        forward-=13*fall+10*plant;
        ankle+=14*fall;
        // Plant the forward foot while the other folds under the trailing coat.
        m.rod(9,-60+lift,43, 17,knee,forward, 11,7.25f,5, dark);
        m.rod(17,knee+4,forward, 19,toe,ankle, 8.7f,4.2f,5, black);
        m.tri(10,knee+7,forward-3, 17,knee+12,forward-10, 19,toe,ankle-3, ink);
        m.rod(17,knee-5,forward+1, 18,knee-8,forward+4, 8.3f,8.25f,5, rust);
        m.rod(19,toe+3,ankle, 19,toe-3,ankle-17, 6.6f,3.2f,5, black);
        m.tri(17,toe,ankle-15, 22,toe-4,ankle-11, 18,toe-6,ankle-25, bone);
    }

    private void armed(int side) {
        boolean gun=actor.weapon.pistol();
        float x=gun?side*11:49;
        float y=gun?-35+21*charge+9*attack-22*stun:-48+23*charge;
        float z=gun?-35-21*charge+10*attack:-18-24*attack;
        float elbow=gun?31:51;
        m.rod(33,-10,26,elbow,-42,4,12,9,6,dark);
        m.rod(elbow,-42,4,x,y,z,10,8,7,ink);
        m.rod(elbow,-41,5,elbow,-40,-3,12,12,6,red);
        m.rod(x,y,z+4,x,y,z-8,9,8,7,black);
        if(side<0)return;
        m.push();
        m.translate(x,y+3,z-6);
        m.rotateX(-17+22*charge+19*attack);
        if(gun){
            m.scale(1.53f,1.34f,1.35f);
            WeaponArt.pistol(m,actor.weapon);
            m.point(0,7.8f,-31.3f,muzzle,0);
        }else{
            m.rotateZ(21);
            m.rotateX(-24);
            m.scale(1.6f,1.55f,1.52f);
            Moonblade.draw(m);
        }
        m.pop();
    }

    private void arm(int side) {
        float swing = side * sin(phase) * gait;
        m.push();
        m.translate(34,-10,27);
        m.rotateX(7 - 17 * swing + 25 * charge + 57 * attack - 12 * stun);
        m.rotateZ(29 + charge * 19 - attack * 28 + 11 * stun);
        m.rod(0,0,0, 0,-46,0, 11.5f,6.9f,6, black);
        m.tri(-8,-6,-8, 5,-5,-13, 3,-40,-7, ink);
        m.tri(7,-17,0, 10,3,-4, 15,-38,7, dark);
        m.rod(0,-29,0, 0,-32,0, 9.4f,9.3f,5, rust);
        m.translate(0,-44,0);
        m.rotateZ(-27 - 9 * charge - 11 * attack);
        m.rotateX(32 + 53 * charge + 6 * attack - 19 * stun);
        m.rod(0,1,0, 0,-15,0, 9,12,6, ink);
        m.rod(0,-14,0, 0,-47,0, 12,5.8f,6, dark);
        m.tri(4,-28,-9, 11,-13,0, 19,4,9, black);
        m.tri(11,-13,0, 13,-12,4, 19,4,9, black);
        m.tri(-2,-35,-9, 12,-14,1, 14,-1,1, black);
        m.tri(3,-22,-10, 8,-11,-9, 1,-37,-7, rust);
        m.rod(0,-39,0, 0,-43,0, 8.2f,7.9f,5, red);
        m.rod(0,-42,0, 0,-45,0, 7.9f,7.5f,5, black);
        m.translate(0,-46,0);
        m.rotateX(-14 + 33 * charge + 7 * attack);
        m.rotateY(11 + 25 * side * attack);
        m.rod(0,1,0, 0,-13,0, 6.9f,9.8f,5, black);
        m.glow(.44f + .56f * Math.max(charge,attack));
        m.tri(-5,-3,0, -9,-11,-4, -18,-9,-9, red);
        m.tri(-17,-8,-8, -12,-11,-7, -16,-21,-13, hot);
        for (int i = -1; i <= 1; i++) {
            m.push();
            m.translate(i * 6,-11,0);
            m.rotateZ(i * (11 + 17 * charge + 6 * stun));
            m.rotateX(3 + 6 * i + 19 * charge);
            // Long hooked fingers edged in red lacquer.
            float tip = -28 + i * 4;
            m.quad(-3.1f,1,-3, 3.1f,1,-3, 2.1f,-13,-8, -2.1f,-13,-8, rust);
            m.tri(-3.1f,1,-3, 0,0,3, -2.1f,-13,-8, red);
            m.tri(3.1f,1,-3, 0,0,3, 2.1f,-13,-8, red);
            m.tri(-2.1f,-13,-8, 2.1f,-13,-8, 0,tip,-4, hot);
            m.quad(-2.1f,-13,-8, 0,0,3, 2.1f,-13,-8, 0,tip,-4, red);
            m.pop();
        }
        m.glow(0);
        m.pop();
    }

    private void streamer(int s) {
        // Brush tails lag the upper body. The red one is tied behind the collar.
        float wave = sin(8*t + s*2.1f);
        float curl = sin(8*t + s*2.1f - 1.4f);
        float end = 79 + 9 * curl;
        m.quad(8,-10,27, 23,-20,29, 56,-4+8*wave,73, 42,12+8*wave,70, s==1 ? red : black);
        m.tri(42,12+8*wave,70, 56,-4+8*wave,73, end,23+14*curl,109, s==1 ? rust : dark);
        m.tri(47,6+8*wave,71, 56,-4+8*wave,73, end-7,2+14*curl,116, s==1 ? red : black);
        m.tri(20,-22,20, 14,-6,12, end-6,-30 + 9*wave,80, black);
        m.tri(16,-37,41, 35,-25,40, 60+6*wave,-53+8*curl,91, dark);
    }

    private void face(int health) {
        m.rod(0,-22,12, 0,17,16, 14,21,7, black);
        m.rod(0,16,16, 0,28,13, 21,6,7, dark);
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s,1,1);
            halfMask(health,s);
            m.pop();
        }
        m.tri(0,29,1, -2.2f,16,-4, 2.2f,16,-4, red);
        m.tri(0,7,-9, -2.2f,16,-4, 2.2f,16,-4, rust);
        m.quad(-1,7,-8, 1,7,-8, 2,-13,-15, -2,-13,-15, bone);
    }

    /** The same ceramic shell is used by a live guardian and by the two
     * halves spun off its centre seam after a finishing strike. */
    void fragment(InkMesh mesh,int side,float flash) {
        m=mesh;
        charge=0;
        hit=flash;
        black=lit(BLACK);dark=lit(DARK);rust=lit(RUST);red=lit(RED);
        hot=lit(HOT);paper=lit(PAPER);bone=lit(BONE);
        m.push();
        m.scale(side,1,1);
        m.glow(.65f);
        halfMask(1,side);
        m.pop();
        m.glow(0);
        m=null;
    }

    private void halfMask(int health,int s) {
        // Tapered ivory horns with dark ferrules and a split outer fork.
        m.rod(14,17,13, 27,44,22, 10.9f,7.6f,6, bone);
        m.rod(26,41,21, 39,78,18, 8.4f,4.4f,6, paper);
        m.rod(38,74,19, 30,115,-8, 5.2f,0,6, paper);
        m.rod(31,55,20, 52,82,26, 5.6f,0,5, bone);
        m.rod(17,22,15, 22,32,19, 11.5f,10.2f,6, black);
        m.rod(21,30,18, 23,34,19, 10.8f,10.4f,6, red);
        m.tri(23,36,8, 34,67,13, 35,57,9, rust);
        // The brow and jaw contour a dark negative-space socket.
        m.tri(0,32,5, 21,19,11, 0,5,-7, paper);
        m.tri(0,32,5, 6,27,30, 21,19,11, bone);
        m.quad(0,5,-7, 21,19,11, 25,12,6, 3,-1,-5, paper);
        m.tri(3,7,-6, 26,24,6, 12,8,-1, bone);
        m.quad(0,4,-6, 23,12,5, 17,-14,3, 0,-16,-4, black);
        m.tri(19,10,3, 27,21,20, 19,-20,14, dark);
        m.glow(1);
        m.quad(2,-1,-7, 21,9,1, 16,-1,-2.7f, 7,-4,-6, red);
        m.tri(3,-1,-7.3f, 19,6,-1.7f, 12,-2,-5.6f, hot);
        m.tri(9,1,-6.9f, 15,3,-5, 11,-1.7f,-6, charge>0 ? PAPER : GOLD);
        if (charge > 0) {
            m.tri(7,0,-7, 18,5,-4, 36+24*charge,7+charge*3,-9, hot);
            m.tri(7,0,-7.5f, 18,4,-6, 32+16*charge,6,-10, GOLD);
        }
        m.glow(0);
        m.tri(3,-10,-9, 25,1,7, 14,-27,-1, bone);
        m.tri(3,-8,-8, 25,1,7, 9,-15,-6, paper);
        m.tri(8,-14,-7, 15,-18,-3, 5,-35,-12, paper);
        m.tri(3,-10,-9, 15,-18,-3, 5,-35,-12, bone);
        m.tri(0,-25,-16, 5,-11,-9, 0,-14,2, bone);
        m.tri(1,6,-7, 5,-11,-9, 0,-25,-16, paper);
        m.tri(7,-12,-7, 19,-5,0, 13,-12,-5, rust);
        m.tri(2,5,-8, 12,14,-1, 6,13,-4, red);
        if (health < 3 && (s==1 || health==1)) {
            m.tri(5,22,-2, 14,13,-1, 8,16,-5, black);
            m.tri(8,16,-5, 14,13,-1, 7,9,-6, black);
        }
    }

    private void sentry() {
        m.push();
        m.rotateZ(3 * sin(t * 2) + 7 * tremor);
        // The paper shell stretches on the intake, then snaps back around the eye.
        m.push();
        m.translate(0,0,26 + 7 * attack);
        float width = 1 + .065f * charge - .08f * attack;
        m.scale(width, 1 - .09f * charge + .16f * attack, width);
        m.glow(.29f + .43f * charge);
        m.rod(0,-38,0, 0,-20,0, 18,30,10, red);
        m.rod(0,-20,0, 0,17,0, 30,30,10, hot);
        m.rod(0,17,0, 0,35,0, 30,18,10, red);
        m.glow(0);
        for (int i = -1; i <= 1; i += 2) {
            float y = i < 0 ? -38 : 35;
            m.rod(0,y,0, 0,y+5*i,0, 20,20,10, black);
            m.rod(0,y+3*i,0, 0,y+4*i,0, 20.6f,20.6f,10, gold);
            for (int k = 0; k < 3; k++) {
                float r = 30 - k*3.6f;
                float b = (i<0 ? -20 : 17) + i * k * 5.4f;
                m.rod(0,b,0, 0,b+i*1.22f,0, r+.43f,r-.38f,10, rust);
            }
        }
        for (int i = 0; i < 10; i++) {
            m.rotateY(36);
            m.quad(18,-38,-1.58f, 18,-38,1.58f, 30.76f,-20,1, 30.76f,-20,-1, black);
            m.quad(30.76f,-20,-1, 30.76f,-20,1, 30.76f,17,1, 30.76f,17,-1, rust);
            m.quad(30.76f,17,-1, 30.76f,17,1, 18,35,1.58f, 18,35,-1.58f, black);
        }
        // Crown and swaying double tassel.
        m.rod(0,39,0, 0,52,0, 11,4,6, dark);
        m.rod(0,51,0, 0,56,0, 5,0,6, gold);
        m.rod(0,-42,0, 0,-50,0, 9,5,7, ink);
        m.rod(0,-48,0, 0,-54,0, 6,5.4f,7, gold);
        float sw = 9 * sin(4*t);
        m.tri(-4,-52,0, 3,-52,1, -7+sw,-82,1, rust);
        m.tri(-2,-52,-1, 5,-52,-1, 5+sw,-74,-3, red);
        m.pop();

        // A black cutout surrounds the bright iris, kept at the exact aim point.
        for (int i = -1; i <= 1; i += 2) {
            m.push();
            m.scale(i,1,1);
            m.quad(0,19,-10, 35,16,-5, 23,14,24, 0,15,8, dark);
            m.quad(35,16,-5, 34,3,-5, 28,-4,24, 23,14,24, black);
            m.quad(34,3,-5, 18,-13,-9, 16,-17,16, 28,-4,24, dark);
            m.quad(18,-13,-9, 0,-20,-11, 0,-22,13, 16,-17,16, black);
            m.tri(0,19,-10, 22,12,-8, 35,24,7, dark);
            m.quad(0,19,-10, 34,3,-5, 18,-13,-9, 0,-20,-11, black);
            m.tri(0,17,-11, 35,16,-4, 29,0,-8, black);
            m.tri(1,18,-11, 35,16,-5, 23,14,-9, bone);
            m.tri(2,-23,-9, 26,-9,-8, 20,-19,-6, bone);
            m.tri(18,-17,-9, 23,-11,-7, 12,-29,-5, paper);
            m.tri(2,-23,-9, 26,-9,-8, 10,-16,6, black);
            m.tri(12,-29,-5, 23,-11,-7, 13,-15,4, bone);
            m.glow(.87f);
            m.quad(0,12,-13, 26,3,-9, 13,-7,-12, 0,-12,-14, gold);
            m.tri(0,9,-14, 19,3,-11, 0,-9,-15, paper);
            m.glow(0);
            m.pop();
        }
        m.rod(0,0,-13, 0,0,-16, 12.9f,11.6f,12, black);
        m.glow(1);
        m.rod(0,0,-16, 0,0,-17.5f, 9.4f,8.84f,12, hot);
        m.quad(0,8,-18, 4.2f,0,-18, 0,-8,-18, -4.2f,0,-18, black);
        m.tri(-4,5,-18.2f, -1,2,-18.2f, -6,1,-18.2f, PAPER);
        if (charge > 0) {
            float r = 2 + 11 * charge;
            m.rod(0,0,-18.7f, 0,0,-19.3f, r,r*.97f,12, GOLD);
            m.rod(0,0,-19.6f, 0,0,-20.4f, r*.76f,r*.54f,10, PAPER);
            float flare = 35 + 27 * charge;
            m.quad(0,3,-21, flare,0,-21, 0,-3,-21, -flare,0,-21, PAPER);
            m.quad(0,28*charge,-21, 1.6f,0,-21, 0,-28*charge,-21, -1.6f,0,-21, GOLD);
        }
        m.glow(0);
        m.pop();

        // Three orbiting lacquer fragments pivot inward when their shot is ready.
        m.push();
        m.translate(0,0,8);
        m.rotateZ(t * 61 + 30 * charge + 57 * attack);
        for (int i = 0; i < 3; i++) {
            m.rotateZ(120);
            m.push();
            float wobble = sin(t*3 + i*2.09f);
            m.translate(59 + 3*wobble + 6*attack - 5*charge, 0, 12*wobble - 18*charge);
            m.rotateZ(12 - 16*charge + 26*attack);
            m.rotateY(22*wobble);
            m.tri(-9,6,0, 7,20,0, 1,-24,1, dark);
            m.tri(7,20,0, 11,-8,3, 1,-24,1, black);
            m.tri(-6,4,-1, 4,14,-1, 0,-15,-1, bone);
            m.tri(-6,4,-1.4f, 2,10,-1.4f, 0,-9,-1.4f, paper);
            m.tri(6,7,-1, 9,-7,-1, 2,-18,-1, rust);
            m.glow(.76f + .24f * charge);
            m.tri(-12 - 4*charge,5,-3, 2,8,-3, -.5f,-4,-3, hot);
            m.tri(3,-26,1, 8,-19,1, 1,-33,1, red);
            m.glow(0);
            m.pop();
        }
        m.pop();
    }

    private int lit(int rgb) {
        if (hit <= 0) return rgb;
        float f = 1 - hit * .94f;
        int r = (int)((rgb >> 16)*f + 255*(1-f));
        int g = (int)((rgb >> 8 & 255)*f + 234*(1-f));
        int b = (int)((rgb & 255)*f + 202*(1-f));
        return r << 16 | g << 8 | b;
    }

    private static float sin(float x) { return (float)Math.sin(x); }
    private static float clamp(float x) { return Math.max(0,Math.min(1,x)); }
}

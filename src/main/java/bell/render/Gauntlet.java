package bell.render;

import bell.game.Chain;
import bell.game.Run;

import static java.lang.Math.max;
import static java.lang.Math.min;

/**
 * The courier's bell caster. Camera space looks down -Z. After placement, all the
 * parts use centimetres, with the origin at the breech and the barrel down -Z.
 * The mask, hands, moving rails and pendant are actual geometry, built without
 * per-frame collections. No simulation state is owned by the view model.
 */
public final class Gauntlet {
    private static final int INK = 0x15111d, BLACK = 0x221e29, IRON = 0x393746;
    private static final int SLEEVE = 0x373c59, CLOTH = 0x21243a, FOLD = 0x555d79;
    private static final int VERMILION = 0xe5361b, RED = 0xa51e16, OXBLOOD = 0x571721;
    private static final int BRASS = 0xdf8937, GOLD = 0xffbd50, SUN = 0xffe096;
    private static final int IVORY = 0xffe7bc, BONE = 0xebc493, CORD = 0xc88754;
    private static final int TEAL = 0x31ffeb, WHITE = 0xe2fffe;

    private InkMesh m;
    private final BladeStroke bladeStroke=new BladeStroke();
    private final float[] sleeve=new float[3];
    private float time, stride, run, slide, kick, demon, rush, sway;
    private int mask, edge, trim, shell, light, core, skin, rounds;

    public void draw(InkMesh mesh, float time, float stride, float run, float slide,
                     float kick, float tether, float demon, float swayX, float swayY, float speed,
                     Run attempt, float motion) {
        this.m = mesh;
        this.time = time;
        this.stride = stride;
        this.run = run;
        this.slide = slide;
        this.kick = kick;
        this.demon = demon;
        rush = Math.max(0, Math.min(1, (speed - 10) * .075f));
        sway = swayX;
        mask = mix(IVORY, 0x3b2030, demon);
        edge = mix(BONE, 0x231626, demon);
        trim = mix(BRASS, 0xffad33, demon);
        shell = mix(VERMILION, 0x810f22, demon);
        light = mix(TEAL, 0xff4c17, demon);
        core = mix(WHITE, 0xffef8a, demon);
        skin = mix(0xf5aa75, 0x913127, demon);

        Chain chain=attempt.chainMoves;
        rounds=chain!=null && chain.weapons.pistol()?chain.weapons.hand().ammo():-1;
        if(rounds==0){
            light=0x96272b;
            core=0xfc4d29;
        }
        if(chain!=null)rush*=motion;
        float swing=0, boot=0, up=0, catchBeat=0;
        if(chain!=null) {
            catchBeat=max(0,1-(attempt.ticks-chain.weapons.pickedAt)/17f);
            int release=attempt.ticks-chain.weapons.thrownAt;
            if(chain.weapons.empty() && chain.weapons.thrownAt>=chain.swingAt)
                swing=arc(release+3,6,23);
            if(chain.kickTarget && attempt.player.pull>0) {
                float left=attempt.player.dist(attempt.player.pullX,attempt.player.pullZ);
                boot=max(0,1-left/10);
            }
            boot=max(boot,min(1,chain.kick*1.4f/Chain.KICK));
            up=arc(.24f-chain.spring+.044f,.062f,.276f);
            if(chain.spring==0)up=0;
        }
        float step = sin(stride) * run;
        float bob = sin(2 * stride - .6f) * run;
        float lift = kick * (2 - kick);
        float punch=0,cutAge=BladeStroke.REST,bash=0;
        boolean left=false;
        if(chain!=null) {
            float age=attempt.ticks-chain.swingAt;
            left=chain.swing==Chain.Swing.LEFT;
            punch=arc(age+3,6,23);
            if(chain.swing==Chain.Swing.BASH)bash=punch;
            if((chain.swing==Chain.Swing.SLASH || chain.swing==Chain.Swing.BACKHAND)
                    && chain.swingAt>=chain.weapons.pickedAt)cutAge=age;
            if(chain.swing!=Chain.Swing.LEFT && chain.swing!=Chain.Swing.RIGHT)punch=0;
            // Keep the contact pose for a few ticks when a punch frees a
            // weapon. A follow-up shot or throw takes priority immediately.
            boolean striking=punch>0 && age<8 && chain.swingAt<=chain.weapons.pickedAt
                    && chain.shotAt<chain.swingAt && chain.weapons.thrownAt<chain.swingAt;
            if(!chain.weapons.pistol() || striking){
                boolean knife=chain.weapons.blade() && !striking;
                if(striking)catchBeat=0;
                fist(1,knife,left?0:punch,cutAge,chain.swing==Chain.Swing.BACKHAND,
                        step,bob,boot,up,swing,swayY,catchBeat,motion);
                if(tether<.75f)fist(-1,false,left?punch:0,0,false,
                        -step,bob,boot,up,0,swayY,0,motion);
                if(tether>.001f)leftHand(tether);
                if(boot>.005f || up>.005f)kickBoot(max(boot,up*.76f),up);
                this.m=null;
                return;
            }
        }
        m.push();
        glow(0);
        float drawBack=motion*(.075f*boot+.045f*swing+.024f*up);
        if(rounds==0){
            float age=attempt.ticks-chain.dryAt;
            float click=motion*max(0,1-age/11)*sin(age*.6f);
            m.translate(0,-.012f-.004f*click,.008f);
            m.rotateZ(-5+2.6f*click);
            m.rotateX(-3+2.2f*click);
        }
        if(chain!=null){
            m.translate(-.158f*bash,-.129f*catchBeat+.069f*bash,-.23f*bash);
            m.rotateZ(9*catchBeat-19*bash);
            m.rotateX(-17*catchBeat+8*bash);
        }
        m.translate(.240f + .008f * step + .007f * swayX - .018f * slide + drawBack,
                    -.135f + .006f * bob + .002f * sin(2.8f * time) + .006f * swayY
                        - .020f * slide - .009f * rush + .006f * lift - drawBack,
                    -.439f + .016f * lift + .008f * step + .007f * rush);
        m.rotateY(7 + 1.6f * swayX + 1.2f * step + .6f * lift - 1.1f * slide);
        m.rotateX(1.6f + 6.8f * lift + 1.8f * swayY - 1.8f * rush);
        m.rotateZ(8 + 1.8f * step + 3 * swayX + 25 * slide + 3.5f * lift);
        m.scale(.01f, .01f, .01f);
        grip();
        barrel();
        receiver();
        foxMask();
        if (demon > .01f) talons();
        charm();
        if (kick > .58f) flash();
        m.pop();

        if (tether>.001f || demon>.001f)leftHand(tether);
        if (boot>.005f || up>.005f) kickBoot(max(boot,up*.76f),up);
        this.m = null;
    }

    /** The frame is rigid in the hand. The ivory rail and its claws travel back. */
    private void barrel() {
        // The cut corners carry thin, uninterrupted lines toward the front sight.
        oct(0, -.35f, -32, -1, 4.25f, 3.65f, 1.25f, INK);
        oct(0, 0, -34.4f, -32, 4.5f, 4.2f, 1.4f, BLACK);
        oct(0, 0, -34, -33.35f, 4.65f, 4.35f, 1.45f, trim);
        glow(1);
        oct(0, 0, -32.8f, -32.4f, 4.6f, 4.3f, 1.45f, light);
        glow(0);
        // Short underslung resonance chamber, visible below the side plates.
        m.rod(0, -3.8f, -31, 0, -3.8f, -12, 2.1f, 2.5f, 8, IRON);
        for (int i = 0; i < 3; i++) {
            float z = -28 + 1.25f * i;
            m.rod(0, -3.8f, z, 0, -3.8f, z + .68f, 2.44f, 2.44f, 8, i == 1 ? trim : INK);
        }

        m.push();
        m.translate(0, 0, 3.7f * (rounds==0?1:kick*kick));
        oct(0, 0, -31.65f, -12.5f, 4.5f, 4, 1.2f, IRON);
        oct(0, 0, -31.3f, -29.2f, 4.8f, 4.45f, 1.4f, shell);
        oct(0, 0, -29.2f, -28.7f, 4.85f, 4.45f, 1.4f, GOLD);
        // Top shrine rail, tapering toward the muzzle.
        m.box(0, 4.2f, -21, 6.1f, .54f, 15.6f, mask);
        m.box(0, 4.57f, -21, 3.65f, .4f, 15.6f, INK);
        m.box(0, 4.8f, -21.4f, 2.52f, .22f, 13.6f, mix(0x12515c, OXBLOOD, demon));
        glow(1);
        m.box(0, 4.98f, -21.8f, .76f, .19f, 13, light);
        m.box(0, 5.09f, -22.2f, .22f, .06f, 11.8f, core);
        glow(0);
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s, 1, 1);
            // Twin blades around the luminous rail and a notched front sight.
            m.box(2.15f, 4.68f, -21.15f, .48f, .55f, 14.75f, trim);
            m.box(1.72f, 4.95f, -29.6f, 1.12f, 1.72f, 2.5f, BLACK);
            m.box(1.72f, 5.92f, -29.6f, 1.1f, .28f, 2.51f, GOLD);
            // Cream and red cheek panels are stepped so the vent core remains visible.
            m.quad(4.65f, 2.75f,-28.6f, 4.65f, 2.75f,-14.2f,
                   4.65f, 1.25f,-15.7f, 4.65f, 1.25f,-27.5f, mask);
            m.quad(4.51f, 2.81f,-28.6f, 3.31f, 4.1f,-28.6f,
                   3.31f, 4.1f,-14.2f, 4.51f, 2.81f,-14.2f, mask);
            m.box(4.58f, -.4f, -21.65f, .26f, 2.75f, 13.4f, INK);
            glow(1);
            m.box(4.74f, -.2f, -21.65f, .18f, 1.22f, 11.7f, light);
            glow(0);
            m.box(4.45f, -2.32f, -21.4f, .33f, 1.2f, 14.6f, shell);
            // Five angled vent fins with a single brass edge on the leading fin.
            for (int i = 0; i < 5; i++) {
                m.push();
                m.translate(4.82f, -.14f, -26.7f + i * 2.7f);
                m.rotateX(-27);
                m.box(0, 0, 0, .5f, 3.86f, 1.14f, i == 0 ? trim : shell);
                m.pop();
            }
            // Forward-pointing talon. Its wrapped base anchors into the shoulder.
            float y = 1.7f + 2 * demon;
            m.rod(4.5f, .72f, -30.3f, 5.18f, y, -33.95f, 1.35f, .96f, 5, edge);
            m.rod(5.18f, y, -33.95f, 4.8f, y + .28f, -37.6f - 4 * demon, .96f, .025f, 5, mask);
            m.pop();
        }
        m.pop();
    }

    private void receiver() {
        // A prayer wheel spins in its cradle with every discharge.
        m.push();
        m.translate(0, -.25f, -10.4f);
        m.rotateZ(kick * kick * 45);
        m.rod(0, 0, -4.3f, 0, 0, 4.5f, 5.85f, 5.85f, 8, BLACK);
        for (int i = 0; i < 8; i++) {
            m.rotateZ(45);
            m.box(0, 5.42f, 0, 3.94f, .52f, 7.6f, IRON);
            m.box(0, 5.71f, 0, 3.27f, .16f, 6.25f, INK);
            glow(.95f);
            m.box(0, 5.84f, 0, .61f, .15f, 5.98f, light);
            m.quad(0,5.97f,-1.99f, 1.06f,5.97f,0, 0,5.97f,1.99f, -1.06f,5.97f,0, core);
            glow(0);
        }
        m.pop();
        oct(0, -.25f, -15.9f, -14.1f, 5.9f, 5.85f, 3.25f, INK);
        oct(0, -.25f, -15.65f, -14.6f, 6.07f, 6.04f, 3.25f, trim);
        oct(0, -.25f, -6.75f, -6, 6.17f, 5.98f, 3.25f, trim);
        oct(0, 0, -6.15f, 3, 5.13f, 5.12f, 1.73f, BLACK);
        oct(0, 0, -5.65f, -.18f, 5.47f, 5.33f, 1.75f, shell);
        oct(0, 0, -1.18f, -.73f, 5.55f, 5.46f, 1.8f, GOLD);
        // A black-and-gold enamel lozenge runs across the housing.
        m.quad(-3.6f,5.36f,-3, 0,5.36f,-4.96f, 3.6f,5.36f,-3, 0,5.36f,-1.39f, OXBLOOD);
        m.quad(-2.65f,5.4f,-3, 0,5.4f,-4.4f, 2.65f,5.4f,-3, 0,5.4f,-1.85f, GOLD);
        m.quad(-1.4f,5.44f,-3, 0,5.44f,-3.89f, 1.4f,5.44f,-3, 0,5.44f,-2.32f, RED);
        // The winding pin and gold retaining bolt on the thumb side.
        m.rod(-5.31f, -.27f, -3,-5.74f, -.27f,-3, 1.91f, 1.91f, 8, INK);
        m.rod(-5.72f, -.27f, -3,-5.92f, -.27f,-3, 1.44f, 1.31f, 8, trim);
        m.rod(-5.91f, -.27f, -3,-6.08f, -.27f,-3, .76f, .76f, 6, BLACK);
        m.rod(-6, -.27f, -3,-6.11f, -.27f,-3, .4f, .4f, 6, GOLD);
    }

    /** Paired inlays consume the six rounds from the outer cheeks in. */
    private void magazine(int side){
        for(int i=0;i<3;i++){
            float x=2.02f+i*1.02f,y=-2.35f+i*.39f,z=5.09f-x*.625f;
            boolean live=2*i+(side<0?0:1)<rounds;
            m.quad(x-.46f,y-.64f,z+.28f,x+.22f,y-.43f,z-.12f,
                    x+.46f,y+.68f,z-.26f,x-.22f,y+.5f,z+.16f,INK);
            if(!live)continue;
            glow(1);
            m.quad(x-.31f,y-.44f,z+.25f,x+.094f,y-.30f,z+.02f,
                    x+.31f,y+.49f,z-.13f,x-.094f,y+.36f,z+.14f,rounds<3?SUN:light);
            glow(0);
        }
    }

    /** Mirrored porcelain planes around an angular eye and a raised muzzle. */
    private void foxMask() {
        m.push();
        m.translate(0, .18f, 2.66f);
        // Point the mask toward the eye even though the caster itself points forward.
        m.rotateY(-12);
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s, 1, 1);
            // Main planes project forward from the sides to the nose.
            m.tri(0, 5.36f, 1.92f, 5.18f, 4.59f, 0, 0, 1.84f, 3.83f, mask);
            m.quad(0,5.36f,1.92f, 0,5.33f,-3.1f, 4.12f,4.92f,-2.47f, 5.18f,4.59f,0, edge);
            m.tri(0, 1.84f, 3.83f, 5.18f, 4.59f, 0, 5.21f, 1.98f, .68f, mask);
            // Broad socket under the brow. The eye itself is a sharp stroke.
            m.quad(0,1.84f,3.83f, 5.21f,1.98f,.68f, 4.36f,-1.81f,.88f, 0,-2.25f,3.94f, INK);
            m.quad(.36f,.52f,3.96f, 4.94f,2.28f,1.11f, 3.67f,.3f,1.85f, .78f,-.98f,3.72f, 0x222333);
            glow(1);
            m.quad(.96f,-.45f,3.87f, 2.79f,.83f,2.87f, 4.44f,1.68f,1.69f, 3.16f,.08f,2.6f, light);
            m.tri(1.75f,-.13f,3.66f, 3.18f,.67f,2.63f, 2.72f,.12f,2.99f, core);
            glow(0);
            m.quad(0,1.84f,4.02f, 5.18f,3.5f,.61f, 4.18f,2.32f,1.64f, .45f,.29f,4.2f, mask);
            m.tri(.41f,1.18f,4.23f, 4.86f,3.41f,1.1f, 3.9f,2.57f,1.99f, shell);
            m.tri(2.04f,2.14f,3.17f, 4.58f,3.93f,1.24f, 3.06f,3.38f,2.48f, shell);
            // Cheek cuts and enamel marks.
            m.quad(.68f,-1.31f,4.05f, 4.98f,.02f,1.24f, 4.28f,-2.91f,1.39f, 1.06f,-4.34f,3.45f, edge);
            m.tri(.64f,-1.09f,4.1f, 4.98f,.29f,1.25f, 1.95f,-2.17f,3.4f, mask);
            m.tri(1.42f,-2.69f,3.7f, 4.84f,-.84f,1.72f, 4.21f,-2.4f,1.72f, shell);
            if(rounds>=0)magazine(s);
            m.tri(0,1.9f,4.29f, 1.04f,-3.5f,4.09f, 0,-5.32f,4.28f, mask);
            m.tri(0,1.9f,4.29f, .89f,-.89f,3.97f, 1.04f,-3.5f,4.09f, edge);
            m.tri(0,1.9f,4.29f, .23f,4.98f,2.94f, 1.25f,4.06f,2.97f, trim);
            m.tri(0,-3.73f,4.53f, 1.04f,-3.49f,4.38f, 0,-4.69f,4.62f, INK);
            // The two horns swing apart as the demon form takes over.
            float dx = demon * 1.7f, dy = demon * 2.7f;
            m.rod(3.77f,3.5f,.24f, 4.6f,5.6f,.63f, 1.61f,1.34f,6, INK);
            m.rod(4.29f,4.78f,.48f, 4.6f,5.56f,.67f, 1.52f,1.51f,6, trim);
            m.rod(4.6f,5.39f,.63f, 5.68f+dx,7.9f+dy,.41f, 1.4f,.72f,6, BLACK);
            m.rod(5.42f+dx,7.29f+dy,.47f, 5.48f+dx,8.85f+dy*1.3f,.08f, .87f,.51f,6, INK);
            glow(.87f*demon);
            m.rod(5.51f+dx,8.71f+dy*1.3f,.14f, 4.95f+dx,10.34f+dy*1.6f,-1.17f, .59f,.01f,6, mix(INK,SUN,demon));
            glow(0);
            m.tri(3.71f,5.63f,1.82f, 5.24f+dx,7.72f+dy,1.37f, 4.43f,5.7f,2.03f,
                  mix(IRON, GOLD, demon));
            m.pop();
        }
        // Forehead inlay.
        m.quad(0,5.65f,2.64f, 1.23f,4.11f,3.29f, 0,2.25f,4.53f, -1.23f,4.11f,3.29f, INK);
        glow(.95f);
        m.quad(0,5.22f,2.98f, .68f,4.12f,3.53f, 0,3.01f,4.23f, -.68f,4.12f,3.53f, light);
        glow(0);
        m.pop();
    }

    /** In demon form, three lacquered claws unfold on either side of the wheel. */
    private void talons() {
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.scale(s, 1, 1);
            m.translate(3.95f, .18f, -4.82f);
            m.scale(demon, demon, demon);
            for (int i = 0; i < 3; i++) {
                m.push();
                m.translate(.25f, 3.2f - i * 2.2f, -i * 3.9f);
                m.rotateY(-14 + 2 * i);
                m.rotateX(23 - 18 * i + 3 * sin(time * 8 + i) + 9 * kick);
                // One joint, edged in gold, sweeps into the hooked tip.
                m.rod(0,0,0, 2.87f,1.59f,-3.4f, 1.4f,1.19f,6, BLACK);
                m.rod(2.37f,1.34f,-2.83f, 2.91f,1.63f,-3.45f, 1.35f,1.27f,6, GOLD);
                m.rod(2.83f,1.57f,-3.33f, 3.65f,1.84f,-7.42f, 1.2f,.86f,5, RED);
                m.rod(3.63f,1.83f,-7.22f, 1.36f,1.27f,-13.1f, .91f,.015f,5, trim);
                glow(.83f);
                m.tri(3.81f,2.46f,-3.22f, 4.46f,2.46f,-7.41f, 2.02f,1.46f,-12.52f, core);
                glow(0);
                m.pop();
            }
            m.pop();
        }
    }

    private void grip() {
        m.rod(0,-3,-3, 1,-15,.65f, 3.48f,3.02f,7, BLACK);
        m.rod(0,-6,-2, .92f,-13,.41f, 3.43f,3.36f,7, OXBLOOD);
        // Knuckles, curled finger pads and thumb of the right hand.
        m.rod(1,-9.9f,-2.6f, .4f,-8.85f,4.5f, 4.31f,4.74f,8, CLOTH);
        for (int i = 0; i < 4; i++) {
            float y = -6.16f - i * 1.86f, z = -4.06f + i * .36f;
            float x = -3.06f + i * .21f;
            m.rod(2,y,z+.34f, x+.7f,y,z-1.19f, 1.28f,1.15f,6, BLACK);
            m.rod(x+.85f,y,z-1.21f, x-.57f,y,z+.11f, 1.1f,1,6, skin);
            m.rod(x-.57f,y,z+.11f, x-.35f,y+.08f,z+1.83f, 1,.81f,6, skin);
        }
        m.rod(-1,-8.39f,3.7f, -3.4f,-7.65f,.33f, 2.92f,2.11f,7, INK);
        m.rod(-3.35f,-7.65f,.48f, -4.46f,-6.06f,-2, 2.1f,1.53f,7, BLACK);
        m.rod(-4.46f,-6.06f,-2, -4.42f,-5.58f,-4.11f, 1.53f,1.34f,7, skin);
        m.rod(-4.42f,-5.58f,-4.11f, -3.62f,-5.45f,-5.4f, 1.34f,.62f,6, skin);
        // Wrist line recedes diagonally into the padded sleeve at bottom right.
        m.push();
        m.translate(.93f, -9.1f, 4.27f);
        m.rotateY(-25 - 17 * slide);
        m.rotateX(28);
        cuff();
        m.pop();
    }

    private void cuff() {
        m.rod(0,0,-1.3f, 0,0,7, 4.34f,4.75f,9, BLACK);
        for (int i = 0; i < 3; i++) {
            m.push();
            m.translate(0,0,1.63f*i);
            m.rotateY(i == 1 ? -9 : 7);
            m.rod(0,0,0, 0,0,1.61f, 4.68f+i*.16f,4.73f+i*.16f,10, i == 1 ? edge : CORD);
            m.pop();
        }
        m.rod(0,0,4.54f, 0,0,6.28f, 5.12f,5.36f,10, RED);
        m.rod(0,0,5.9f, 0,0,7.88f, 5.83f,6.51f,9, INK);
        m.rod(0,0,7.52f, 0,0,12.16f, 6.71f,7.49f,9, SLEEVE);
        m.rod(0,0,12.16f, 0,0,15.66f, 7.49f,6.91f,9, CLOTH);
        m.rod(0,0,15.4f, 0,0,26, 7.06f,9.6f,9, SLEEVE);
        for (int i = 0; i < 5; i++) {
            m.rotateZ(72);
            m.tri(0,6.94f,7.76f, 2.87f,6.57f,11.91f, -.41f,7.65f,13.5f, FOLD);
            m.tri(-.3f,6.79f,8, -1.6f,7.45f,12.3f, -3.47f,6.88f,11.71f, CLOTH);
        }
    }

    /** Cord and clapper hang toward the floor even while the caster tilts. */
    private void charm() {
        float swing = sin(5 * time) * 2.6f + sin(stride - .8f) * run * 9 + 9 * sway;
        m.rod(-5.77f,-2.61f,-13.7f, -7.54f,-3.01f,-13.21f, .54f,.49f,6, GOLD);
        m.push();
        m.translate(-7.54f, -3.01f, -13.21f);
        m.rotateZ(-23 + swing - 26 * slide - 11 * kick);
        m.rotateX(-12 - 13 * rush - 17 * run - 26 * kick);
        // Split loop, knot and stem.
        for (int i = -1; i <= 1; i += 2) {
            m.rod(0,.36f,0, .58f*i,-.79f,0, .28f,.27f,5, RED);
            m.rod(.58f*i,-.79f,0, 0,-2.17f,0, .27f,.24f,5, VERMILION);
        }
        m.rod(0,-1.83f,0, 0,-2.71f,0, .89f,.91f,7, OXBLOOD);
        m.rod(0,-2.06f,0, 0,-2.52f,0, .94f,.95f,7, VERMILION);
        m.rod(0,-2.7f,0, 0,-3.34f,0, .51f,.74f,7, GOLD);
        // Rounded temple bell, pronounced brass lip, central slot and clapper.
        m.rod(0,-3.22f,0, 0,-4.32f,0, .74f,1.85f,10, SUN);
        m.rod(0,-4.32f,0, 0,-5.46f,0, 1.85f,2.11f,10, GOLD);
        m.rod(0,-5.44f,0, 0,-5.91f,0, 2.23f,2.29f,10, INK);
        m.rod(0,-5.43f,0, 0,-5.69f,0, 2.29f,2.31f,10, SUN);
        m.rod(0,-5.91f,0, 0,-7.3f,0, 2.07f,.82f,10, trim);
        m.rod(-.52f,-4.81f,1.55f, -.63f,-4.81f,2.04f, .38f,.45f,8, INK);
        m.quad(-.79f,-4.91f,2.08f, -.56f,-4.91f,2.08f, -.64f,-5.44f,2.08f, -.87f,-5.44f,2.08f, INK);
        m.tri(-1.77f,-4.19f,.66f, -1.53f,-4.34f,1.27f, -1.73f,-4.99f,1.23f, IVORY);
        m.rod(0,-7.29f,0, 0,-7.79f,0, .74f,.41f,7, INK);
        m.translate(0,-7.71f,0);
        m.rotateZ(-14 + 1.25f * swing);
        m.rotateX(-14 - 17 * rush);
        m.rod(0,0,0, 0,-1.09f,0, .68f,.45f,7, RED);
        // Two separate strips let the end lag behind the mass of the bell.
        for (int i = -1; i <= 1; i += 2) {
            float end = i * (.9f + .27f * sin(13 * time));
            m.quad(0,-1,0, .42f*i,-1,0, 1.36f*i,-3.57f,.52f, .24f*i,-3.31f,.71f,
                   i < 0 ? VERMILION : RED);
            m.tri(.24f*i,-3.31f,.71f, 1.36f*i,-3.57f,.52f, end,-6.21f+i,1.68f,
                  i < 0 ? RED : VERMILION);
        }
        m.pop();
    }

    /** The transformed hand rests in a low guard. Reaching for a tether
     * straightens the wrist and puts its mark back under the drawn line. */
    private void leftHand(float amount) {
        float reach = amount * (2 - amount);
        float guard = (1 - reach) * demon;
        float open = reach + guard * (2 - demon);
        float step = run * sin(stride + .71f);
        m.push();
        m.translate(-.187f - .11f * (1 - open) + guard * (-.011f + .006f * sway),
                    -.137f - .31f * (1 - open) - guard * (.073f + .008f * step + .006f * slide),
                    -.513f + .135f * (1 - open) + guard * (.023f - .011f * step));
        m.rotateY(-14 - 4 * guard);
        m.rotateZ(-16 + 17 * (1 - open) - guard * (3 + 4 * step - 5 * kick));
        m.rotateX(-16 + guard * (21 - 5 * kick));
        m.scale(.01f,.01f,.01f);
        m.push();
        m.translate(0,-4.3f,2.19f);
        m.rotateY(9);
        m.rotateX(62);
        m.scale(.93f,.93f,1);
        cuff();
        m.pop();

        m.rod(0,-4,2.23f, 0,3.13f,0, 4,4.7f,7, CLOTH);
        // Knuckles fan out and flex; the thumb opposes the fingers.
        for (int i = 0; i < 4; i++) {
            float length = i == 0 ? .79f : i == 2 ? 1.08f : .97f;
            float flex = guard * (9 - 2.7f * i + 3 * step + 8 * kick);
            m.push();
            m.translate(-3.28f + 2.12f*i, 2.67f, .25f);
            float spread = (1.54f-i) * (4 + 10 * open + 4.5f * guard);
            m.rotateZ(i == 0 ? spread + 8 * guard : spread);
            m.rotateX(-25 + 23 * open + (i-1) * 3 - flex);
            m.scale(1, length, 1);
            m.rod(0,0,0, 0,3.57f,0, 1.27f,1.04f,6, BLACK);
            if (demon > .01f) {
                m.push();
                m.translate(0,.32f,1.13f);
                m.scale(demon,demon,demon);
                m.quad(-.77f,.25f,.18f, .04f,-1.5f,.27f, .72f,.18f,.18f,
                        .06f,2.48f,.34f, VERMILION);
                m.tri(-.33f,.1f,.35f, .02f,-.67f,.43f, .11f,1.64f,.52f, SUN);
                m.pop();
            }
            m.rod(0,3.13f,0, 0,3.66f,0, 1.14f,1.12f,6, trim);
            m.translate(0,3.53f,0);
            m.rotateX(-42 + 16 * open + 9 * guard - flex);
            m.rod(0,0,0, 0,2.5f,0, 1.02f,.82f,6, skin);
            m.translate(0,2.42f,0);
            m.rotateX(-30 + 9 * guard);
            m.rod(0,0,0, 0,1.98f,.18f, .82f,.44f,6, skin);
            if (demon > .01f) claw(guard, i);
            m.pop();
        }
        m.rod(2.72f,-2.54f,1.21f, 6,-.45f,.37f, 2.55f,1.73f,7, BLACK);
        m.rod(5.78f,-.72f,.45f, 8.94f,1.45f,-.81f, 1.69f,1.23f,7, skin);
        m.rod(8.57f,.91f,-.62f, 9.54f,3.5f,-1.67f, 1.23f,.59f,6, skin);
        if (demon > .01f) {
            m.push();
            m.translate(9.53f,3.29f,-1.56f);
            m.rotateZ(-17);
            m.rotateX(-22);
            m.scale(demon,demon,demon);
            m.rod(0,0,0, .11f,1.35f,-.24f, .86f,.62f,5,GOLD);
            m.rod(.1f,1.21f,-.18f, -.33f,2.85f,-1.42f, .65f,.014f,5,IVORY);
            m.pop();
        }
        // A rotating set of interrupted arcs frames the tether mark.
        m.translate(0, .36f, 4.66f);
        m.rod(0,0,-1.13f, 0,0,.27f, 3.16f,2.98f,8, BRASS);
        m.rod(0,0,.24f, 0,0,.63f, 2.64f,2.64f,8, BLACK);
        glow(1);
        m.rod(0,0,.56f, 0,0,.88f, 2.16f,1.26f,4, light);
        m.rod(0,0,.87f, 0,0,.96f, 1.06f,.97f,4, core);
        m.rotateZ(185*time);
        for (int i = 0; i < 4; i++) {
            m.rotateZ(90);
            m.quad(-2,3.28f,1, 1.36f,3.52f,1, 3.14f,2.06f,1, 1.28f,3.94f,1, light);
        }
        glow(0);
        m.pop();
    }

    /** A folded ivory ridge catches the light above the brass finger cuff. */
    private void claw(float guard, int finger) {
        m.translate(0,1.42f,.12f);
        m.rotateX(32 + 6 * guard);
        m.rotateZ(6 * (finger - 1.5f));
        m.scale(demon,demon * (.79f + .28f * guard),demon);
        m.rod(0,-.47f,0, 0,.7f,.04f, .89f,.87f,6,INK);
        m.rod(0,.47f,0, 0,1.06f,.03f, .96f,.89f,6,GOLD);
        m.rod(0,1,.02f, 0,2.94f,-.24f, .89f,.63f,5,VERMILION);
        glow(.78f);
        m.rod(0,2.75f,-.19f, .07f,4.35f,-1.04f, .68f,.41f,5,IVORY);
        m.rod(.06f,4.2f,-.96f, -.29f,5.23f,-3.35f, .45f,.014f,5,SUN);
        m.tri(-.51f,.97f,.73f, .42f,1.84f,.74f, .01f,3.44f,.21f, IVORY);
        glow(0);
    }

    private static float arc(float frames,float peak,float duration) {
        float t=frames<peak?frames/peak:(duration-frames)/(duration-peak);
        t=max(0,min(1,t));
        return t*t*(3-2*t);
    }

    /** Camera-space boxing guard. Each punch leads with the knuckles. The
     * off hand remains in guard while the other extends and retracts. */
    private void fist(int side,boolean knife,float punch,float cutAge,boolean backhand,
                      float step,float bob,float boot,float drop,float toss,float vertical,
                      float catchBeat,float motion) {
        float drive=.204f*punch+.137f*toss;
        float lead=side<0?1-punch:0;
        float x=(knife?.278f:.252f)+.019f*lead+.014f*step+.036f*rush+.047f*boot+.022f*slide-drive;
        float y=(knife?-.197f:-.178f)+.008f*bob-.027f*rush-.021f*slide+.122f*punch+.059f*toss;
        y+=.007f*vertical-.084f*boot-.033f*drop-.065f*catchBeat+.014f*lead;
        float z=(knife?-.457f:-.395f)-.038f*lead-.31f*punch-.203f*toss+.014f*step;
        x=side*x+.007f*sway;
        y+=.0028f*sin(time*3.1f)*motion;
        m.push();
        if(knife)bladeStroke.place(m,cutAge,backhand,x,y,z,step,sway,vertical,catchBeat,motion);
        else{
            m.translate(x,y,z);
            m.rotateY(side*(29+12*punch+8*toss)+3*sway);
            m.rotateX(13+4*step-5*vertical+10*punch+10*catchBeat-9*toss);
            m.rotateZ(side*(19+13*lead+3*step+31*punch+9*toss));
            m.scale(.01f*side,.01f,.01f);
        }
        m.push();
        m.translate(0,-1.42f,3.12f);
        m.rotateY(8);
        m.rotateX(knife?4:17);
        m.point(0,0,21,sleeve,0);
        cuff();
        m.pop();
        if(!knife)m.scale(1.16f,1.13f,1.08f);
        wrappedHand(toss);
        if(knife) {
            bladeStroke.grip(m);
            Moonblade.draw(m);
        }
        m.pop();
        // Leave the upper arm attached below the shoulder when a turn of
        // the wrist sends the cuff sideways across the player's view.
        m.rod(sleeve[0],sleeve[1],sleeve[2],.29f*side,-.31f,-.12f,.078f,.115f,9,CLOTH);
    }

    /** The fingers wrap below a row of four articulated brass guards.
     * The lacquer crest is seated in a black leather pad over the metacarpals. */
    private void wrappedHand(float toss) {
        m.rod(0,-1.16f,5.05f,0,-.39f,-3.2f,4.23f,5.04f,8,BLACK);
        oct(0,.12f,-6.28f,.36f,5.24f,4.05f,1.66f,CLOTH);
        for(int i=0;i<4;i++)finger(i,toss);

        // Thumb settles diagonally across the first curled joint.
        m.push();
        m.translate(-2.56f,-.7f,1.44f);
        m.rotateY(29*toss);
        m.rotateX(14*toss);
        m.translate(2.56f,.7f,-1.44f);
        m.rod(-2.56f,-.7f,1.44f,-5.18f,-.64f,-3.88f,2.22f,2.14f,7,INK);
        m.rod(-4.31f,-.35f,-1.84f,-5.24f,-.64f,-3.73f,2.24f,2.23f,7,RED);
        m.rod(-5.13f,-.61f,-3.29f,-5.64f,.12f,-6.45f,2.17f,1.73f,7,BLACK);
        m.rod(-5.33f,-.19f,-4.63f,-5.62f,.17f,-6.03f,2.17f,1.94f,7,edge);
        m.rod(-5.62f,.18f,-6.12f,-4.17f,-.27f,-8.02f,1.92f,1.55f,7,INK);
        m.rod(-5.42f,.09f,-6.63f,-4.26f,-.25f,-8.17f,1.84f,1.48f,7,skin);
        m.pop();

        m.push();
        m.translate(0,3.7f,-.91f);
        m.rotateX(10);
        oct(0,0,-3.16f,3.29f,4.82f,1.01f,.76f,INK);
        oct(0,.51f,-3.11f,3.09f,4.51f,.79f,.60f,shell);
        // Enamel edges frame a narrow cyan eye. No floating decals.
        for(int s=-1;s<=1;s+=2) {
            m.tri(4.44f*s,1.32f,-3.07f,4.45f*s,1.32f,2.98f,.7f*s,1.32f,3,RED);
            m.tri(4.24f*s,1.34f,-2.84f,4.07f*s,1.34f,-.91f,1.2f*s,1.34f,.92f,mask);
            m.tri(4.03f*s,1.34f,1.08f,4.11f*s,1.34f,1.53f,2.12f*s,1.34f,2.83f,trim);
            m.rod(3.62f*s,1.31f,2.36f,3.62f*s,1.49f,2.36f,.32f,.22f,5,SUN);
        }
        m.push();m.rotateY(45);
        m.box(0,1.38f,0,3.78f,.28f,3.78f,BRASS);
        m.box(0,1.55f,0,3.14f,.19f,3.14f,INK);
        glow(.94f);m.box(0,1.73f,0,1.88f,.28f,1.88f,light);
        m.tri(-.92f,1.88f,-.92f,.92f,1.88f,-.92f,-.92f,1.88f,.92f,core);
        glow(0);m.pop();
        m.pop();
    }

    private void hinge(float y,float z,float degrees){
        if(degrees==0)return;
        m.translate(0,y,z);
        m.rotateX(degrees);
        m.translate(0,-y,-z);
    }

    private void finger(int i,float toss) {
        float lateral=(i-1.5f)*2.67f;
        float rise=i==0?.31f:i==1?.50f:i==2?.20f:-.47f;
        float depth=i==0?-.17f:i==1?-.62f:i==2?-.15f:.64f;
        m.push();
        m.translate(lateral,3.31f+rise,-5.73f+depth);
        m.rotateY(-lateral*(1.06f+2.61f*toss));
        m.rotateX(4+6*toss);
        oct(0,.05f,-2.64f,2.1f,1.37f,1.37f,.52f,INK);
        oct(0,.50f,-2.24f,1.66f,1.20f,1.15f,.38f,mask);
        oct(0,.50f,-1.72f,-.85f,1.26f,1.24f,.46f,trim);
        // Uncurl from the brass knuckle towards each fingertip on release.
        // The ring finger and pinkie trail the index, with fixed bone lengths.
        float open=toss*(1-.046f*i);
        m.push();
        hinge(.14f,-1.91f,64*open);
        m.rod(0,.14f,-1.91f,0,-2.89f,-3.21f,1.48f,1.42f,7,INK);
        m.rod(0,.09f,-1.95f,0,-2.42f,-3.11f,1.58f,1.43f,7,shell);
        hinge(-2.83f,-3.09f,61*open);
        m.rod(0,-2.83f,-3.09f,0,-4.97f,-1.32f,1.49f,1.31f,7,BLACK);
        hinge(-4.96f,-1.42f,49*open);
        m.rod(0,-4.96f,-1.42f,0,-4.45f,.62f,1.33f,1.06f,7,edge);
        m.pop();
        if(demon>.01f){
            m.push();m.translate(0,1.23f,-2.04f);
            m.scale(demon,demon,demon);
            m.rod(0,0,0,0,1.55f,-2.43f,1.2f,.76f,5,VERMILION);
            m.rod(0,1.55f,-2.43f,.13f,1.08f,-5.92f,.84f,.03f,5,SUN);
            m.pop();
        }
        m.pop();
    }

    /** Foreshortened shin, lacquered greave, cloth wrap and a split toe. */
    private void kickBoot(float extend,float drop) {
        m.push();
        m.translate(.046f+.063f*(1-extend),-.494f+.316f*extend-.037f*drop,
                    -.408f-.346f*extend);
        m.rotateY(-10-6*drop);
        m.rotateZ(11+20*(1-extend));
        m.rotateX(7+21*drop);
        m.scale(.01f,.01f,.01f);
        m.rod(1,-16,36, 0,-9,0, 8.8f,5.9f,8,INK);
        m.rod(1,-15,34, 0,-8,2, 8.4f,5.7f,8,CLOTH);
        m.rod(0,-9,2,0,-9,-3, 5.9f,6.1f,8,IRON);
        for(int i=0;i<5;i++) {
            float y=-9.2f-i*1.16f, z=2.1f+i*5.6f;
            m.rod(0,y,z,0,y-.9f,z+4.7f,6.3f+i*.49f,6.8f+i*.49f,7,i%2==0?BLACK:SLEEVE);
            m.rod(0,y,z-.4f,0,y,z+.52f,6.64f+i*.49f,6.64f+i*.49f,7,i==0?GOLD:RED);
            m.quad(-3,y+5.8f+i*.52f,z,0,y+7.1f+i*.53f,z+2.5f,3,y+5.8f+i*.52f,z,
                    0,y+6.88f+i*.5f,z+5.6f,i%2==0?VERMILION:BRASS);
        }
        m.rod(0,-10,-2.3f,0,6,-3.2f, 6.4f,5.6f,7,BLACK);
        m.rod(0,-8,-5,0,6,-5.2f, 6.5f,5.7f,7,INK);
        m.rod(0,-8,-3.9f,0,7,-4.4f,6.42f,5.46f,7,RED);
        for(int s=-1;s<=1;s+=2) {
            m.rod(s*2.41f,3,-3,s*2.56f,10,-3.7f,3.46f,2.56f,6,IRON);
            m.rod(s*2.56f,8,-3.27f,s*2.56f,10.37f,-3.69f,3.18f,2.43f,6,trim);
            for(int i=0;i<3;i++)
                m.rod(s*4.6f,-4+i*3,1.6f,-s*4.6f,-2+i*3,1.48f,.59f,.48f,4,i==2?BONE:CORD);
        }
        glow(.93f);
        m.tri(-1.9f,-5,4.3f,1.9f,-5,4.3f,0,-.09f,4.72f,light);
        glow(0);
        m.pop();
    }

    private void flash() {
        float a = (kick - .58f) / .42f;
        m.push();
        m.translate(0, 0, -34.6f);
        m.rotateZ(-23 * slide);
        m.scale(.71f,1,1);
        m.rotateZ(32 * a);
        glow(1);
        m.rod(0,0,0, 0,0,-.5f-22*a, 4.2f, .02f, 7, core);
        for (int i = 0; i < 7; i++) {
            m.rotateZ(360f/7);
            float reach = 3.5f + a*(i%2 == 0 ? 6.7f : 10.4f);
            m.tri(-3.7f,1,0, 0,reach,-4-a*8, 2.52f,2,-.61f, light);
            m.tri(-2.8f,2,.17f, 0,reach*.78f,-3-a*5, 2.1f,2,0, core);
            if (i%2 == 0) m.tri(.41f,reach,-8, 1.61f,reach+2*a,-8, 1.09f,reach,-8, GOLD);
        }
        glow(0);
        m.pop();
    }

    /** A chamfered rectangular prism, with independent height and width. */
    private void oct(float x, float y, float z1, float z2, float w, float h, float cut, int color) {
        float a=x-w, b=x+w, d=y-h, e=y+h;
        m.quad(a+cut,d,z1, b-cut,d,z1, b-cut,d,z2, a+cut,d,z2, color);
        m.quad(b-cut,d,z1, b,d+cut,z1, b,d+cut,z2, b-cut,d,z2, color);
        m.quad(b,d+cut,z1, b,e-cut,z1, b,e-cut,z2, b,d+cut,z2, color);
        m.quad(b,e-cut,z1, b-cut,e,z1, b-cut,e,z2, b,e-cut,z2, color);
        m.quad(b-cut,e,z1, a+cut,e,z1, a+cut,e,z2, b-cut,e,z2, color);
        m.quad(a+cut,e,z1, a,e-cut,z1, a,e-cut,z2, a+cut,e,z2, color);
        m.quad(a,e-cut,z1, a,d+cut,z1, a,d+cut,z2, a,e-cut,z2, color);
        m.quad(a,d+cut,z1, a+cut,d,z1, a+cut,d,z2, a,d+cut,z2, color);
        for (int i=0; i<2; i++) {
            float z=i==0 ? z1 : z2;
            m.quad(a,d+cut,z, b,d+cut,z, b,e-cut,z, a,e-cut,z, color);
            m.quad(a+cut,d,z, b-cut,d,z, b,d+cut,z, a,d+cut,z, color);
            m.quad(a,e-cut,z, b,e-cut,z, b-cut,e,z, a+cut,e,z, color);
        }
    }

    private void glow(float value) {
        m.glow(value);
    }

    private static float sin(float value) {
        return (float) Math.sin(value);
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round((1-t) * (from >> 16) + t * (to >> 16));
        int g = Math.round((1-t) * (from >> 8 & 255) + t * (to >> 8 & 255));
        int b = Math.round((1-t) * (from & 255) + t * (to & 255));
        return r << 16 | g << 8 | b;
    }
}

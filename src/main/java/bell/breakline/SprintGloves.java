package bell.breakline;

import bell.game.Runner;
import bell.render.InkMesh;

import static java.lang.Math.*;

/** Two articulated racing gloves. Local lengths below the wrist are centimetres. */
final class SprintGloves {
    private static final int INK = 0x10172b, RUBBER = 0x232a45, BLUE = 0x173bc5,
            COBALT = 0x295cf3, CLOTH = 0x2a3971, SUN = 0xffcb12, LEMON = 0xffec79,
            CREAM = 0xfff1d6, SHELL = 0xf32621, BURNT = 0xb9161b, ICE = 0x57faff;

    void draw(InkMesh m, Runner p, float time, float swayX, float swayY,
              float slide, float air, float wall, boolean rail) {
        float run = min(1, p.speed / 9f) * (1 - air) * (1 - slide);
        float rush = min(1, p.dash * 7);
        float land = min(1, p.landing * 5);
        float lift = (float)sin(time * 2.4f) * .004f;
        for (int side = -1; side <= 1; side += 2) {
            float push = max(0, side * wall);
            float reach = .5f * (1 + side);
            float step = side * run * (float)sin(p.stride);
            float out = rail ? .75f : air;
            float x = .244f - .041f * step + .070f * out + .079f * push + .015f * swayX * side;
            float y = -.173f + .062f * step + .004f * run + .082f * push + lift - .01f*side
                    - .024f * land - .034f * rush + .008f * swayY + .045f * slide * (1 - reach);
            float z = -.398f - .087f * step - .064f * out + .048f * rush - .05f * slide;
            m.push();
            m.scale(side, 1, 1);
            m.translate(x, y, z);
            m.rotateY(25 + 6 * step - 10 * out - push * 40 + 8 * slide);
            m.rotateX(28 + 11 * out - 13 * land + 7 * step + 24 * push);
            m.rotateZ(25 - 18 * out + push * 58 - slide * 19 + 5 * swayX * side);
            m.scale(.01f, .01f, .01f);
            float curl = min(1, .33f + .36f * run + rush * .32f + .08f * step
                    - .25f * out - .16f * push - slide * .17f);
            wrist(m, side < 0, p.charge);
            palm(m, max(.05f, curl), side < 0);
            m.pop();
        }
        m.mat(InkMesh.PLAIN);
        m.glow(0);
    }

    private static void wrist(InkMesh m, boolean watch, float charge) {
        m.mat(InkMesh.CLOTH);
        m.push();
        m.translate(0, 0, 3.5f);
        m.rotateX(3);
        m.rod(0,0,0, 1,-.7f,6, 4.3f,5.05f,8, INK);
        m.rod(1,-.7f,5.6f, 2,-1.6f,11, 5.7f,6.4f,8, SUN);
        m.rod(2,-1.6f,10, 2,-1.7f,12, 6.45f,6.65f,8, INK);
        m.rod(2,-1.7f,12, 3,-3,18, 6.52f,6,8, SUN);
        m.rod(3,-3,17, 5,-7,36, 6.2f,9,8, BLUE);
        m.rod(.3f,-.3f,2.7f, .6f,-.4f,4.6f, 5,5.15f,8, SHELL);
        m.rod(.6f,-.4f,4.5f, .72f,-.52f,5.25f, 5.18f,5.32f,8, SUN);
        // Contrasting fabric folds and a safety stripe on the outer sleeve.
        m.tri(-3.1f,2.6f,7, 4,4.4f,9, -1,3,12, LEMON);
        m.tri(-3.1f,2.6f,13, 5,3.1f,14, 3,3.7f,16, INK);
        m.tri(-1,4,15, 4,3,17, -2,3.8f,18, 0x264db4);
        m.pop();
        if (!watch) return;
        m.mat(InkMesh.METAL);
        m.push();
        m.translate(.32f,4.5f,8.5f);
        m.rotateX(12);
        m.box(0,0,0, 6.8f,1.45f,5.3f, INK);
        m.box(0,.45f,0, 6.4f,1.02f,5.08f, CREAM);
        m.box(0,1.07f,0, 5.88f,.52f,4.38f, INK);
        m.box(-3.43f,.2f,.77f, .56f,1.2f,1.12f, SHELL);
        // Two banks of four LEDs correspond to the two air bursts.
        for (int i=0; i<8; i++) {
            float x = (i - 3.5f) * .626f + (i<4 ? -.11f : .11f);
            boolean lit = charge >= (i+1) * .125f;
            m.glow(lit ? .88f : 0);
            m.box(x,1.4f,.16f, .44f,.16f,2.5f, lit ? (i < 4 ? ICE : SUN) : RUBBER);
        }
        m.glow(0);
        m.pop();
    }

    private static void palm(InkMesh m, float curl, boolean watch) {
        int shell = SHELL;
        int trim = watch ? BURNT : SHELL;
        m.mat(InkMesh.CLOTH);
        m.push();
        m.scale(1,.60f,1);
        m.rod(0,0,5.8f, 0,0,-.4f, 4,5.16f,8, INK);
        m.rod(0,0,-.35f, 0,0,-5.52f, 5.15f,4.76f,8, RUBBER);
        m.rod(0,0,3.9f, 0,0,2.78f, 4.68f,4.74f,8, CREAM);
        m.pop();
        m.mat(InkMesh.METAL);
        m.box(0,2.48f,.32f, 6.62f,1.32f,5.86f, shell);
        m.quad(-3.4f,3.2f,-2.65f, 3.4f,3.2f,-2.65f, 4.88f,1,-4.9f, -4.66f,1.42f,-5.1f, trim);
        for (int side=-1; side<=1; side+=2) {
            m.quad(side*3.3f,3.15f,-2.6f, side*3.3f,3.15f,3.1f,
                    side*4.96f,.65f,2.35f, side*5.05f,.69f,-3.45f, shell);
        }
        // Twin slashes are also carried by the racing drone and course gates.
        for (int i=0; i<2; i++) {
            float a = -2.64f + i*2.28f;
            m.quad(a,3.19f,2.3f, a+1.24f,3.19f,2.3f,
                    a+3.03f,3.19f,-1.95f, a+1.84f,3.19f,-1.95f, i==0 ? INK : CREAM);
        }
        for (int i=0; i<4; i++) {
            float x = (i - 1.5f)*2.21f;
            m.push();
            m.translate(x,.16f,-4.83f + .22f * (i-1)*(i-1));
            m.rotateY((1.5f-i)*(3 + 4 * (1-curl)));
            m.rotateX(-3 - 54*curl - i*1.62f);
            float size = i==3 ? .79f : i==1 ? 1.07f : .95f;
            m.scale(size, size, size);
            m.rod(0,0,.7f, 0,0,-3.46f, 1.4f,1.09f,6, INK);
            m.box(0,1.15f,-1.06f, 1.87f,.88f,2.84f, i==0 ? CREAM : shell);
            m.translate(0,0,-3.14f);
            m.rotateX(-7 - 85*curl);
            m.rod(0,0,.28f, 0,0,-2.8f, 1.19f,.95f,6, RUBBER);
            m.box(0,.89f,-1.24f, 1.54f,.48f,1.86f, i==0 ? trim : shell);
            m.translate(0,0,-2.48f);
            m.rotateX(-9 - 49*curl);
            m.rod(0,0,.12f, 0,0,-2.19f, .99f,.61f,6, INK);
            m.rod(0,0,-1.54f, 0,0,-2.28f, .82f,.55f,6, CREAM);
            m.pop();
        }
        // The thumb crosses the curled finger pads and fans in toward the
        // centre of the screen as the runner opens a hand in the air.
        m.rod(-2.46f,-.16f,2.18f, -5.12f,-1.31f,-.44f, 2.55f,1.73f,7, INK);
        m.rod(-4.12f,-.61f,.7f, -5.2f,-1.52f,-1.53f, 2.04f,1.62f,7, trim);
        m.push();
        m.translate(-5.1f,-1.52f,-1.42f);
        m.rotateY(18-37*curl);
        m.rotateX(-33*curl);
        m.rod(0,0,0, 0,0,-3.16f, 1.56f,1.36f,7, BURNT);
        m.translate(0,0,-3);
        m.rotateY(-12-34*curl);
        m.rod(0,0,.2f, 0,0,-2.86f, 1.39f,.8f,7, shell);
        m.rod(0,0,-2, 0,0,-2.98f, 1.1f,.68f,7, LEMON);
        m.pop();
    }
}

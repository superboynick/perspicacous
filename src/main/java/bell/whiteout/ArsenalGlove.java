package bell.whiteout;

import bell.render.InkMesh;

/**
 * Mirrored rescue suit, modelled in centimetres. All fingers have articulated
 * tips. The bright wrist plates mark the player's magnet rather than ammunition.
 */
final class ArsenalGlove {
    static final int NAVY = 0x101d39;
    static final int MID = 0x213c68;
    static final int BLUE = 0x0877bf;
    static final int AZURE = 0x07bde5;
    static final int SNOW = 0xeff9ff;
    static final int FIRE = 0xff6718;
    static final int SHADE = 0xc53714;
    static final int ICE = 0x27fcff;
    static final int CITRON = 0xe1ff36;
    private static final int RUBBER = 0x0b142a;

    private ArsenalGlove() {}

    /** The hand is open as it reaches and folds into a skater's curl on the way back. */
    static void free(InkMesh m, int side, float time, float stride, float run, float slide,
                     float toss, float boost, float sx, float sy) {
        float swing = side * (float)Math.sin(stride) * run;
        float release = side < 0 ? 0 : toss * (2 - toss);
        float drive = (.5f + .5f * swing) * run;
        float open = Math.min(1, .23f + .26f*drive + .47f*boost + .52f*slide + .86f*release);
        float breathe = (float)Math.sin(2.7f * time + side);
        m.push();
        m.scale(side,1,1);
        m.translate(.222f + .009f*side - .036f*drive + .007f*slide - .016f*release + .007f*sx*side,
                    -.146f + .007f*side + .021f*swing - .027f*slide + .018f*release + .005f*sy + .003f*breathe,
                    -.434f - .014f*side - .061f*swing - .092f*release - .025f*boost);
        m.rotateY(17 + 4*drive + 4*sx*side);
        m.rotateZ(15 + 2*side + 9*drive - 17*slide - 18*release);
        m.rotateX(-31 - 5*drive - 12*slide + 10*release);
        m.rotateY(-29 + 32*release + 19*boost);
        m.scale(.01f,.01f,.01f);
        sleeveJoint(m, 72 - 3*release + 14*slide, -16 - drive*6 - 19*release, boost, time);
        palm(m,open);
        m.pop();
    }

    private static void palm(InkMesh m,float open) {
        // Folded impact plate and the two peaks of the rescue service insignia.
        m.rod(0,-5,.4f, 0,3.3f,0, 4.24f,4.84f,7, NAVY);
        m.rod(0,-3.86f,.68f, 0,3.27f,.53f, 4.02f,4.69f,7, BLUE);
        m.quad(-3.4f,-2.55f,3.24f, 2.74f,-2.47f,3.76f,
               3.74f,2.82f,3.6f, -3.48f,3.6f,3.75f, AZURE);
        m.push();
        m.translate(0,0,.51f);
        m.quad(-2.73f,-2.87f,4.37f, 2.73f,-2.87f,4.37f, 3.31f,2.88f,5.16f, -3.31f,2.88f,5.16f, NAVY);
        m.quad(-2.73f,-2.87f,4.37f, 2.73f,-2.87f,4.37f, 2.73f,-3.42f,2.29f, -2.73f,-3.42f,2.29f, MID);
        m.quad(-3.31f,2.88f,5.16f, 3.31f,2.88f,5.16f, 3.15f,3.48f,3.36f, -3.15f,3.48f,3.36f, MID);
        for(int s=-1;s<=1;s+=2) {
            m.quad(2.73f*s,-2.87f,4.37f, 3.31f*s,2.88f,5.16f,
                    3.61f*s,3.16f,2.63f, 3.14f*s,-2.46f,2.23f, MID);
        }
        m.tri(-2.62f,-1.11f,4.83f, -.59f,2.04f,5.29f, 1.35f,-1.11f,4.83f,SNOW);
        m.tri(-.62f,-1.08f,4.91f, 1.13f,1.03f,5.27f, 2.63f,-1.08f,4.91f,ICE);
        m.tri(-1.9f,-1.12f,4.94f, -.69f,.45f,5.2f, .4f,-1.12f,4.94f,NAVY);
        m.box(0,-2.01f,4.61f,3.47f,.36f,.17f, FIRE);
        m.pop();
        for (int i=0;i<4;i++) {
            m.push();
            float length = i==3 ? .8f : i==1 ? 1.06f : .96f;
            m.translate(-3.48f+2.28f*i,3.16f-i*.09f,.46f);
            m.rotateZ((1.56f-i)*(2 + 8*open));
            m.rotateX(-35 + 36*open - 3*i);
            m.scale(1,length,1);
            m.rod(0,-.4f,0, 0,3.64f,0, 1.43f,1.17f,6, MID);
            m.rod(0,.25f,.31f, 0,3.04f,.13f, 1.36f,1.24f,6, i==0 ? SNOW : AZURE);
            m.translate(0,3.28f,0);
            m.rotateX(-83 + 62*open);
            m.rod(0,-.39f,0, 0,2.61f,0, 1.2f,1.05f,6, BLUE);
            m.rod(0,1.63f,0, 0,2.23f,0, 1.16f,1.1f,6, NAVY);
            m.translate(0,2.29f,0);
            m.rotateX(-54 + 39*open);
            m.rod(0,-.34f,0, 0,2.09f,0, 1.04f,.78f,6, i==0 ? SNOW : AZURE);
            m.pop();
        }
        m.push();
        m.translate(-2.34f,-1.72f,.18f);
        m.rotateY(-37 + 22*open);
        m.rotateZ(-14 + 22*open);
        m.rod(0,0,0, -4.5f,1.71f,-.29f, 2.45f,1.66f,7, MID);
        m.rod(-2.43f,.98f,.24f, -4.78f,1.91f,-.14f, 2.06f,1.7f,7, AZURE);
        m.translate(-4.38f,1.75f,-.27f);
        m.rotateX(-49 + 39*open);
        m.rod(0,0,0, -2.1f,2.91f,-.56f, 1.74f,1.24f,6, BLUE);
        m.rod(-1.75f,2.42f,-.35f, -2.56f,4.62f,-1.14f, 1.35f,.93f,6, SNOW);
        m.pop();
    }

    private static void sleeveJoint(InkMesh m, float angle, float yaw, float boost, float time) {
        m.push();
        m.translate(0,-4.67f,.11f);
        m.rotateX(angle);
        m.rotateY(yaw);
        sleeve(m,boost,time,.85f);
        m.pop();
    }

    /** Fitted to the common grip datum at the back of each interchangeable shell. */
    static void trigger(InkMesh m, float boost, float time, float slide) {
        m.rod(0,-8.5f,-2, .42f,-9.6f,4.04f, 4.49f,4.86f,8, MID);
        m.rod(1,-9.36f,-2.85f, .87f,-8.91f,4.94f, 4.53f,4.54f,8, BLUE);
        for (int i=0;i<4;i++) {
            float y=-5.86f-2.02f*i;
            float z=-4.59f+i*.39f;
            m.rod(2.85f,y,z+.42f, -2.01f,y,z-1.06f, 1.18f,1.18f,6, NAVY);
            m.rod(-1.8f,y,z-1.1f, -3.78f,y,z+.64f, 1.16f,1.11f,6, AZURE);
            m.rod(-3.5f,y,z+.47f, -3.18f,y,z+2.82f, 1.18f,.78f,6, i==0 ? SNOW : BLUE);
        }
        m.rod(-1,-8.8f,4.72f, -3.79f,-6.72f,1, 3.13f,2.14f,7, AZURE);
        m.rod(-3.62f,-6.9f,1.31f, -4.56f,-5.6f,-1.86f, 2.27f,1.76f,7, NAVY);
        m.rod(-4.29f,-5.86f,-1.17f, -4.17f,-5.21f,-4.72f, 1.94f,1.48f,7, SNOW);
        m.push();
        m.translate(1.4f,-9.03f,4.54f);
        m.rotateY(-28 - 24*slide);
        m.rotateX(32);
        sleeve(m,boost,time,.87f);
        m.pop();
    }

    /** The support hand cups the forward rail. Its sleeve runs down to the left. */
    static void brace(InkMesh m, float z, float boost, float time) {
        m.push();
        m.translate(-2.19f,-6.58f,z);
        m.rod(-6,-1,-1, 3,-.81f,-1, 4.3f,3.61f,7, NAVY);
        m.rod(-7,-.74f,.32f, 1.46f,-1.1f,.29f, 4.25f,3.4f,7, BLUE);
        for (int i=0;i<4;i++) {
            float f=-3.85f+i*2.35f;
            m.rod(-5.77f,-1.25f,f, -7.47f,2.51f,f, 1.42f,1.3f,6, AZURE);
            m.rod(-7.43f,2.28f,f, -6.41f,4.91f,f, 1.34f,1.03f,6, MID);
            m.rod(-6.66f,4.44f,f, -4.47f,5.77f,f, 1.15f,.91f,6, i==3 ? SNOW : AZURE);
        }
        m.rod(-4.1f,-1.28f,2.23f, -3.43f,1,5.34f, 2.45f,1.71f,6, BLUE);
        m.rod(-3.41f,.6f,5.01f, -3.01f,3.19f,6.97f, 1.88f,1.29f,6, SNOW);
        m.translate(-6.29f,-1.97f,.28f);
        m.rotateY(-59);
        m.rotateX(30);
        m.rotateZ(-6);
        sleeve(m,boost,time,1.3f);
        m.pop();
    }

    private static void sleeve(InkMesh m, float boost, float time, float reach) {
        // Grippy neoprene cuff, alternating exposed and inset magnetic contacts.
        m.rod(0,0,-1.5f, 0,0,4.32f, 4.11f,4.81f,9, RUBBER);
        m.rod(0,0,1.18f, 0,0,2.78f, 5.06f,5.22f,10, MID);
        m.glow(.65f + .35f*boost);
        m.rod(0,0,2.64f, 0,0,4.73f, 5.29f,5.34f,10, ICE);
        m.glow(0);
        for (int i=0;i<8;i++) {
            m.rotateZ(45);
            m.box(0,5.07f,3.58f, 2.07f,.91f,2.38f, i%2==0 ? NAVY : SNOW);
        }
        m.rod(0,0,4.67f, 0,0,6.56f, 5.32f,5.73f,10, NAVY);
        if (boost>.01f) {
            m.push();
            m.rotateZ(128*time);
            m.glow(1);
            for (int i=0;i<5;i++) {
                m.rotateZ(72);
                m.tri(-2,5+boost,3.55f, 2,5+boost,3.55f, .68f,6+2*boost,4+7*boost, ICE);
            }
            m.glow(0);
            m.pop();
        }
        // Bright alpine jacket with snow reflective stripes and sewn side vents.
        m.translate(0,0,6.4f);
        m.scale(1,1,reach);
        m.rod(0,0,0, 0,0,4, 5.99f,6.64f,9, SHADE);
        m.rod(0,0,.52f, 0,0,7, 6.56f,7.39f,9, FIRE);
        m.rod(0,0,5.92f, 0,0,8.14f, 7.48f,7.36f,9, SNOW);
        m.rod(0,0,8.1f, 0,0,11, 7.29f,7.84f,9, NAVY);
        m.rod(0,0,10.76f, 0,0,15.64f, 7.97f,8.76f,9, FIRE);
        m.rod(0,0,15.48f, 0,0,27, 8.71f,9.95f,9, SHADE);
        for (int i=0;i<3;i++) {
            m.rotateZ(120);
            m.tri(-2,6.64f,1, 1.58f,7.22f,5.73f, 3.69f,6.03f,4.27f, SHADE);
            m.tri(0,7.61f,9.11f, -2,7.8f,11.59f, 3.62f,8.91f,22, NAVY);
            m.tri(1.13f,8.89f,15.14f, -1.2f,8.46f,14.03f, -3.7f,9.57f,25.9f, FIRE);
        }
    }
}

package bell.render;

import bell.game.Maze;
import bell.game.Stage;

import java.util.Random;
import java.util.function.Consumer;

import static bell.game.Maze.*;
import static bell.render.InkMesh.*;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** Mesh builder for the mountain town. No world triangles are rebuilt on a retry. */
public final class Village {
    private final Stage stage;
    private final Palette p;
    private final Maze map;
    private final InkMesh m;
    private final StreetDrapes.Wall[] drapes;
    private final Random random;
    private final boolean snow, night, industrial;
    private final int[] dx = {0,1,0,-1}, dz = {1,0,-1,0};

    public Village(Stage stage, Maze map, InkMesh mesh) {
        this.stage=stage;
        this.p=Palette.of(stage);
        this.map=map;
        drapes=StreetDrapes.layout(stage,map);
        m=mesh;
        snow=stage==Stage.SNOW;
        night=stage==Stage.MARKET || stage==Stage.ECLIPSE;
        industrial=stage==Stage.FOUNDRY;
        random=new Random(74235L+stage.ordinal()*471L);
    }

    private float rng(float lo, float hi) { return lo+random.nextFloat()*(hi-lo); }
    private boolean chance(float f) { return random.nextFloat() < f; }

    public void draw(Consumer<InkMesh> flush) {
        // The scene is divided into frustum-cullable districts.
        for (int row=0;row<map.depth;row+=5) for (int col=0;col<map.width;col+=5) {
            for (int z=row;z<min(row+5,map.depth);z++) for (int x=col;x<min(col+5,map.width);x++) {
                m.push();
                m.mat(PLAIN);
                m.glow(0);
                m.translate(center(x),0,center(z));
                char tile=map.at(x,z);
                if (tile=='#') block(x,z);
                else {
                    lane(x,z);
                    switch (tile) {
                        case 'v', '=' -> obstacle(x,z,tile);
                        case 'c' -> portcullis(x,z);
                        case '^' -> pad();
                        case 'S' -> altar();
                        case 'E' -> gate(x,z);
                        default -> { }
                    }
                }
                m.pop();
            }
            flush.accept(m);
        }
        backdrop(flush);
        canopy();
        flush.accept(m);
        new DistrictArt(m,map,stage).draw(flush);
    }

    private void lane(int x,int z) {
        m.mat(ROAD);
        int floor=tint(p.paving(),rng(.94f,1.045f));
        m.quad(-2,0,-2, 2,0,-2, 2,0,2, -2,0,2, floor);
        m.mat(PLAIN);
        int sides=0;
        for (int i=0;i<4;i++) {
            if (map.at(x+dx[i],z+dz[i])!='#') continue;
            sides++;
            m.push();
            m.rotateY(i*90);
            // Stone verge, fallen leaves and a narrow gutter.
            m.mat(STONE);
            m.box(0,.04f,1.825f,4,.10f,.34f,tint(p.stone(),.92f));
            m.mat(PLAIN);
            m.quad(-1.99f,.008f,1.51f,1.99f,.008f,1.51f,1.99f,.008f,1.68f,-1.99f,.008f,1.68f,tint(p.stone(),.55f));
            if (chance(.53f)) grass(rng(-1.55f,1.45f),1.55f);
            if (snow || chance(.21f)) {
                float cx=rng(-1.5f,1.5f);
                for (int j=0;j<3;j++) {
                    float d=rng(.08f,.25f)*(snow?1.55f:1);
                    m.rod(cx+rng(-.4f,.4f),.01f,1.63f,cx,.16f+d*.36f,1.76f,d*1.55f,d*.69f,5,
                            snow?0xf8ffff:tint(p.stone(),rng(.66f,1.24f)));
                }
            }
            m.pop();
        }
        int cnt=sides>0?9:3;
        for (int j=0;j<cnt;j++) {
            float ax=rng(-1.94f,1.94f), az=rng(-1.9f,1.9f);
            float size=rng(.042f,.135f);
            int color=chance(.54f)?tint(p.leaf(),rng(.63f,1.04f)):tint(p.paving(),rng(.46f,.76f));
            m.tri(ax-size,.012f,az,ax+size,.013f,az+size*.44f,ax+size*.4f,.017f,az-size,color);
        }
        if (sides>0 && chance(.28f)) {
            float ax=rng(-1.52f,1.52f), az=rng(-1.4f,1.4f);
            int ink=tint(p.paving(),.49f);
            for (int k=0;k<3;k++) {
                float bx=ax+rng(-.36f,.49f), bz=az+rng(.12f,.43f);
                m.tri(ax,.012f,az,bx,.011f,bz,bx+.038f,.012f,bz,ink);
                ax=bx; az=bz;
            }
        }
    }

    private void grass(float x,float z) {
        float height=rng(.13f,.39f);
        for(int i=0;i<9;i++){
            float u=x+rng(-.36f,.36f),v=z+rng(-.21f,.08f);
            m.tri(u,.01f,v,u+.07f,.01f,v+.055f,u+rng(-.21f,.21f),height*rng(.6f,1.37f),v-rng(0,.25f),
                    tint(snow?0x639aa5:p.foliage(),rng(.7f,1.48f)));
        }
    }

    private void block(int x,int z) {
        boolean exposed=false;
        for(int i=0;i<4;i++) exposed |= map.at(x+dx[i],z+dz[i])!='#';
        boolean outer=x==0||z==0||x==map.width-1||z==map.depth-1;
        boolean garden=!outer && (x*17+z*53+stage.ordinal())%7==0;
        float height= garden?4.55f:5.12f;
        if (exposed) {
            m.mat(PLASTER);
            m.box(0,height*.5f,0,4,height,4,tint(p.plaster(),rng(.88f,1.03f)));
            m.mat(PLAIN);
            for(int i=0;i<4;i++) if(map.at(x+dx[i],z+dz[i])!='#') {
                m.push(); m.rotateY(i*90); m.translate(0,0,2);
                front(height,(x*31+z*13+i*41+stage.ordinal()*11)%11,x,z,i);
                m.pop();
            }
            if (!garden) {
                m.box(0,height+.09f,0,4.04f,.16f,4.04f,p.roof());
                if (chance(.24f)) attic(height);
            } else {
                m.box(0,height+.085f,0,4.14f,.17f,4.14f,p.stone());
                tree(rng(-.5f,.5f),height,rng(-.45f,.45f),rng(3.3f,6.2f));
            }
        } else if (chance(.32f)) {
            tree(0,0,0,rng(7.5f,15.7f));
        }
        if (outer && chance(.39f)) tree(0,exposed?height:0,0,rng(4,10.5f));
    }

    // Local +Z points out of the house, into the street.
    private void front(float h,int kind,int col,int row,int side) {
        boolean windows=kind==0||kind==2||kind==5||kind==9||night&&kind==8;
        boolean door=kind==1||kind==6;
        boolean flag=kind==4||kind==7||kind==10;
        m.mat(STONE);
        m.box(0,.38f,.05f,4,.76f,.12f,p.stone());
        m.mat(WOOD);
        m.box(0,.81f,.085f,4,.12f,.15f,p.timber());
        if (door) {
            m.box(0,1.66f,.102f,2.81f,3.29f,.08f,p.timber());
            m.box(0,1.62f,.151f,.09f,3.25f,.043f,INK);
            for(int i=0;i<2;i++) {
                m.box(0,.54f+i*2.11f,.148f,2.82f,.16f,.08f,tint(p.beam(),.69f));
                m.rod(i*.46f-.23f,1.53f,.2f,i*.46f-.23f,1.53f,.24f,.12f,.105f,8,0xe99b40);
            }
            for(int s=-1;s<=1;s+=2) m.box(1.47f*s,1.64f,.145f,.18f,3.34f,.19f,p.beam());
        } else if (windows) {
            m.mat(PLAIN);
            m.glow(night?.84f:.18f);
            m.box(0,2.28f,.037f,3.37f,1.76f,.085f,night?0xffaf51:tint(p.plaster(),.88f));
            m.glow(0);
            for (int i=0;i<9;i++) m.box(-1.69f+i*.4225f,2.28f,.11f,i%4==0?.087f:.034f,1.82f,.078f,p.timber());
            for (int i=0;i<4;i++) m.box(0,1.4f+i*.588f,.131f,3.5f,i%3==0?.105f:.034f,.08f,p.timber());
        } else if (industrial || kind==3) {
            m.mat(WOOD);
            m.box(0,1.6f,.06f,3.94f,1.55f,.12f,tint(p.timber(),1.23f));
            for(int j=-2;j<=2;j++) m.box(.73f*j,1.59f,.14f,.044f,1.57f,.04f,p.timber());
            m.box(0,2.41f,.08f,3.92f,.115f,.19f,p.beam());
        }
        m.mat(WOOD);
        for (int s=-1;s<=1;s+=2) {
            m.box(1.89f*s,h*.5f,.052f,.212f,h,.234f,p.beam());
            m.box(1.89f*s,.41f,.054f,.233f,.82f,.26f,INK);
            m.box(1.89f*s,.84f,.058f,.241f,.075f,.27f,0xd59852);
            m.box(1.74f*s,h-.47f,.18f,.31f,.23f,.59f,p.timber());
            m.box(1.74f*s,h-.30f,.27f,.44f,.13f,.68f,p.beam());
        }
        m.box(0,h-1.26f,.055f,4,.19f,.19f,p.timber());
        m.box(0,h-.29f,.08f,4,.27f,.23f,p.beam());
        m.mat(PLAIN);
        m.box(0,h-.105f,.31f,4.02f,.12f,.7f,INK);
        m.quad(-2,h+.48f,-.42f, 2,h+.48f,-.42f, 2,h+.018f,.72f,-2,h+.018f,.72f,p.roof());
        m.box(0,h-.021f,.71f,4.025f,.128f,.11f,p.roof());
        for (int j=0;j<9;j++) {
            float x=-1.92f+.48f*j;
            m.quad(x-.041f,h+.512f,-.42f,x+.041f,h+.512f,-.42f,
                    x+.043f,h+.062f,.748f,x-.043f,h+.062f,.748f,tint(p.roof(),1.43f));
        }
        if(snow) {
            m.quad(-2,h+.547f,-.38f, 2,h+.547f,-.38f, 2,h+.089f,.75f,-2,h+.089f,.75f,0xe1f5ff);
            m.box(0,h+.054f,.749f,4.02f,.1f,.095f,0xb8d9ef);
        }
        if (flag) {
            if (drapes!=null && StreetDrapes.contains(drapes,col,row,side))
                StreetDrapes.draw(m,h,col<map.width/2);
            else banner(kind==4?-.83f:.42f,h-.69f,.245f,kind==7);
        }
        if (door || kind==5 || night&&kind%2==0) lantern(1.23f,3.05f,.54f,.83f);
        if (kind==2 || kind==8) {
            // Paper ward over the post, with illegible ink strokes.
            m.push(); m.translate(-1.82f,1.82f,.209f); m.rotateZ(-9);
            m.box(0,0,0,.18f,.64f,.016f,PAPER);
            for(int i=0;i<5;i++) m.box(0,.2f-i*.095f,.011f,rng(.024f,.14f),.042f,.014f,i==0?RED:INK);
            m.pop();
        }
    }

    private void banner(float x,float y,float z,boolean reverse) {
        m.push(); m.translate(x,y,z);
        int color=reverse?p.roof():p.beam(),edge=reverse?GOLD:PAPER;
        m.mat(CLOTH);
        m.box(0,0,0,1.15f,.088f,.106f,INK);
        m.quad(-.48f,0,0,.48f,0,0,.48f,-2.46f,.12f,-.48f,-2.61f,.12f,color);
        m.tri(-.48f,-2.61f,.12f,.15f,-2.52f,.12f,-.48f,-2.89f,.23f,color);
        m.tri(.27f,-2.54f,.12f,.48f,-2.44f,.12f,.45f,-2.76f,.16f,color);
        m.mat(PLAIN);
        m.rotateX(-2.75f);
        m.ring(0,-.8f,.012f,.35f,.046f,18,edge);
        m.tri(-.24f,-.95f,.018f,.24f,-.95f,.018f,0,-.53f,.018f,edge);
        m.tri(-.086f,-.92f,.024f,.086f,-.92f,.024f,0,-.72f,.024f,color);
        for(int i=-1;i<=1;i++) m.box(i*.093f,-1.72f,.018f,.044f,i==0?.96f:.56f,.008f,edge);
        m.pop();
    }

    private void lantern(float x,float y,float z,float k) {
        m.push(); m.translate(x,y,z); m.scale(k,k,k);
        m.mat(PLAIN);
        m.box(0,.88f,0,.045f,.78f,.045f,DARK);
        m.box(0,1.21f,-.23f,.073f,.09f,.56f,DARK);
        m.glow(night?.96f:.68f);
        m.rod(0,-.38f,0,0,.38f,0,.29f,.29f,8,night?0xff6031:p.accent());
        m.glow(0);
        for(int a=-1;a<=1;a+=2) {
            m.rod(0,a*.32f,0,0,a*.46f,0,.291f,.19f,8,0x812329);
            m.box(0,a*.45f,0,.4f,.068f,.4f,INK);
            m.rod(0,a*.187f,0,0,a*.213f,0,.296f,.296f,8,0x8c2a2c);
        }
        m.box(0,-.6f,0,.043f,.28f,.043f,0xff9f38);
        m.pop();
    }

    private void attic(float h) {
        m.mat(WOOD); m.box(0,h+1.1f,0,3.65f,2.2f,3.65f,p.timber());
        m.mat(PLAIN);
        for (int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            m.glow(night?.7f:.15f);
            m.box(0,h+1.1f,1.83f,3.02f,1.05f,.05f,night?0xffb451:p.plaster());
            m.glow(0);
            for (int j=-2;j<=2;j++) m.box(j*.69f,h+1.1f,1.87f,.09f,1.16f,.05f,p.timber());
            m.pop();
        }
        roof(0,h+2.17f,0,2.52f,1.13f);
    }

    private void roof(float x,float y,float z,float r,float height) {
        m.push(); m.translate(x,y,z); m.mat(PLAIN);
        for(int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            int color=snow?0xb1d6ef:p.roof();
            for(int side=-1;side<=1;side+=2) {
                m.quad(0,0,r,side*r,height*.28f,r,side*r*.38f,height,r*.38f,0,height,r*.38f,color);
                m.quad(0,0,r,side*r,height*.28f,r,side*r,height*.28f-.22f,r,0,-.22f,r,INK);
                m.rod(side*r,height*.28f,r,side*r*.35f,height+.055f,r*.35f,.084f,.08f,4,INK);
            }
            m.pop();
        }
        m.box(0,height,0,r*.8f,.15f,r*.8f,p.roof());
        m.pop();
    }

    private void obstacle(int x,int z,char tile) {
        float h=top(tile);
        boolean low=tile=='v';
        m.mat(STONE);
        m.box(0,h*.5f,0,3.997f,h,3.997f,low?p.timber():p.stone());
        m.mat(PLAIN);
        for (int i=0;i<4;i++) {
            if (map.at(x+dx[i],z+dz[i])=='#') continue;
            m.push(); m.rotateY(i*90); m.translate(0,h,2);
            m.box(0,-.072f,0,4,.14f,.06f,low?0xffad31:p.beam());
            for(int j=-1;j<=1;j++) chevron(j*.83f,-.53f,.035f,true);
            m.pop();
        }
    }

    private void chevron(float x,float y,float z,boolean up) {
        float sign=up?1:-1;
        m.glow(.74f);
        for (int s=-1;s<=1;s+=2)
            m.quad(x,y+sign*.21f,z,x+.3f*s,y,z,x+.3f*s,y-.15f*sign,z,x,y+.06f*sign,z,0xffdb75);
        m.glow(0);
    }

    private void portcullis(int x,int z) {
        m.push(); if (map.at(x,z+1)=='#') m.rotateY(90);
        m.mat(WOOD);
        m.box(0,3.24f,0,4,4.16f,4,p.timber());
        m.mat(PLAIN);
        for(int r=0;r<2;r++) {
            m.push(); m.rotateY(180*r); m.translate(0,0,2.045f);
            m.box(0,1.3f,0,4,.255f,.11f,p.beam());
            for(int i=-2;i<=2;i++) chevron(.69f*i,1.95f,.044f,false);
            m.box(0,3.36f,0,4,.19f,.19f,p.beam());
            m.pop();
        }
        m.pop();
    }

    private void pad() {
        m.box(0,.022f,0,3.84f,.055f,3.84f,p.roof());
        m.push(); m.translate(0,.058f,0); m.rotateX(-90);
        m.glow(.9f);
        m.ring(0,0,0,1.76f,.11f,8,0xffab2e);
        m.ring(0,0,.005f,1.46f,.03f,8,0xffce54);
        for(int i=0;i<4;i++) { chevron(0,.83f,.007f,false); m.rotateZ(90); }
        m.pop();
    }

    private void altar() {
        m.push(); m.rotateX(-90); m.glow(.7f);
        m.ring(0,0,.025f,1.43f,.061f,24,0x23666a);
        for (int i=0;i<4;i++) {
            m.tri(-.15f,1.47f,.029f,.15f,1.47f,.029f,0,1.75f,.029f,0x23666a);
            m.rotateZ(90);
        }
        m.glow(0); m.pop();
    }

    /** The finish is a circle, and the bell turns to face the runner. A fixed
     * arch would put a post directly in front of it on a side approach. Hang
     * the four-sided canopy from the two closest opposing rooftops instead. */
    private void gate(int x,int z) {
        int[] span=new int[4];
        for(int i=0;i<4;i++) {
            int n=1;
            while(map.at(x+dx[i]*n,z+dz[i]*n)!='#')n++;
            span[i]=n*CELL;
        }
        int axis=span[0]+span[2]<=span[1]+span[3]?0:1;
        // On the upper courses a pad launch followed by two aerial dashes
        // can send the eye above 11 m. Give those paths extra clearance.
        float lift=map.pads.isEmpty()?0:6.8f;
        m.push(); m.translate(0,lift,0);
        for(int i=axis;i<4;i+=2) {
            m.push(); m.rotateY(i*90);
            float d=span[i];
            m.rod(0,4.5f-lift,d,0,11.2f,d,.18f,.125f,8,p.beam());
            m.rod(0,10.72f,d,0,11.02f,d,.185f,.16f,8,GOLD);
            if(lift>0) {
                m.push(); m.translate(.91f,9.33f,d); m.rotateY(180); m.scale(1.61f,1.83f,1);
                banner(0,0,0,true);
                m.pop();
            }
            for(int side=-1;side<=1;side+=2)
                m.rod(side*1.62f,8.55f,1.62f,0,10.84f,d,.044f,.044f,5,INK);
            m.pop();
        }
        roof(0,8.45f,0,2.73f,1.46f);
        m.rod(0,9.94f,0,0,11.94f,0,.18f,.036f,6,INK);
        m.rod(0,10.12f,0,0,10.39f,0,.5f,.34f,8,GOLD);
        m.box(0,8.27f,0,3.68f,.45f,3.68f,p.beam());
        m.box(0,8.01f,0,3.76f,.12f,3.76f,GOLD);
        m.box(0,7.89f,0,3.53f,.13f,3.53f,p.timber());
        for(int i=0;i<4;i++) {
            m.push(); m.rotateY(i*90);
            lantern(1.6f,7.12f,1.6f,.77f);
            m.box(0,8.13f,1.89f,.93f,1.1f,.18f,INK);
            m.glow(.88f);
            m.ring(0,8.13f,1.99f,.34f,.073f,16,GOLD);
            m.glow(0);
            m.pop();
        }
        m.pop();
        // Inlaid brass is visible around the exit even when the bell is locked.
        m.push(); m.translate(0,.027f,0); m.rotateX(-90);
        m.ring(0,0,0,1.95f,.29f,32,INK);
        m.glow(.54f);
        m.ring(0,0,.006f,1.89f,.08f,32,GOLD);
        for(int i=0;i<8;i++) {
            m.rotateZ(45);
            m.quad(-.09f,1.78f,.009f,0,1.66f,.009f,.09f,1.78f,.009f,0,1.9f,.009f,PAPER);
        }
        m.glow(0); m.pop();
    }

    private void arch(float width,float h) {
        for(int s=-1;s<=1;s+=2) {
            float x=s*width*.5f;
            m.rod(x,0,0,x*.96f,h,0,.245f,.218f,8,p.beam());
            m.rod(x,0,0,x,.64f,0,.322f,.28f,8,DARK);
            m.rod(x,.61f,0,x,.72f,0,.285f,.285f,8,0xdb8e2f);
        }
        m.box(0,h-1.18f,0,width+1.46f,.235f,.31f,p.beam());
        m.box(0,h-.28f,0,width+2.37f,.48f,.56f,p.beam());
        m.box(0,h-.69f,0,.84f,1.12f,.42f,GOLD);
        m.box(0,h-.69f,0,.72f,1.01f,.48f,INK);
        for(int side=-1;side<=1;side+=2) m.ring(0,h-.71f,side*.247f,.25f,.071f,12,GOLD);
        for (int s=-1;s<=1;s+=2) {
            float end=(width*.52f+1.48f)*s;
            m.quad(0,h+.22f,.43f, end,h+.64f,.43f, end,h+.22f,.43f,0,h-.04f,.43f,INK);
            m.quad(0,h+.22f,-.43f, end,h+.64f,-.43f, end,h+.22f,-.43f,0,h-.04f,-.43f,INK);
            m.quad(0,h+.22f,-.43f, end,h+.64f,-.43f, end,h+.64f,.43f,0,h+.22f,.43f,DARK);
            lantern((width*.5f-.64f)*s,h-1.96f,.1f,.65f);
        }
    }

    private void tree(float x,float y,float z,float height) {
        m.push(); m.translate(x,y,z);
        if (stage==Stage.SNOW && chance(.45f)) {
            for(int k=0;k<6;k++) {
                float a=rng(-1.44f,1.41f), b=rng(-1.36f,1.3f), h=height*rng(.65f,1.2f);
                m.rod(a,0,b,a+.25f,h,b,.093f,.061f,5,0x34797c);
                for(int j=0;j<6;j++) {
                    float u=h*(.31f+j*.12f);
                    m.rod(a+.25f*u/h,u,b,a+.25f*u/h,u+.07f,b,.111f,.111f,5,0x203a4c);
                    m.tri(a,u,b,a,u+.14f,b+.04f,a+rng(-1.8f,1.8f),u+.33f,b+rng(-.7f,.74f),0x226160);
                }
            }
        } else if (stage==Stage.BLOOM || stage==Stage.THRESHOLD&&chance(.56f)) {
            m.rod(0,0,0,.36f,height*.62f,0,.33f,.21f,6,DARK);
            for(int i=0;i<7;i++) {
                float u=rng(-.28f,.28f)*height, v=rng(-.25f,.25f)*height;
                float h=rng(.62f,1.03f)*height;
                m.rod(.28f,height*.47f,0,u,h,v,.13f,.052f,5,p.timber());
                for(int j=0;j<3;j++) {
                    float r=height*rng(.12f,.26f);
                    float a=u+rng(-.46f,.46f), b=v+rng(-.61f,.61f), top=h+rng(-.52f,.61f);
                    m.mat(LEAF);
                    m.rod(a,top-r*.31f,b,a+.18f,top+r*.43f,b+.3f,r,r*.67f,6,
                            tint(j==1?p.foliage():p.accent(),rng(.73f,1.14f)));
                    m.mat(PLAIN);
                }
            }
        } else {
            m.rod(0,0,0,0,height,0,.21f,.025f,5,DARK);
            m.mat(LEAF);
            for(int j=0;j<5;j++) {
                float h=height*(.25f+j*.13f);
                float r=height*(.24f-j*.034f);
                int col=tint(p.foliage(),.64f+j*.092f);
                m.rod(0,h,0,.03f,h+height*.27f,.03f,r,.001f,7,col);
                for(int i=0;i<7;i++) {
                    float a=(float)(i*2*PI/7)+.34f*j;
                    float cx=(float)cos(a)*r,cz=(float)sin(a)*r;
                    m.tri(cx*.7f-cz*.55f,h+.11f,cz*.7f+cx*.55f,0,h+r*.93f,0,
                            cx*1.45f,h-r*.23f,cz*1.45f,snow?0xd7f6ff:tint(col,rng(.86f,1.34f)));
                }
            }
            m.mat(PLAIN);
        }
        m.pop();
    }

    private void tower(float x,float y,float z,int floors,float scale) {
        m.push(); m.translate(x,y,z); m.scale(scale,scale,scale);
        for(int j=0;j<floors;j++) {
            float w=6.4f-j*.55f;
            float h=j*3.83f;
            m.box(0,h+1.6f,0,w,3.6f,w,p.timber());
            for (int i=0;i<4;i++) {
                m.push(); m.rotateY(90*i);
                m.glow(night?.72f:.17f);
                m.box(0,h+2.09f,w*.5f,w*.94f,1.59f,.25f,night?0xff8b35:p.plaster());
                m.glow(0);
                for(int l=-2;l<=2;l++) m.box(l*w*.228f,h+2,w*.5f+.18f,.23f,2.28f,.22f,p.beam());
                m.box(0,h+1,w*.5f+.41f,w+.72f,.17f,.21f,GOLD);
                m.pop();
            }
            roof(0,h+3.18f,0,w*.5f+1.74f,1.63f);
        }
        float h=floors*3.83f;
        m.rod(0,h,0,0,h+5.26f,0,.23f,.042f,6,INK);
        for(int i=0;i<5;i++) m.rod(0,h+1.38f+i*.5f,0,0,h+1.56f+i*.5f,0,.65f-.072f*i,.58f-.073f*i,8,GOLD);
        m.pop();
    }

    private void backdrop(Consumer<InkMesh> flush) {
        new Foothills(m,map,stage).draw(flush);
        // Neighboring shrines stand on the low ridges above the district.
        for(int i=0;i<4;i++) {
            float x=(i&1)==0?-12:map.width*4+12;
            float z=map.depth*4*(i<2?.23f:.8f);
            m.mat(STONE);
            m.rod(x,-4,z,x,12,z,11,7.2f,9,p.stone());
            m.mat(PLAIN);
            tower(x,12,z,3,rng(.87f,1.08f));
        }
        float ex=map.exit.x(),ez=map.exit.z();
        if (ez>12) ez=-3;
        tower(ex,4,ez-8,5,1.31f);
        if (industrial) for(int i=0;i<15;i++) {
            float x=i%2==0?-5:map.width*4+5, z=rng(-4,map.depth*4);
            float h=rng(15,41);
            m.rod(x,-2,z,x,h,z,4,1.84f,10,p.timber());
            for(int j=1;j<=4;j++) m.rod(x,h-j*1.4f,z,x,h-j*1.4f+.48f,z,2.37f,2.37f,10,DARK);
        }
        flush.accept(m);
    }

    private void canopy() {
        // Cables sag between roofs. Vary the silhouettes over straight runs.
        for (int row=2;row<map.depth-1;row+=3) {
            float z=center(row);
            int start=-1;
            for(int x=0;x<map.width;x++) {
                if(map.at(x,row)!='#') continue;
                if(start>=0 && x-start>=3 && chance(night?.95f:.72f)) {
                    float left=center(start)+1.78f, right=center(x)-1.78f;
                    float h=rng(5.34f,6.15f);
                    int count=(int)((right-left)/1.32f);
                    for(int j=0;j<count;j++){
                        float t=j/(float)count,t2=(j+1f)/count;
                        float a=left+t*(right-left),b=left+t2*(right-left);
                        float y=h-4.55f*t*(1-t),v=h-4.55f*t2*(1-t2);
                        m.rod(a,y,z,b,v,z,.024f,.024f,3,INK);
                        if (night&&j%3==1) lantern(a,y-.53f,z,.46f);
                        else if (chance(.69f)){
                            float len=rng(.24f,.61f);
                            m.quad(a,y,z,a+.18f,y,z,a+.34f,y-len,z+.13f,a+.14f,y-len,z+.13f,
                                    chance(.27f)?p.accent():PAPER);
                        }
                    }
                }
                start=x;
            }
        }
        m.push();
        m.translate(map.start.x(),0,map.start.z()-4.38f);
        arch(10.4f,6.08f);
        m.pop();
    }
}

package bell.render;

import bell.game.Maze;
import bell.game.Run;
import bell.game.Terrain;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

import java.util.function.Consumer;

import static bell.game.Maze.*;
import static bell.render.InkMesh.*;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** The prison is built from the collision grid. One course of stone spans 4 m.
 * Decorative ribs and ironwork stay outside the circular player footprint. */
final class Underkeep {
    private static final int SOOT=0x100e1e, IRON=0x242339, SLATE=0x4e526c, ASH=0x858399;
    private static final int BLOOD=0xdd2525, BRASS=0xc68547, LAVA=0xff4616;
    private static final int[] X={0,1,0,-1}, Z={-1,0,1,0};
    private final Maze map;
    private final InkMesh m;
    private final Palette palette;
    private final int zone;
    private final boolean[][] passage;
    private final float[][] lamps;
    private final int w,d;
    private static final int RES=10;

    Underkeep(Run run, InkMesh pen, Palette paint) {
        map=run.maze;
        zone=run.depth.ordinal();
        m=pen;
        palette=paint;
        w=map.width*CELL*RES;
        d=map.depth*CELL*RES;
        lamps=new float[4][w*d];
        passage=new boolean[map.depth][map.width];
        // A map loaded halfway through a replay has already moved some bars.
        // The scenery is built from the original floor plan, never the lock state.
        String[] rows=map.layout.stripTrailing().split("\\R");
        for(int z=0;z<map.depth;z++)for(int x=0;x<map.width;x++)
            passage[z][x]=rows[z].charAt(x)!='#';
    }

    /** Each texture channel stores a light layer. All draws in the scene,
     * including the moving hunters, read the same pools of coloured light. */
    private void light(float x,float z,float radius,float strength,int channel) {
        int x0=max(0,(int)((x-radius)*RES)),x1=min(w-1,(int)((x+radius)*RES));
        int z0=max(0,(int)((z-radius)*RES)),z1=min(d-1,(int)((z+radius)*RES));
        float[] out=lamps[channel];
        for(int j=z0;j<=z1;j++)for(int i=x0;i<=x1;i++) {
            float falloff=1-(sq((i+.5f)/RES-x)+sq((j+.5f)/RES-z))/sq(radius);
            if(falloff<=0)continue;
            out[i+j*w]+=falloff*falloff*strength;
        }
    }

    private static int component(float f) { return min(255,round(f*255)); }

    Texture draw(Consumer<InkMesh> sink) {
        for(int startZ=1;startZ<map.depth-1;startZ+=4)for(int startX=1;startX<map.width-1;startX+=4) {
            for(int z=startZ;z<min(startZ+4,map.depth-1);z++)
                for(int x=startX;x<min(startX+4,map.width-1);x++)
                    if(passage[z][x]) cell(x,z);
            if(m.size()>0)sink.accept(m);
        }
        Pixmap pixels=new Pixmap(w,d,Pixmap.Format.RGBA8888);
        pixels.setBlending(Pixmap.Blending.None);
        for(int j=0;j<d;j++)for(int i=0;i<w;i++){
            int n=i+j*w;
            pixels.drawPixel(i,j,(component(lamps[0][n])<<24)|(component(lamps[1][n])<<16)
                    |(component(lamps[2][n])<<8)|component(lamps[3][n]));
        }
        Texture texture=new Texture(pixels);
        pixels.dispose();
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        return texture;
    }

    private int variant(int x,int z,int side) {
        int h=x*1951+z*1013+zone*1327+side*659;
        return (h^(h>>>4)^(h<<7)) & 32767;
    }

    private void cell(int x,int z) {
        float px=center(x),pz=center(z);
        int seed=variant(x,z,0);
        boolean h=!passage[z-1][x]&&!passage[z+1][x];
        boolean v=!passage[z][x-1]&&!passage[z][x+1];
        m.push();m.translate(px,0,pz);
        m.mat(ROAD);
        int road=tint(palette.paving(),.92f+.04f*(seed%4));
        float level=map.deck(x,z);
        char tier=map.terrain==null?'.':map.terrain.at(x,z);
        if(level==0 || tier=='B')m.quad(-2,0,-2,-2,0,2,2,0,2,2,0,-2,road);
        if(level>0){
            // Tread markings rotate into the direction of ascent. Walls and
            // lamps following them must stay in the cell's world axes.
            m.push();
            terrace(x,z,tier,road);
            m.pop();
        }
        m.mat(STONE);
        m.quad(-2,9.8f,-2,2,9.8f,-2,2,9.8f,2,-2,9.8f,2,IRON);
        if((z&1)==0) {
            m.box(0,8.7f,0,4.02f,.58f,.44f,SOOT);
            m.box(0,8.28f,0,4.02f,.22f,.54f,SLATE);
        }
        if((x&1)==0)m.box(0,9.23f,0,.58f,.69f,4.01f,IRON);
        m.translate(0,level,0);
        if((h||v) && !Terrain.ramp(tier) && tier!='B'){
            m.push();
            if(h)m.rotateY(90);
            if(((h?x:z)&1)==0 && !(x==map.start.col() && z>=map.start.row()-5))arch(0);
            lane(seed);
            m.pop();
        }
        boolean entry=abs(x-map.start.col())<=1 && z<=map.start.row() && z>=map.start.row()-3;
        if(tier=='B'){
            greatBell();
            light(px,pz,5.1f,.81f,0);
        }
        if(entry && x==map.start.col()) {
            for(int sign=-1;sign<=1;sign+=2){
                m.mat(CLOTH);
                m.box(sign*1.54f,.007f,0,.56f,.01f,4,0xa12825);
                m.mat(METAL);
                m.box(sign*1.32f,.016f,0,.04f,.016f,4,0xe4a360);
            }
            if(z==map.start.row()-2){
                light(px,pz,5.4f,.62f,1);
            }
        }
        for(int face=0;face<4;face++){
            if(passage[z+Z[face]][x+X[face]])continue;
            m.push();m.rotateY(-90*face);m.translate(0,0,-2);
            int id=variant(x,z,face);
            float wx=px+X[face]*1.74f,wz=pz+Z[face]*1.74f;
            light(wx,wz,2.54f,.75f,2);
            if(level>0){
                m.mat(STONE);
                m.quad(-2,-level,0,2,-level,0,2,.02f,0,-2,.02f,0,SLATE);
            }
            boolean lintel=(face==0 && x==map.exit.col() && z<map.exit.row()) ||
                (tier=='X' && x!=map.start.col() && id%12==0);
            boolean backlit=map.at(x,z)=='W' && map.terrain!=null
                    && Terrain.ramp(map.terrain.at(x-X[face],z-Z[face]));
            boolean torch=entry && z==map.start.row()-3;
            boolean grille=entry && !torch && z>=map.start.row()-1 || !entry && id%5==1;
            wall(id,backlit || grille&&!lintel);
            if(backlit){
                moonWindow();
                light(wx,wz,5.89f,1.12f,1);
            }else if(lintel){
                mask();
                light(wx,wz,6f,1.16f,0);
            } else if(entry && !torch && !grille){
                flag(id);
            } else if(torch || !grille && id%4==0){
                brazier(id);
                light(wx,wz,4.85f,1.16f,0);
            } else if(grille) {
                boolean warm=(x<map.width/2 && !entry) || id%7==0;
                window(warm);
                light(wx,wz,5.1f,warm?.83f:.78f,warm?0:1);
                grilleLight(wx,wz,face,warm);
            } else if(id%4==1)flag(id);
            else if(id%4==2)chains(id);
            m.pop();
        }
        char cell=map.at(x,z);
        boolean across=passage[z][x-1] && !passage[z+1][x];
        if(cell=='v'||cell=='c'||cell=='='||cell=='^') {
            m.push();
            if(across)m.rotateY(90);
            obstacle(cell);
            m.pop();
        }
        if(cell=='S'){
            sigil(0x43ebed,1.34f);
            light(px,pz,4.5f,.74f,1);
        }
        if(cell=='E'){
            sigil(0xffb73e,1.72f);
            light(px,pz,6.8f,1.2f,0);
        }
        if(cell=='g'||cell=='S'||cell=='E'||(seed%14==0&&!v&&!h&&!entry)){
            float y=cell=='g'?4.84f:6.7f-.52f*level;
            m.push();m.translate(0,y,0);
            for(int a=0;a<4;a++) {
                m.rotateY(90);
                chain(0,.06f,0,1.94f,9.88f-level-y,1.94f,6);
            }
            m.pop();
            if(cell=='g')chain(0,4.81f,0,0,3.94f,0,3);
        }
        m.pop();m.mat(PLAIN);m.glow(0);
    }

    /** The same height samples used by movement generate the deck, the
     * landing noses and the sloping treads. Only the bridge is open below. */
    private void terrace(int x,int z,char tier,int road){
        float px=center(x),pz=center(z);
        float a=map.terrain.topAt(x,z,px-2,pz-2),b=map.terrain.topAt(x,z,px-2,pz+2);
        float c=map.terrain.topAt(x,z,px+2,pz+2),d=map.terrain.topAt(x,z,px+2,pz-2);
        if(tier=='B'){
            m.mat(METAL);
            m.box(0,Terrain.DECK-.16f,0,4,.32f,4,IRON);
            for(int i=-3;i<=3;i++){
                m.box(0,Terrain.UNDER-.014f,i*.54f,4,.041f,.18f,SOOT);
                m.box(0,Terrain.DECK+.012f,i*.55f,4,.025f,.49f,i%2==0?SLATE:0x595269);
            }
            for(int sign=-1;sign<=1;sign+=2){
                float edge=sign*1.979f;
                m.box(0,Terrain.DECK-.17f,edge,4,.423f,.09f,SOOT);
                m.glow(.78f);m.box(0,Terrain.DECK-.064f,edge,4,.068f,.12f,GOLD);m.glow(0);
                for(int n=-2;n<=2;n++)
                    m.box(n*.82f,Terrain.DECK-.221f,edge,.10f,.196f,.138f,BRASS);
            }
            return;
        }
        m.mat(ROAD);
        m.quad(-2,a,-2,-2,b,2,2,c,2,2,d,-2,road);
        m.mat(STONE);
        for(int face=0;face<4;face++){
            int nx=x+X[face],nz=z+Z[face];
            if(!passage[nz][nx])continue;
            float mx=px+X[face]*2,mz=pz+Z[face]*2;
            float leftX=mx+Z[face]*2,leftZ=mz-X[face]*2;
            float rightX=mx-Z[face]*2,rightZ=mz+X[face]*2;
            float left=map.terrain.topAt(x,z,leftX,leftZ),right=map.terrain.topAt(x,z,rightX,rightZ);
            float lowLeft=map.terrain.bridge(nx,nz)?0:map.terrain.topAt(nx,nz,leftX,leftZ);
            float lowRight=map.terrain.bridge(nx,nz)?0:map.terrain.topAt(nx,nz,rightX,rightZ);
            if(left<=lowLeft+.001f && right<=lowRight+.001f)continue;
            m.push();m.rotateY(-90*face);
            m.quad(-2,lowLeft,-2,2,lowRight,-2,2,right,-2,-2,left,-2,0x635d79);
            if(left==right){
                m.box(0,left-.14f,-1.99f,4,.28f,.13f,IRON);
                if(!map.terrain.bridge(nx,nz)){
                    m.glow(.8f);
                    m.box(0,left+.014f,-1.93f,3.86f,.03f,.12f,GOLD);
                    for(int i=-2;i<=2;i++)for(int side=-1;side<=1;side+=2)
                        m.rod(i*.73f,left+.024f,-1.76f,i*.73f+.214f*side,left+.024f,-1.48f,.042f,.033f,4,GOLD);
                    m.glow(0);
                }
                for(int s=-1;s<=1;s+=2){
                    m.box(1.71f*s,left*.48f,-1.979f,.275f,left*.95f,.248f,IRON);
                    m.box(1.71f*s,left-.44f,-2.05f,.388f,.171f,.19f,BRASS);
                }
            }
            m.pop();
        }
        if(!Terrain.ramp(tier))return;
        m.mat(METAL);
        if(tier=='E'||tier=='e'||tier=='W'||tier=='w'){
            m.rotateY(tier=='E'||tier=='e'?-90:90);
            float high=max(a,d),low=min(a,d);
            a=high;b=low;
        }
        for(int i=0;i<8;i++){
            float t=i/8f,top=a+(b-a)*t;
            m.rod(-1.86f,top+.014f,-2+4*t,1.86f,top+.014f,-2+4*t,.028f,.028f,4,IRON);
        }
        m.glow(.75f);
        for(int s=-1;s<=1;s+=2){
            m.rod(1.68f*s,a+.047f,-2,1.68f*s,b+.047f,2,.067f,.067f,4,GOLD);
            for(int i=0;i<2;i++) {
                float t=i*.5f+.23f;
                m.rod(0,a+(b-a)*t+.045f,-2+4*t,.69f*s,a+(b-a)*(t+.119f)+.045f,-1.524f+4*t,.07f,.055f,4,GOLD);
            }
        }
        m.glow(0);
    }

    /** Barred light across stone. The fourth channel records a footprint,
     * so the slats remain fixed in the world when the camera moves. */
    private void grilleLight(float x,float z,int face,boolean warm){
        int x0=max(0,(int)((x-5)*RES)),x1=min(w-1,(int)((x+5)*RES));
        int z0=max(0,(int)((z-5)*RES)),z1=min(d-1,(int)((z+5)*RES));
        for(int j=z0;j<=z1;j++)for(int i=x0;i<=x1;i++){
            float dx=(i+.5f)/RES-x,dz=(j+.5f)/RES-z;
            float along=-dx*X[face]-dz*Z[face];
            if(along<.45f || along>4.9f)continue;
            float across=(dx*Z[face]-dz*X[face]+along*(warm?.41f:-.38f))/(1+.072f*along);
            float section=abs(across*3-round(across*3));
            if(section<.17f || abs(across)>1.14f || along>4.93f-.84f*abs(across))continue;
            if(abs(along-2.24f)<.119f || abs(along-3.55f)<.082f)continue;
            lamps[3][i+w*j]=1;
        }
    }

    private void greatBell() {
        m.push();m.translate(0,3.85f,0);
        m.mat(METAL);m.glow(.42f);
        m.rod(0,0,0,0,.36f,0,1.41f,1.18f,14,BRASS);
        m.rod(0,.36f,0,0,1.91f,0,1.18f,.89f,14,0xb05b20);
        m.rod(0,1.91f,0,0,2.22f,0,.89f,.43f,14,BRASS);
        for(int i=0;i<4;i++){
            float y=.39f+i*.423f,r=1.23f-.08f*i;
            m.rod(0,y-.03f,0,0,y+.078f,0,r,r-.015f,14,i%3==0?GOLD:SOOT);
        }
        m.rod(0,-.045f,0,0,.04f,0,1.32f,1.34f,14,SOOT);
        m.rod(0,-.5f,0,0,.07f,0,.203f,.12f,8,BRASS);
        m.glow(1);
        m.rod(0,-.01f,0,0,.07f,0,1.43f,1.48f,14,GOLD);
        for(int i=0;i<7;i++){
            m.push();m.rotateY(i*360f/7);m.translate(0,1.12f,1.14f);m.rotateZ(45);
            m.box(0,0,0,.4f,.4f,.105f,SOOT);
            m.box(0,0,.068f,.226f,.226f,.06f,GOLD);
            m.pop();
        }
        m.glow(0);
        for(int s=-1;s<=1;s+=2)chain(.48f*s,1.97f,0,s*1.93f,2.62f,1.85f,5);
        m.pop();m.mat(PLAIN);
    }

    private void wall(int seed,boolean recess) {
        m.mat(STONE);
        int color=tint(palette.stone(),.94f+.05f*(seed%3));
        m.quad(-2,0,0,2,0,0,2,9.99f,0,-2,9.99f,0,color);
        m.box(0,.22f,.04f,4,.44f,.14f,IRON);
        m.box(0,.45f,.097f,4,.09f,.17f,ASH);
        m.box(0,4.65f,.05f,4,.32f,.24f,IRON);
        m.box(0,4.91f,.1f,4,.19f,.27f,SLATE);
        m.box(0,4.38f,.09f,4,.075f,.14f,BRASS);
        m.box(0,7.65f,.08f,4,.49f,.41f,SOOT);
        // The pilasters use tapering braces instead of thin, repeated grooves.
        m.box(-1.8f,3.99f,.096f,.4f,7.96f,.29f,IRON);
        m.box(-1.8f,2.43f,.235f,.2f,3.33f,.044f,SLATE);
        m.box(-1.78f,.45f,.166f,.51f,.9f,.34f,SOOT);
        m.box(-1.78f,.94f,.189f,.52f,.16f,.28f,SLATE);
        m.box(-1.78f,4.13f,.16f,.56f,.34f,.33f,SOOT);
        m.box(-1.78f,4.04f,.33f,.44f,.128f,.03f,BRASS);
        if(seed%3==0)m.rod(-1.82f,5.4f,.13f,-1.82f,7.4f,.82f,.15f,.29f,4,IRON);
        if(recess)return;
        for(int i=0;i<3;i++){
            float dx=(i-1)*1.12f+.14f;
            float bottom=.6f+(seed>>i*2 & 3)*.25f;
            m.quad(dx-.44f,4.22f,.016f,dx-.44f,bottom,.016f,dx+.56f,bottom+.25f,.016f,
                    dx+.56f,4.22f,.016f,tint(color,.84f+.12f*i));
        }
        m.mat(PLAIN);
    }

    private void lane(int seed) {
        for(int sign=-1;sign<=1;sign+=2){
            m.mat(METAL);
            m.box(sign*1.44f,.008f,0,.42f,.011f,4,SOOT);
            for(int j=-1;j<=1;j++)m.box(sign*1.44f+j*.144f,.013f,0,.051f,.016f,4,SLATE);
            if(seed%3==0)for(int j=0;j<5;j++)
                m.box(sign*1.44f,.03f,j*.8f-1.6f,.43f,.038f,.124f,IRON);
        }
        m.mat(PLAIN);
    }

    private void arch(float z) {
        m.mat(STONE);
        for(int s=-1;s<=1;s+=2){
            m.box(1.84f*s,3.37f,z,.32f,6.6f,.66f,IRON);
            m.box(1.82f*s,4.08f,z,.39f,.4f,.85f,SLATE);
            m.box(1.82f*s,4.26f,z,.41f,.12f,.88f,BRASS);
            m.rod(1.85f*s,4.4f,z,1.23f*s,5.68f,z,.34f,.46f,6,SLATE);
            m.rod(1.23f*s,5.68f,z,0,6.2f,z,.46f,.52f,6,SLATE);
            m.rod(1.73f*s,4.34f,z+.35f,1.07f*s,5.44f,z+.35f,.073f,.073f,4,BRASS);
            m.rod(1.07f*s,5.44f,z+.35f,0,5.97f,z+.35f,.073f,.073f,4,BRASS);
        }
        m.box(0,7.4f,z,4,1.8f,.56f,IRON);
        m.push();m.translate(0,6.1f,z);m.rotateZ(45);
        m.box(0,0,0,.68f,.68f,.91f,BRASS);
        m.box(0,0,0,.45f,.45f,.95f,SOOT);
        m.pop();m.mat(PLAIN);
    }

    /** A luminous disc behind the upper guard separates its horns and
     * sidearm from the masonry when aiming from the very bottom of a ramp. */
    private void moonWindow() {
        m.push();m.translate(.08f,2.16f,.071f);
        m.mat(METAL);
        m.rod(0,0,-.03f,0,0,.01f,1.68f,1.52f,16,SOOT);
        m.glow(.88f);
        m.rod(0,0,.02f,0,0,.03f,1.48f,1.48f,16,0x5dceff);
        for(int i=0;i<12;i++){
            m.rotateZ(30);
            m.tri(0,1.41f,.05f,-.32f,1.37f,.05f,0,.71f,.05f,0x2475c4);
        }
        m.ring(0,0,.06f,1.47f,.05f,16,0xdefbff);
        m.glow(0);
        m.ring(0,0,.085f,1.56f,.075f,16,BRASS);
        for(int s=-1;s<=1;s+=2){
            for(int i=0;i<2;i++){
                float x=(.98f+i*.25f)*s;
                float h=(float)sqrt(1.49f*1.49f-x*x);
                m.box(x,0,.14f,.073f,h*2,.14f,SOOT);
            }
            m.box(1.59f*s,0,.17f,.23f,3.28f,.19f,IRON);
            m.box(1.59f*s,0,.18f,.29f,.19f,.213f,BRASS);
        }
        m.pop();m.mat(PLAIN);
    }

    /** The grilled alcoves are inset in the wall. The backing is opaque to shots. */
    private void window(boolean warm) {
        m.mat(PLAIN);
        m.box(0,2.04f,.027f,2.82f,3.01f,.04f,SOOT);
        int high=warm?0xffbc33:0x76f5fe;
        int low=warm?0xb12623:0x17609f;
        m.glow(.9f);
        m.quad(-1.15f,.82f,.059f,1.15f,.82f,.059f,1.15f,2.84f,.059f,-1.15f,2.84f,.059f,low);
        m.quad(-1.15f,2.84f,.059f,1.15f,2.84f,.059f,.84f,3.36f,.059f,-.84f,3.36f,.059f,low);
        m.tri(-.84f,3.36f,.059f,.84f,3.36f,.059f,0,3.92f,.059f,low);
        m.tri(-1.15f,3.12f,.088f,.96f,2.7f,.088f,-1.15f,1.75f,.088f,high);
        m.tri(-.81f,3.31f,.088f,1.08f,3.07f,.088f,.26f,3.56f,.088f,high);
        for(int k=-3;k<=3;k++) {
            float h=1.12f-abs(k)*.076f;
            m.tri(k*.31f-.18f,.82f,.095f,k*.31f+.19f,.82f,.095f,k*.31f+.1f,.8f+h,.095f,SOOT);
        }
        m.glow(0);
        m.mat(METAL);
        for(int k=-3;k<=3;k++) {
            float h=3.12f-.18f*abs(k);
            m.box(k*.333f,.73f+h*.5f,.132f,.121f,h,.14f,SOOT);
            m.box(k*.333f+.065f,.73f+h*.5f,.139f,.023f,h,.1f,low);
        }
        m.box(0,1.42f,.19f,2.36f,.14f,.09f,IRON);
        m.box(0,2.61f,.19f,2.36f,.122f,.09f,SOOT);
        for(int s=-1;s<=1;s+=2) {
            m.box(1.29f*s,1.82f,.15f,.32f,2.76f,.28f,SLATE);
            m.rod(1.29f*s,3.05f,.15f,.86f*s,3.49f,.15f,.186f,.222f,5,SLATE);
            m.rod(.86f*s,3.49f,.15f,0,4.06f,.15f,.222f,.16f,5,ASH);
        }
        m.box(0,.62f,.18f,2.94f,.33f,.27f,IRON);
        m.box(0,.817f,.24f,2.92f,.078f,.16f,ASH);
        m.mat(PLAIN);
    }

    private void brazier(int seed) {
        m.mat(METAL);
        m.box(0,1.54f,.087f,.48f,1.73f,.15f,SOOT);
        m.rod(0,1.44f,.15f,0,2.02f,.36f,.17f,.34f,6,IRON);
        m.rod(0,2.02f,.36f,0,2.24f,.36f,.32f,.54f,8,SOOT);
        m.rod(0,2.24f,.36f,0,2.3f,.36f,.56f,.56f,8,BRASS);
        m.rod(0,2.3f,.36f,0,2.4f,.36f,.56f,.46f,8,IRON);
        m.mat(FLAME);m.glow(1);
        for(int k=-1;k<=1;k++){
            float x=.255f*k;
            float h=3.53f-.53f*abs(k)+(seed%3)*.08f;
            m.rod(x,2.35f,.39f,x+.13f,h,.369f,.224f,.01f,4,LAVA);
            m.rod(x,2.36f,.478f,x-.054f,h-.27f,.48f,.168f,.016f,5,0xff9b22);
        }
        m.rod(0,2.4f,.568f,-.11f,2.96f,.55f,.212f,0,5,0xfff190);
        for(int i=0;i<6;i++) {
            float x=((seed>>(i*2))%5-2)*.134f;
            float y=2.88f+i*.21f;
            m.tri(x,y,.444f,x+.048f,y+.087f,.41f,x-.03f,y+.168f,.44f,i%2==0?GOLD:LAVA);
        }
        m.mat(PLAIN);m.glow(0);
    }

    private void chain(float x,float y,float z,float a,float b,float c,int n){
        m.mat(METAL);
        for(int i=0;i<n;i++){
            float t=(i+.5f)/n;
            m.push();m.translate(x+(a-x)*t,y+(b-y)*t,z+(c-z)*t);
            m.rotateZ((float)-toDegrees(atan2(a-x,b-y)));
            m.rotateX((float)toDegrees(atan2(c-z,hypot(a-x,b-y))));
            m.rotateY((i&1)==0?14:88);
            float gap=(float)sqrt(sq(a-x)+sq(b-y)+sq(c-z))/n;
            m.scale(.64f,gap*2.03f,.64f);
            m.ring(0,0,0,.32f,.104f,6,i%2==0?IRON:SOOT);
            m.pop();
        }
        m.mat(PLAIN);
    }

    private void chains(int id) {
        int s=(id&2)-1;
        chain(1.33f*s,4.08f,.31f,0,2,.3f,5);
        chain(0,2,.3f,-1.45f*s,3.43f,.28f,4);
        m.push();m.translate(0,1.68f,.22f);m.rotateZ(-15);
        m.ring(0,0,0,.32f,.114f,10,SOOT);
        m.ring(0,0,.03f,.27f,.04f,10,BRASS);
        m.pop();
    }

    private void flag(int seed) {
        m.mat(METAL);
        m.box(0,4.05f,.28f,2.44f,.076f,.13f,BRASS);
        m.mat(CLOTH);
        int r=(seed&1)==0?BLOOD:0xb22535;
        m.quad(-.88f,4,.24f,.88f,4,.24f,.87f,1.24f,.2f,-.84f,1.13f,.21f,r);
        m.tri(-.84f,1.13f,.21f,.18f,1.34f,.24f,-.74f,.57f,.22f,r);
        m.tri(.09f,1.39f,.24f,.87f,1.24f,.2f,.73f,.72f,.22f,r);
        m.mat(PLAIN);m.glow(.28f);
        m.ring(0,2.52f,.279f,.63f,.063f,4,0xffd780);
        m.ring(0,2.52f,.286f,.36f,.09f,10,SOOT);
        m.box(0,1.92f,.27f,.081f,1.52f,.028f,0xffb72e);
        m.glow(0);
    }

    private void chandelier(float y) {
        m.mat(METAL);
        for(int i=0;i<8;i++){
            m.push();m.translate(0,y,0);m.rotateY(i*45);
            m.box(0,0,1.57f,1.32f,.24f,.23f,SOOT);
            m.box(0,-.117f,1.67f,1.35f,.056f,.072f,BRASS);
            if((i&1)==0)chain(0,0,1.54f,0,3.66f,.28f,7);
            m.glow(.91f);
            m.rod(0,.01f,1.57f,0,.65f,1.57f,.13f,.02f,5,palette.leaf());
            m.glow(0);m.pop();
        }
        m.mat(PLAIN);
    }

    private void sigil(int color,float r) {
        m.push();m.translate(0,.023f,0);m.rotateX(-90);m.rotateZ(22.5f);
        m.mat(PLAIN);m.ring(0,0,0,r,r,8,IRON);
        m.glow(.5f);m.ring(0,0,.004f,r,.038f,8,color);
        m.rotateZ(22.5f);
        m.ring(0,0,.006f,r*.84f,.052f,4,color);
        m.glow(0);m.pop();
    }

    /** Bone, obsidian, gold leaf. The keyhole over each well faces the spawn. */
    private void mask() {
        m.push();m.translate(0,3.68f,.118f);m.scale(.83f,.83f,.24f);
        m.mat(PLAIN);
        m.glow(.86f);m.ring(0,0,0,2.36f,.203f,24,0xff5918);
        m.ring(0,0,.024f,2.1f,.045f,24,0xffc733);
        for(int i=0;i<12;i++){
            m.rotateZ(30);
            m.tri(-.28f,2.28f,.02f,0,2.95f,.02f,.28f,2.28f,.02f,0xff5413);
        }
        m.glow(0);
        m.ring(0,0,.04f,1.75f,1.75f,10,SOOT);
        for(int side=-1;side<=1;side+=2) {
            m.push();m.scale(side,1,1);
            m.mat(METAL);
            m.rod(.8f,.66f,.16f,1.55f,1.28f,.44f,.44f,.32f,5,0xdda151);
            m.rod(1.55f,1.28f,.44f,1.92f,2.44f,.63f,.32f,.01f,5,0xffdd96);
            m.mat(PLAIN);
            m.tri(0,1.31f,.5f,1.29f,.72f,.26f,0,.05f,.7f,0xffefd0);
            m.tri(1.29f,.72f,.26f,1.04f,.01f,.41f,0,.05f,.7f,0xe2c19d);
            m.tri(1.34f,.06f,.36f,.35f,-.54f,.56f,.73f,-.72f,.39f,0xffd88e);
            m.tri(.73f,-.72f,.39f,.35f,-.54f,.56f,.43f,-1.15f,.38f,IVORY);
            m.tri(.04f,-.48f,.46f,.57f,-1.15f,.21f,0,-1.44f,.32f,0xd6ae76);
            m.tri(0,.49f,.74f,.25f,-.5f,.68f,0,-.56f,.79f,0xffd282);
            m.tri(0,.33f,.75f,.43f,.82f,.55f,.88f,.76f,.43f,0xc81a14);
            m.glow(.99f);
            m.tri(.19f,-.23f,.64f,1.06f,.03f,.56f,.64f,-.34f,.61f,0xff4700);
            m.tri(.32f,-.21f,.66f,.83f,-.06f,.62f,.54f,-.25f,.68f,0xffff63);
            m.glow(0);m.pop();
        }
        m.glow(.94f);m.ring(0,.83f,.73f,.21f,.21f,4,LAVA);m.glow(0);
        m.pop();
    }

    private void obstacle(char c) {
        m.mat(STONE);
        if(c=='^'){
            m.mat(METAL);m.box(0,.024f,0,3.84f,.05f,3.84f,SOOT);
            m.glow(1);
            for(int n=-1;n<=1;n++)for(int s=-1;s<=1;s+=2)
                m.rod(0,.09f,n-.34f,s*1.14f,.09f,n+.19f,.08f,.08f,4,GOLD);
        } else {
            float y=c=='c'?CEILING:0,h=c=='c'?5.02f:top(c);
            m.box(0,y+h*.5f,0,4,h,4,SLATE);
            m.mat(METAL);
            m.box(0,y+(c=='c'?.18f:h-.18f),0,4.004f,.36f,4.004f,IRON);
            m.glow(.91f);
            m.box(0,y+(c=='c'?.09f:h-.09f),0,4.014f,.082f,4.014f,c=='c'?PURPLE:GOLD);
            for(int k=-1;k<=1;k++) for(int s=-1;s<=1;s+=2)for(int n=-1;n<=1;n+=2){
                float yy=c=='c'?y+.53f:h-.42f;
                m.rod(k,yy,n*2.02f,k+s*.32f,yy+(c=='c'?.21f:-.21f),n*2.02f,.05f,.05f,4,c=='c'?PURPLE:GOLD);
            }
        }
        m.glow(0);m.mat(PLAIN);
    }

    /** Seal count and collision update on the same tick. The gate then folds
     * up above head height, leaving the two banks of bronze teeth overhead. */
    static void bars(InkMesh m,Run run) {
        Maze map=run.maze;
        for(int i=0;i<map.locks.size();i++) {
            Maze.Lock lock=map.locks.get(i);
            Point p=lock.cell();
            int tick=run.chainMoves.unlocked[i];
            float t=tick==0?0:min(1,(run.ticks-tick)/29f);
            float rise=tick==0?0:2.32f+(2-t)*t*3.15f;
            m.push();m.translate(p.x(),map.deck(p),p.z());
            if(map.at(p.col()-1,p.row())!='#')m.rotateY(90);
            m.mat(STONE);
            m.box(0,7.75f,0,4,4.55f,3.98f,IRON);
            for(int side=-1;side<=1;side+=2) {
                m.box(side*1.91f,2.76f,0,.183f,5.52f,4,IRON);
                m.box(side*1.88f,.42f,0,.26f,.84f,3.89f,SLATE);
            }
            // A locked tile blocks its entire four-metre depth. Both faces
            // get a grate so the player meets the visible lock from either side.
            m.mat(METAL);
            for(int side=-1;side<=1;side+=2) {
                m.push();
                if(side<0)m.rotateY(180);
                m.translate(0,0,1.865f);
                m.box(0,.016f,0,3.95f,.029f,.28f,BRASS);
                m.box(0,5.52f,0,3.95f,.58f,.28f,SOOT);
                m.box(0,5.39f,.05f,3.96f,.069f,.27f,BRASS);
                m.translate(0,rise,0);
                for(int k=-4;k<=4;k++) {
                    m.box(k*.414f,3.06f,0,.122f,5.18f,.128f,SOOT);
                    m.rod(k*.414f,.01f,0,k*.414f,.56f,0,.001f,.168f,4,BRASS);
                    m.box(k*.414f,.65f,0,.182f,.137f,.19f,SLATE);
                }
                for(int k=0;k<3;k++)m.box(0,.64f+k*2.19f,0,3.86f,.172f,.17f,IRON);
                m.box(0,1.69f,0,3.86f,.38f,.175f,SOOT);
                m.box(0,1.69f,.045f,.78f+lock.cost()*.43f,.68f,.171f,BRASS);
                m.box(0,1.69f,.054f,.67f+lock.cost()*.43f,.58f,.18f,SOOT);
                for(int k=0;k<lock.cost();k++) {
                    float x=(k-(lock.cost()-1)*.5f)*.45f;
                    m.push();m.translate(x,1.69f,.142f);m.rotateZ(45);
                    m.box(0,0,0,.297f,.297f,.048f,BRASS);
                    m.glow(.94f);m.box(0,0,0,.226f,.226f,.062f,k<run.count?MINT:FIRE);m.glow(0);
                    m.pop();
                }
                m.pop();
            }
            m.pop();m.mat(PLAIN);
        }
    }

    /** Loosely bound planks are destructible. Iron portcullises use solid
     * vertical teeth and a seal count. Their silhouettes remain distinct. */
    static void barricade(InkMesh m,Maze map,Point p) {
        m.push();m.translate(p.x(),map.deck(p)+1.4f,p.z());
        m.mat(WOOD);
        m.box(0,0,0,3.98f,2.78f,3.98f,SOOT);
        for(int face=0;face<4;face++){
            m.rotateY(90);
            m.push();m.translate(0,0,1.966f);
            m.mat(WOOD);
            for(int i=-4;i<=4;i++){
                m.push();
                m.translate(i*.435f,0,0);
                m.rotateZ(i%2==0?1.4f:-.8f);
                m.box(0,0,0,.408f,2.74f,.12f,i%2==0?0x9e4625:0x63334a);
                m.tri(-.13f,-1.35f,.062f,-.056f,-1.35f,.062f,-.09f,.49f,.062f,SOOT);
                m.pop();
            }
            m.mat(METAL);
            for(int side=-1;side<=1;side+=2){
                m.box(0,1.156f*side,.041f,3.965f,.251f,.156f,IRON);
                m.box(0,1.06f*side,.119f,3.964f,.049f,.022f,BRASS);
                for(int j=-2;j<=2;j++)m.box(.85f*j,1.17f*side,.12f,.088f,.088f,.049f,GOLD);
                m.push();m.rotateZ(31*side);
                m.box(0,0,.139f,3.91f,.39f,.163f,SOOT);
                m.glow(.74f);
                m.box(0,0,.18f,3.86f,.292f,.119f,0xff902b);
                m.glow(0);
                for(int i=-3;i<=3;i++){
                    m.push();m.translate(i*.51f,0,.245f);m.rotateZ(-27);
                    m.box(0,0,0,.134f,.348f,.02f,SOOT);
                    m.pop();
                }
                m.pop();
            }
            m.rod(0,0,.201f,0,0,.287f,.594f,.532f,8,BRASS);
            m.rod(0,0,.286f,0,0,.31f,.491f,.491f,8,SOOT);
            m.glow(1);
            m.tri(-.22f,-.04f,.325f,.094f,.412f,.325f,.054f,-.066f,.325f,0xffe478);
            m.tri(.235f,.062f,.328f,-.14f,-.435f,.328f,-.06f,.117f,.328f,0xffe478);
            m.glow(0);
            m.pop();
        }
        m.mat(PLAIN);m.pop();
    }
}

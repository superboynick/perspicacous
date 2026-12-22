package bell.render;

import bell.game.Maze;
import bell.game.Stage;
import java.util.Random;
import java.util.function.Consumer;

import static bell.game.Maze.*;
import static bell.render.InkMesh.*;
import static bell.render.Palette.*;
import static java.lang.Math.*;

/** Stage-specific street details. The starting street acts as a recognizable
 * landmark when a player circles back. None of these pieces occupy the road. */
final class DistrictArt {
    private final InkMesh m;
    private final Stage stage;
    private final Maze maze;
    private final Random random;
    private final boolean bloom;
    private final Palette p;

    DistrictArt(InkMesh mesh,Maze maze,Stage stage) {
        m=mesh;
        this.maze=maze;
        this.stage=stage;
        p=Palette.of(stage);
        bloom=stage==Stage.BLOOM;
        random=new Random(890021+stage.ordinal()*32177L);
    }

    private float between(float a,float b){return a+random.nextFloat()*(b-a);}

    void draw(Consumer<InkMesh> flush) {
        float start=maze.start.x(),z=maze.start.z();
        for(int row=1;row<maze.depth-1;row++) {
            for(int col=1;col<maze.width-1;col++) {
                if(maze.at(col,row)!='#') continue;
                boolean west=maze.at(col-1,row)!='#',east=maze.at(col+1,row)!='#';
                if(!west&&!east) continue;
                float x=center(col),y=center(row);
                if(abs(x-start)<21 && abs(y-z)<18)continue;
                int side=(east&&!west || east&&west&&random.nextBoolean())?1:-1;
                m.push();m.translate(x,0,y);m.scale(side,1,1);
                float dice=random.nextFloat();
                switch(stage) {
                    case THRESHOLD,BLOOM -> {
                        if(dice<(bloom?.18f:.12f))branch(between(.57f,.91f));
                    }
                    case SNOW -> {if(dice<.24f) bamboo(between(.7f,1.15f));}
                    case MARKET -> {if(dice<.29f) stall(between(.68f,.95f));}
                    case FOUNDRY -> {if(dice<.28f) chimney(between(7,17));}
                    case ECLIPSE -> {if(dice<.19f) standard(between(.72f,1.12f));}
                }
                m.pop();
            }
            if(row%6==0) flush.accept(m);
        }
        flush.accept(m);
        // The north-facing entrance. Use the actual left and right walls as
        // anchor points rather than assuming all six streets have equal width.
        int startCol=maze.start.col(),startRow=maze.start.row();
        switch(stage){
            case THRESHOLD -> {
                grow(startCol,startRow-2,-1,1.12f);
                grow(startCol,startRow-3,1,.80f);
            }
            case SNOW -> {
                for(int d=1;d<=5;d++){
                    grow(startCol,startRow-d,-1,between(.86f,1.21f));
                    if(d%2==0)grow(startCol,startRow-d,1,between(.82f,1.17f));
                }
            }
            case MARKET -> {
                for(int i=0;i<3;i++) arcade(start,z-8.8f-3.72f*i,i);
                grow(startCol,startRow-3,-1,.89f);
                grow(startCol,startRow-3,1,.87f);
            }
            case FOUNDRY -> {
                grow(startCol,startRow-2,-1,1.27f);
                grow(startCol,startRow-3,1,1.04f);
                pipes(start,z-9.19f);
            }
            case BLOOM -> {
                grow(startCol,startRow-2,1,1.14f);
                grow(startCol,startRow-3,-1,.88f);
                grow(startCol,startRow-3,1,.93f);
            }
            case ECLIPSE -> {
                grow(startCol,startRow-3,1,1.32f);
                grow(startCol,startRow-2,-1,1.29f);
                bells(start,z-11.4f);
            }
        }
        flush.accept(m);
        scatter();
        flush.accept(m);
    }

    private void grow(int col,int row,int side,float scale) {
        int x=col;
        while(x>0 && x<maze.width-1 && maze.at(x,row)!='#') x+=side;
        m.push();m.translate(center(x),0,center(row));m.scale(-side,1,1);
        switch(stage) {
            case SNOW -> bamboo(scale);
            case THRESHOLD, BLOOM -> branch(scale);
            case MARKET -> stall(scale);
            case FOUNDRY -> chimney(scale*13);
            case ECLIPSE -> standard(scale);
        }
        m.pop();
    }

    /** Large branch strokes, flattened crowns, then small lobed leaf shapes.
     * Leave a dark underside as a graphic silhouette against a pale sky. */
    private void branch(float s) {
        m.push();m.translate(-.38f,5.01f,.32f);m.scale(s,s,s);
        int wood=bloom?0x3a1830:0x381121;
        m.mat(WOOD);
        m.rod(-.34f,-2,-.42f,.16f,1.18f,.07f,.51f,.36f,7,wood);
        m.rod(.16f,1.1f,.07f,2.01f,1.5f,-.25f,.38f,.25f,6,wood);
        m.rod(1.9f,1.48f,-.25f,3.75f,1.19f,.11f,.26f,.17f,6,wood);
        m.rod(3.71f,1.18f,.11f,5.21f,1.54f,.37f,.17f,.077f,5,wood);
        m.rod(1.06f,1.34f,-.08f,2.27f,3.44f,-.91f,.24f,.068f,6,wood);
        m.rod(.3f,1.1f,.01f,-1.62f,2.78f,.4f,.21f,.046f,5,wood);
        for(int i=0;i<8;i++){
            float ax=i<2?.36f:1.93f+(i-2)*.57f;
            float x=between(.59f,2.04f)+ax;
            float y=between(1.42f,3.2f);
            float z=between(-2.64f,1.91f);
            float jx=(x+ax)*.5f,jy=(y+1.05f)*.49f;
            m.mat(WOOD);
            m.rod(ax,1.38f,.02f,jx,jy,z*.52f,.113f,.077f,5,wood);
            m.rod(jx,jy,z*.52f,x,y,z,.091f,.03f,5,wood);
            cluster(x,y,z,between(.67f,1.43f));
            if((i&1)==0)cluster(jx,jy+.21f,z*.52f,between(.52f,.89f));
        }
        cluster(.05f,3.62f,-.51f,2.23f);
        cluster(2.32f,3.38f,-.62f,2.3f);
        cluster(4.55f,3.03f,.82f,1.77f);
        m.pop();m.mat(PLAIN);
    }

    private void cluster(float x,float y,float z,float r) {
        int light=bloom?0xffbdca:0xff6c16;
        int mid=bloom?0xf7659e:0xeb2c13;
        int dark=bloom?0xb32b59:0x931123;
        m.push();
        m.translate(x,y,z);
        m.scale(r,r*.86f,r);
        m.mat(LEAF);
        m.rod(.08f,-.48f,0,-.17f,-.16f,0,.58f,1.08f,6,dark);
        m.rod(-.16f,-.16f,0,.12f,.32f,.03f,1.1f,.73f,7,mid);
        m.rod(.12f,.32f,.03f,-.2f,.54f,.09f,.74f,.43f,7,light);
        for(int i=0;i<21;i++){
            float angle=(float)(i*2*PI/21);
            float a=(float)cos(angle)*between(.77f,1.3f);
            float b=(float)sin(angle)*between(.77f,1.3f);
            float h=between(-.48f,.49f);
            float k=between(.18f,.35f);
            int color=tint(h>.18f?light:h<-.32f?dark:mid,between(.78f,1.2f));
            m.tri(a*.74f,h+.15f,b*.74f,a+b*k,h-.13f,b-a*k,a*1.19f,h-.19f,b*1.31f,color);
            m.tri(a*.74f,h+.15f,b*.74f,a-b*k,h-.09f,b+a*k,a*1.25f,h-.07f,b*1.14f,color);
            if(i%2==1)leaf(a,h-.33f,b,k,angle,color);
        }
        m.pop();
    }

    private void leaf(float x,float y,float z,float r,float angle,int rgb) {
        float u=(float)cos(angle)*r,v=(float)sin(angle)*r;
        m.tri(x-u,y,z-v,x,y+r*.57f,z,x+u,y-r*.65f,z+v,rgb);
        m.tri(x+v,y+r*.1f,z-u,x,y+r*.57f,z,x-v,y-r*.49f,z+u,rgb);
        m.tri(x-v*.65f,y+r*.18f,z+u*.65f,x+v*.6f,y+r*.31f,z-u*.6f,x,y-r*1.1f,z,rgb);
    }

    private void bamboo(float scale) {
        m.push();m.translate(.35f,5.1f,0);m.scale(scale,scale,scale);
        for(int i=0;i<9;i++){
            float x=between(-1.29f,1.53f),z=between(-1.63f,1.55f),h=between(2.8f,8.4f);
            float lean=between(-1.61f,3.6f);
            int c=i%3==0?0x2aa18f:0x164b52;
            m.mat(WOOD);
            m.rod(x,-.83f,z,x+lean,h,z+.08f,.087f,.047f,6,c);
            int n=(int)(h*1.42f);
            for(int k=1;k<n;k++){
                float r=k/(float)n,ax=x+lean*r,y=h*r;
                m.mat(PLAIN);
                m.rod(ax,y-.055f,z+.05f,ax,y,z+.05f,.103f,.115f,5,0x152b48);
                if(random.nextFloat()<.35f) continue;
                float mid=ax+(k%2==0?1:-1)*between(.52f,1.64f);
                m.rod(ax,y,z+.05f,mid,y+.31f,z-.18f,.036f,.021f,4,0x133b4c);
                m.mat(LEAF);
                for(int j=0;j<7;j++) {
                    float f=j/7f,b=ax+(mid-ax)*f;
                    float tip=b+between(-.8f,.79f);
                    int color=j%4==0?0xd6f7ff:j%2==0?0x30866e:0x095d62;
                    m.tri(b,y+.3f*f,z-.21f*f,b+.09f,y+.3f*f+.075f,z-.21f*f,
                            tip,y+between(-.44f,.74f),z+between(-.81f,.62f),color);
                }
            }
        }
        m.mat(PLAIN);m.pop();
    }

    private void stall(float scale) {
        m.push();m.translate(2,4.32f,0);m.scale(scale,scale,scale);
        m.mat(CLOTH);
        for(int i=0;i<7;i++) {
            float z=i*.55f-1.92f;
            int color=i%2==0?0xab1039:0xee372f;
            m.quad(0,0,z,1.42f,-.58f,z,1.42f,-.58f,z+.55f,0,0,z+.55f,color);
            m.quad(1.42f,-.58f,z,1.33f,-.96f,z,1.33f,-.97f,z+.53f,1.42f,-.58f,z+.53f,color);
            m.quad(1.34f,-.89f,z,1.335f,-.93f,z,1.335f,-.93f,z+.53f,1.34f,-.89f,z+.53f,GOLD);
        }
        m.mat(PLAIN);
        m.rod(1.44f,-.6f,-2,1.44f,-.6f,2,.058f,.058f,5,INK);
        m.pop();
    }

    private void arcade(float x,float z,int tier) {
        m.push();m.translate(x,0,z);
        float step=1.91f;
        for(int i=-8;i<=8;i++){
            float a=i*step,y=5.55f+abs(i)*.42f+tier*.32f;
            float b=a+step,y2=5.55f+abs(i+1)*.42f+tier*.32f;
            m.rod(a,y,.026f*i,b,y2,.026f*(i+1),.036f,.036f,4,INK);
            if((i+tier)%2==0) {
                float h=y-.68f;
                m.rod(a,y,.026f*i,a,h,.026f*i,.03f,.03f,4,DARK);
                int glow=i%3==0?0xffae3c:0xfc372a;
                m.glow(.97f);
                m.rod(a,h-.41f,.026f*i,a,h+.39f,.026f*i,.4f,.4f,8,glow);
                m.glow(0);
                for(int sign=-1;sign<=1;sign+=2){
                    m.rod(a,h+.38f*sign,.026f*i,a,h+.52f*sign,.026f*i,.401f,.28f,8,0x99142f);
                    m.rod(a,h+.48f*sign,.026f*i,a,h+.55f*sign,.026f*i,.29f,.29f,8,INK);
                }
                m.rod(a,h-.48f,.026f*i,a-.11f,h-.91f,.026f*i,.033f,.045f,4,GOLD);
            }
        }
        m.pop();
    }

    private void chimney(float height) {
        m.mat(METAL);
        m.rod(0,3,0,.46f,height,0,1.34f,.85f,10,0x523047);
        for(int y=-3;y<=0;y++){
            float h=height+y;
            m.rod(.37f,h,0,.37f,h+.25f,0,1.26f,1.26f,10,INK);
            m.glow(.86f);
            m.rod(.38f,h+.22f,0,.38f,h+.28f,0,1.06f,1.06f,10,0xff802e);
            m.glow(0);
        }
        m.mat(PLAIN);
    }

    private void pipes(float start,float z){
        m.push();m.translate(start,6.64f,z);
        for(int k=0;k<2;k++){
            float h=k*1.12f;
            m.mat(METAL);
            m.rod(-12,h,0,13,h,0,.44f,.44f,9,k==0?0x9e441e:0x653446);
            for(int i=-5;i<=5;i++){
                float x=i*2.21f;
                m.rod(x,h,0,x+.2f,h,0,.54f,.54f,9,DARK);
                m.glow(.96f);
                m.rod(x+.01f,h,0,x+.078f,h,0,.56f,.56f,9,0xffbd28);
                m.glow(0);
            }
        }
        m.mat(PLAIN);
        for(int s=-1;s<=1;s+=2) {
            float x=7.66f*s;
            m.rod(x,4.79f,0,x,8.4f,0,.27f,.27f,7,0x242131);
            m.rod(x-1.6f*s,6.51f,0,x,4.92f,0,.18f,.18f,6,0x692635);
        }
        m.pop();
    }

    private void standard(float scale) {
        m.push();m.translate(0,4.95f,0);m.scale(scale,scale,scale);
        m.rod(.82f,-.9f,0,1.15f,6.17f,0,.14f,.063f,5,INK);
        m.rod(1.1f,5.63f,0,4.1f,5.33f,.22f,.097f,.075f,6,GOLD);
        m.mat(CLOTH);
        for(int i=0;i<6;i++){
            float x=1.28f+i*.41f;
            float y=between(-1.3f,.98f);
            int c=tint(0x991233,between(.61f,1.21f));
            m.quad(x,5.58f,.11f,x+.41f,5.54f,.14f,x+.41f,.94f,-.38f,x,1,-.38f,c);
            m.tri(x,1,-.38f,x+.4f,.94f,-.38f,x+.21f,y,-.67f,c);
        }
        m.mat(PLAIN);
        m.rotateX(6);
        m.glow(.8f);
        m.ring(2.51f,3.37f,-.39f,.81f,.12f,14,GOLD);
        m.glow(0);m.pop();
    }

    private void bells(float x,float z) {
        m.push();m.translate(x,0,z);
        for(int i=-19;i<19;i++){
            float a=i*.81f,h=5.51f+abs(i)*.25f;
            m.rod(a,h,0,a+.81f,5.51f+abs(i+1)*.25f,0,.075f,.075f,5,BLACK);
            if(i%6!=0)continue;
            float y=h-1.06f;
            m.rod(a,h,0,a,y,0,.061f,.061f,5,GOLD);
            m.rod(a,y-.71f,0,a,y+.18f,0,.61f,.31f,7,0x8b4832);
            m.rod(a,y-.81f,0,a,y-.72f,0,.7f,.59f,7,GOLD);
            m.rod(a,y-1.13f,0,a,y,0,.083f,.083f,5,INK);
        }
        m.pop();
    }

    private void scatter() {
        if(stage!=Stage.THRESHOLD&&!bloom&&! (stage==Stage.SNOW))return;
        m.mat(PLAIN);
        for(int row=1;row<maze.depth-1;row++)for(int col=1;col<maze.width-1;col++){
            if(!walkable(maze.at(col,row)))continue;
            boolean wall=maze.at(col-1,row)=='#'||maze.at(col+1,row)=='#';
            if(random.nextFloat()>(wall?.82f:.27f))continue;
            float x=center(col)+between(-1.38f,1.38f),z=center(row)+between(-1.24f,1.27f);
            int amount=wall?16:6;
            for(int j=0;j<amount;j++){
                float a=x+between(-.84f,.85f),b=z+between(-.58f,.57f);
                float r=between(.035f,.14f);
                float ang=between(-3,3),t=r*(float)cos(ang),u=r*(float)sin(ang);
                int base=stage==Stage.SNOW?0x78a9ab:bloom?0xff84a3:j%3==2?0xfdab27:p.leaf();
                m.tri(a-t,.012f,b-u,a+t,.016f,b+u,a+u,.024f,b-t,tint(base,between(.67f,1.16f)));
            }
        }
        m.mat(PLAIN);
    }
}

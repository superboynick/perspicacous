package bell;

import bell.game.Maze;
import bell.game.Run;
import bell.ui.Canvas;
import bell.workshop.Challenges;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** Three challenge posters. Coordinates and pointer tests use Canvas design units. */
final class ChallengeMenu {
    private static final int X=36, STEP=516, WIDTH=496, TOP=124, BOTTOM=778;
    private static final int BACK_X=1364, BACK_Y=31, BACK_W=200, BACK_H=56;
    private static final int KEY_X=555, KEY_Y=37, KEY_STEP=60, KEY_SIZE=43, SKEW=9;
    private static final int INK=0x0e1020, SLATE=0x242739, CORAL=0xff6543;
    private static final int[] COLORS={CORAL, ICE, GOLD};
    private static final String[] KEYS={"1","2","3"};
    private static final String[] NUMBERS={"01","02","03"};
    private static final String[] TITLES={"Keyhole","Fork","Skyline"};
    private static final String[] NAMES={"钥匙孔","岔路","天际线"};
    private static final String[] TASKS={"Use only dash and fire.","Beat 4.808 s in both seal orders.","Knock down both guards. No shots."};
    private static final String[] GOALS={"只用冲刺和射击","两种封印顺序都跑进 4.808 秒","一枪不开，撞倒两名守卫"};
    private final Workshop a;
    private final Canvas c;
    private final MapBoard tiles;
    private final Maze[] maps=new Maze[3];
    private final String[] times=new String[3];

    ChallengeMenu(Workshop a, Canvas c){
        this.a=a;
        this.c=c;
        tiles=new MapBoard(c);
        for(int i=0;i<maps.length;i++){
            maps[i]=new Maze(Challenges.source(i));
            var replay=Challenges.expert(0,i);
            times[i]=replay==null?"--:--.---":Catalog.time(replay.ticks()/(double)Run.HZ);
        }
    }

    int at(float x,float y){
        if(x>=BACK_X && x<BACK_X+BACK_W && y>=BACK_Y && y<BACK_Y+BACK_H)return 3;
        if(y>=KEY_Y && y<KEY_Y+KEY_SIZE){
            float slant=SKEW*(1-(y-KEY_Y)/KEY_SIZE);
            for(int i=0;i<3;i++){
                float left=KEY_X+i*KEY_STEP+slant;
                if(x>=left && x<left+KEY_SIZE)return i;
            }
        }
        if(y>=TOP && y<BOTTOM){
            for(int i=0;i<3;i++){
                int left=X+STEP*i;
                if(x>=left && x<left+WIDTH)return i;
            }
        }
        return -1;
    }

    void draw(){
        int hot=at(a.mx,a.my);
        c.fill(BLACK,1);
        for(int i=0;i<3;i++)c.slash(X+13*i,34,8,46,14,Catalog.ACCENTS[i],1);
        c.title("CUTLINE",90,57,46,WHITE);
        c.slash(279,31,222,52,12,CORAL,1);
        c.text(LABEL,a.t("EXPERT MAPS","三封挑战书"),396,57,25,BLACK,MID,198);
        for(int i=0;i<3;i++){
            int x=KEY_X+KEY_STEP*i;
            c.slash(x,KEY_Y,KEY_SIZE,KEY_SIZE,SKEW,i==hot?COLORS[i]:SLATE,1);
            c.text(MONO,KEYS[i],x+(KEY_SIZE+SKEW)*.5f,KEY_Y+KEY_SIZE*.5f,20,
                    i==hot?BLACK:WHITE,MID,34);
        }
        c.text(LABEL,a.t("Pick a map, then confirm to import it.","选一张地图，确认后载入当前槽位"),
                750,59,21,MUTED,LEFT,408);
        c.text(LABEL,a.t("Goals  ","目标  ")+a.maps.goals.count()+" / 4",1335,59,20,GOLD,RIGHT,155);
        c.rect(BACK_X,BACK_Y,BACK_W,BACK_H,hot==3?WHITE:SLATE);
        c.text(LABEL,a.t("Esc    Back","Esc    返回工坊"),BACK_X+BACK_W/2,59,
                21,hot==3?BLACK:WHITE,MID,174);

        for(int i=0;i<3;i++)poster(i,X+STEP*i,i==hot);
        c.rect(X,809,1600-X*2,2,0x454959);
        c.text(LABEL,a.t("AFTER IMPORT","载入后"),X,854,21,MUTED,LEFT,200);
        hint(287,"I",a.t("Watch expert inputs","看高手按键"));
        hint(784,"G",a.t("Race the ghost","挑战幽灵"));
        hint(1214,"Z",a.t("Undo import","撤销载入"));
        c.grain(0x696e83,.065f);
    }

    private void hint(int x,String key,String label){
        c.slash(x,833,46,42,9,SLATE,1);
        c.text(MONO,key,x+27,854,22,WHITE,MID,40);
        c.text(LABEL,label,x+73,854,22,WHITE,LEFT,272);
    }

    private void poster(int id,int x,boolean hot){
        int color=COLORS[id];
        if(hot)c.rect(x-6,TOP-6,WIDTH+12,BOTTOM-TOP+12,color);
        c.rect(x,TOP,WIDTH,BOTTOM-TOP,INK);
        switch(id){
            case 0 -> sight(x,hot);
            case 1 -> fork(x,hot);
            case 2 -> towers(x);
        }
        chart(id,x+WIDTH/2f,hot);
        c.slash(x+15,TOP+15,63,48,9,INK,1);
        c.text(MONO,NUMBERS[id],x+51,TOP+39,24,color,MID,58);

        int right=x+WIDTH;
        if(a.maps.goals.complete(id)){
            c.slash(right-164,TOP+15,141,44,9,MINT,1);
            c.text(LABEL,a.t("COMPLETE","已完成"),right-89,TOP+37,21,BLACK,MID,127);
        }else if(id==1 && (a.maps.goals.have(2)||a.maps.goals.have(4))){
            c.slash(right-202,TOP+15,179,44,9,INK,1);
            String next=a.maps.goals.have(2)?a.t("Next  Right first","下次先拿右边"):a.t("Next  Left first","下次先拿左边");
            c.text(LABEL,next,right-108,TOP+37,18,MINT,MID,164);
        }
        c.quad(x,567,right,534,right,596,x,596,color,1);
        c.quad(x,572,right,539,right,BOTTOM,x,BOTTOM,hot?SLATE:0x191b2a,1);
        c.text(TITLE,a.t(TITLES[id],NAMES[id]),x+28,612,53,hot?color:WHITE,LEFT,355);
        int step=hot?4:0;
        c.arrow(right-47+step,609,15,true,color);
        c.arrow(right-67+step,609,15,true,color);
        c.text(LABEL,a.t(TASKS[id],GOALS[id]),x+29,671,23,WHITE,LEFT,438);
        c.rect(x+28,705,WIDTH-56,2,0x454959);
        c.text(LABEL,a.t("EXPERT TIME","高手用时"),x+29,741,20,MUTED,LEFT,188);
        c.text(MONO,times[id],right-28,741,26,color,RIGHT,230);
    }

    /** Ink the outline of the open cells first, then print the paths over it.
     * Every glyph comes from the same board legend used when editing. */
    private void chart(int id,float cx,boolean hot){
        Maze m=maps[id];
        int s=id==0?46:id==1?30:16;
        float cy=id==2?348:354;
        float left=cx-m.width*s*.5f, top=cy-m.depth*s*.5f;
        for(int pass=0;pass<3;pass++){
            int edge=pass==2?0:id==2?4:7;
            int drop=pass==0?8:0;
            int color=pass==0?0x45263b:pass==1?INK:WHITE;
            for(int z=1;z<m.depth-1;z++)for(int x=1;x<m.width-1;x++){
                if(m.at(x,z)=='#')continue;
                c.rect(left+x*s-edge,top+z*s-edge+drop,s+2*edge,s+2*edge,color);
            }
        }
        float start=top+(m.start.row()+.5f)*s, end=top+(m.exit.row()+.5f)*s;
        if(id==1){
            float lo=left+(m.seals.get(0).col()+.5f)*s, hi=left+(m.seals.get(1).col()+.5f)*s;
            c.line(cx,start,lo,start,5,RED,1);
            c.line(lo,start,lo,end,5,RED,1);
            c.line(cx,start,hi,start,5,0x3766eb,1);
            c.line(hi,start,hi,end,5,0x3766eb,1);
            c.line(hi,end,lo,end,5,0x3766eb,1);
            c.arrow(cx-68,start,8,false,RED);
            c.arrow(cx+68,start,8,true,0x3766eb);
        }else{
            c.line(cx,start,cx,end,id==0?8:4,RED,1);
        }
        if(hot && id!=0){
            float t=(a.clock*.64f)%1;
            if(id==1){
                for(int sign=-1;sign<=1;sign+=2)marker(cx+sign*5*s,start+(end-start)*t);
            }else marker(cx,start+(end-start)*t);
        }
        for(int z=1;z<m.depth-1;z++)for(int x=1;x<m.width-1;x++){
            char tile=m.at(x,z);
            if(tile=='#')continue;
            float u=left+(x+.5f)*s, v=top+(z+.5f)*s;
            if(tile=='.'){
                if(id==0)c.diamond(u,v,2.2f,INK,.32f);
                if(id==1 && x>1 && x<m.width-2 && z>1 && z<m.depth-2)c.diamond(u,v,2,INK,.32f);
            }else{
                boolean isolated=tile=='@'||tile=='S'||tile=='g'||tile=='+';
                float size=id==2?(isolated?23:16):s*.96f;
                tiles.glyph(tile,u,v,size,true);
            }
        }
    }

    private void marker(float x,float y){
        c.diamond(x,y,9,INK,1);
        c.diamond(x,y,6,MINT,1);
    }

    private void sun(float x,float y,float radius,int color){
        for(int i=0;i<32;i++){
            double a=i*PI/16,b=a+PI/16;
            c.tri(x,y,x+radius*(float)cos(a),y+radius*(float)sin(a),
                    x+radius*(float)cos(b),y+radius*(float)sin(b),color,1);
        }
    }

    // A sight aligned with the seal, bell, planks and spawn.
    private void sight(int x,boolean hot){
        float u=x+WIDTH/2f, v=354;
        c.rect(x,TOP,WIDTH,470,0xff4926);
        c.tri(x,TOP,x+WIDTH,TOP,x,418,0xffac4e,1);
        c.tri(x+WIDTH,241,x+WIDTH,590,x,590,0xb12432,1);
        sun(u,v,178,0xffb540);
        c.circle(u,v,192,10,INK,1);
        c.circle(u,v,181,2,INK,1);
        for(int i=0;i<48;i++){
            double angle=i*PI/24+(hot?a.clock*.26:0);
            float dx=(float)cos(angle),dy=(float)sin(angle);
            int r=i%3==0?214:204;
            c.line(u+dx*187,v+dy*187,u+dx*r,v+dy*r,i%3==0?6:2,INK,1);
        }
        for(int sign=-1;sign<=1;sign+=2){
            float side=u+sign*WIDTH/2;
            c.tri(side,v-27,side,v+27,u+sign*118,v,INK,1);
            c.line(u+sign*210,v,u+sign*240,v,4,WHITE,1);
            for(int i=0;i<6;i++){
                float y=460+i*16;
                c.tri(side,y,side,y+13,side-sign*(92+i*13),y-74,INK,.80f);
            }
            c.tri(u-12,v+sign*222,u,v+sign*132,u+12,v+sign*222,INK,1);
        }
    }

    // Forked arrows rise behind the two mirrored paths.
    private void fork(int x,boolean hot){
        float u=x+WIDTH/2f;
        c.rect(x,TOP,WIDTH,470,0x30d5e5);
        c.tri(x,TOP,u,TOP,u,590,0x75fcff,1);
        c.tri(x+WIDTH,TOP,u,TOP,u,590,0x1da7cc,1);
        c.tri(x,356,u,590,x,590,0x174aa0,1);
        c.tri(x+WIDTH,356,u,590,x+WIDTH,590,0x174aa0,1);
        for(int sign=-1;sign<=1;sign+=2){
            float side=u+sign*WIDTH/2;
            c.tri(u,209,side,TOP,side,233,WHITE,.94f);
            float lift=hot?(float)sin(a.clock*5)*6:0;
            float tip=u+sign*(149+lift),y=142-lift;
            c.quad(tip-sign*79,y+104,tip-sign*104,y+79,tip-sign*39,y+14,tip-sign*14,y+39,INK,1);
            c.tri(tip,y,tip-sign*10,y+77,tip-sign*77,y+10,INK,1);
            for(int i=0;i<4;i++){
                float band=262+i*27;
                c.tri(side,band,side,band+13,u+sign*51,band+195,0x152057,1);
            }
            c.quad(u,570,side,391,side,440,u,587,INK,1);
            c.tri(side,522,u+sign*173,589,side,589,INK,1);
        }
    }

    // Layered roofs and aerials frame the long central hook line.
    private void towers(int x){
        float u=x+WIDTH/2f;
        c.rect(x,TOP,WIDTH,470,0xffd42b);
        c.gradient(x,TOP,WIDTH,470,0xff542a,0,.90f,true);
        sun(u+104,254,111,WHITE);
        for(int i=0;i<6;i++){
            float y=277+i*17;
            c.rect(u-5,y,219,2+i*1.8f,0xffaa27);
        }
        for(int i=0;i<15;i++){
            float h=110+(i*113)%168;
            c.rect(x+i*33,586-h,34,h,0xa63a55);
        }
        for(int sign=-1;sign<=1;sign+=2){
            float side=u+sign*WIDTH/2;
            float v=sign<0?293:222;
            for(int i=0;i<=2;i++){
                float p=side-sign*(i*55), q=p-sign*57, y=v+i*68;
                float mast=p-sign*32, top=max(TOP+25,y-99);
                c.line(mast,top,mast,y+14,3,INK,1);
                c.rect(mast-4,y-50,8,62,INK);
                c.rect(mast-11,y-49,22,4,INK);
                c.diamond(mast,top,5,INK,1);
                c.diamond(mast,top,3,RED,1);
                c.quad(p,y,q,y+14,q,590,p,590,INK,1);
                c.tri(p-sign*3,y+7,q+sign*4,y+21,p-sign*3,y+134,0x4f3459,1);
                for(int j=0;j<7;j++){
                    if((i+j)%3==0)continue;
                    c.line(p-sign*10,y+32+j*23,p-sign*26,y+36+j*23,5,GOLD,1);
                }
            }
            for(int i=0;i<3;i++){
                float y=v+50+i*11;
                c.line(side,y,u+sign*75,y+110,3,INK,1);
                c.line(u+sign*75,y+110,u,y+128,3,INK,1);
            }
        }
    }
}

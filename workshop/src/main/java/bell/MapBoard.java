package bell;

import bell.game.Maze;
import bell.ui.Canvas;
import bell.workshop.Draft;
import bell.workshop.RoutePlan;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static java.lang.Math.*;

/** One uniform grid transform for picking, world coordinates and route drawing. */
final class MapBoard {
    static final int RED_INK=0xff593e, PAPER=0xf3ead2, STEEL=0x414958;
    static final String TOOLS="#.S%@EHWg+^vc=";
    private static final String[] NAMES={"Wall","Floor","Seal","Planks","Start","Bell","Hunter",
            "Watcher","Hook","Charge","Spring","Vault","Slide","Ledge"};
    private static final String[] ZH={"高墙","地面","封印","木障","起点","钟门","追猎者",
            "守望者","钩环","能量","跳板","矮墙","低顶","高台"};
    private static final int[] ROOFS={0xc74335,0x4783a7,0x695498,0x965043,0x99556f,0x5c51a6};
    private static final int[] BEVELS={0xff7752,0x88daf5,0xb998ff,0xff9d48,0xffa6c9,0xb099ff};
    static final int X=314, Y=125, WIDTH=807, HEIGHT=648;
    private final Canvas c;
    int col, row;
    float x0,z0,size;
    boolean inside;
    private int roof,edge;

    MapBoard(Canvas canvas){c=canvas;}

    void layout(Draft d,float x,float y){
        size=min((WIDTH-28f)/d.width(),(HEIGHT-36f)/d.height());
        x0=X+(WIDTH-d.width()*size)*.5f;
        z0=Y+(HEIGHT-d.height()*size)*.5f;
        col=(int)floor((x-x0)/size);
        row=(int)floor((y-z0)/size);
        inside=col>=0&&row>=0&&col<d.width()&&row<d.height();
    }

    static String name(char tile,boolean zh){
        int k=TOOLS.indexOf(tile);
        return k<0?"":(zh?ZH:NAMES)[k];
    }

    private void roof(float x,float y,float s,boolean west,boolean north,boolean east,boolean south){
        float e=max(1f,.05f*s), k=.15f*s;
        c.rect(x,y,s,s,roof);
        if(!south){
            c.rect(x,y+s-k,s,k,0x252237);
            c.rect(x,y+s-k,s,e,0x612530,.58f);
        }
        if(!east)c.rect(x+s-e*1.6f,y,e*1.6f,s,BLACK,.5f);
        if(!west)c.rect(x,y,e*1.4f,s,edge,.56f);
        if(!north)c.rect(x,y,s,e*1.4f,edge);
        if(s>19 && !south){
            c.line(x+.20f*s,y+.74f*s,x+.50f*s,y+.45f*s,1.7f,BLACK,.28f);
            c.line(x+.40f*s,y+.74f*s,x+.70f*s,y+.45f*s,1.7f,BLACK,.28f);
        }
    }

    private void cross(float x,float y,float s,int col){
        c.rect(x-s,y-s*.32f,2*s,s*.64f,col);
        c.rect(x-s*.32f,y-s,s*.64f,2*s,col);
    }

    void glyph(char t,float x,float y,float size,boolean badge){
        float r=size*.37f, w=max(1.3f,r*.18f);
        switch(t){
            case '#' -> {
                c.rect(x-r,y-r,2*r,2*r,RED_INK);
                c.rect(x-r,y-r,2*r,w,WHITE,.85f);
                c.rect(x-r,y+.66f*r,2*r,.34f*r,BLACK,.62f);
                c.line(x-r*.55f,y+.45f*r,x,y-r*.35f,w,BLACK,.45f);
                c.line(x,y+.45f*r,x+.55f*r,y-.35f*r,w,BLACK,.45f);
            }
            case '.' -> {
                if(badge){
                    c.rect(x-r,y-r,2*r,2*r,PAPER);
                    c.diamond(x,y,.22f*r,BLACK,1);
                }
            }
            case '@' -> {
                c.diamond(x,y,1.32f*r,BLACK,1);
                c.tri(x-r*.86f,y+r*.88f,x,y-1.24f*r,x+r*.86f,y+r*.88f,MINT,1);
                c.tri(x-r*.7f,y+r*.97f,x,y+r*.4f,x+.70f*r,y+r*.97f,BLACK,1);
            }
            case 'E' -> {
                c.rect(x-r*1.16f,y-r*1.12f,r*2.32f,r*2.24f,BLACK);
                c.rect(x-r,y-r,2*r,w*1.8f,GOLD);
                c.rect(x-r*.69f,y-r,1.38f*r,2*r,GOLD);
                c.rect(x-.38f*r,y-.36f*r,.76f*r,1.46f*r,BLACK);
                c.diamond(x,y,.27f*r,GOLD,1);
            }
            case 'S' -> {
                c.diamond(x,y,1.38f*r,BLACK,1);
                c.diamond(x,y,1.04f*r,ICE,1);
                c.diamond(x,y,.65f*r,BLACK,1);
                c.diamond(x,y,.31f*r,ICE,1);
            }
            case '%' -> {
                c.rect(x-r*1.16f,y-r*1.16f,r*2.32f,r*2.32f,BLACK);
                c.rect(x-r,y-r,2*r,2*r,0xec883b);
                c.line(x-r,y+r,x+r,y-r,w*2,BLACK,.9f);
                c.line(x-r,y-r,x+r,y+r,w*2,BLACK,.9f);
                c.line(x-.85f*r,y-.85f*r,x+.85f*r,y+.85f*r,w,PAPER,1);
            }
            case 'g' -> {
                c.circle(x,y,.8f*r,w*3,BLACK,1);
                c.circle(x,y,.8f*r,w*1.4f,GOLD,1);
            }
            case '+' -> {cross(x,y,r*1.1f,BLACK);cross(x,y,r*.75f,MINT);}
            case 'W','H' -> {
                c.diamond(x,y,1.34f*r,BLACK,1);
                if(t=='H'){
                    c.tri(x-r*.94f,y-.96f*r,x,y-.30f*r,x-r*.38f,y+.24f*r,RED_INK,1);
                    c.tri(x+r*.94f,y-.96f*r,x,y-.30f*r,x+r*.38f,y+.24f*r,RED_INK,1);
                    c.tri(x-r*.78f,y-.35f*r,x+.78f*r,y-.35f*r,x,y+.94f*r,RED_INK,1);
                    c.rect(x-r*.37f,y-r*.12f,.74f*r,.22f*r,BLACK);
                }else{
                    c.diamond(x,y,1.04f*r,PLUM,1);
                    c.circle(x,y,r*.4f,w*2,BLACK,1);
                }
            }
            case '^' -> {
                c.rect(x-r,y-r,r*2,r*2,BLACK);
                for(int i=-1;i<=1;i+=2){
                    float top=y+.4f*i*r;
                    c.line(x-r*.7f,top+.26f*r,x,top-.24f*r,w*1.6f,MINT,1);
                    c.line(x+r*.7f,top+.26f*r,x,top-.24f*r,w*1.6f,MINT,1);
                }
            }
            case 'c','v','=' -> {
                int count=t=='v'?1:t=='c'?2:3;
                c.rect(x-r,y-r,r*2,r*2,BLACK);
                for(int i=0;i<count;i++){
                    float dy=t=='c'?-.68f*r+.46f*r*i:.46f*r-.58f*r*i;
                    c.rect(x-r*.76f,y+dy,r*1.52f,w*1.5f,t=='c'?PLUM:PAPER);
                }
            }
        }
    }

    private float cx(Maze.Point point){return x0+(point.col()+.5f)*size;}
    private float cz(Maze.Point point){return z0+(point.row()+.5f)*size;}

    private void line(RoutePlan plan,int colour,float time){
        var path=plan.path();
        if(path.size()<2)return;
        float w=clamp(size*.13f,2.1f,6f);
        for(int pass=0;pass<2;pass++){
            for(int i=1;i<path.size();i++){
                var a=path.get(i-1);
                var b=path.get(i);
                float dx=signum(cx(b)-cx(a)), dz=signum(cz(b)-cz(a));
                float width=w+(pass==0?max(2f,size*.1f):0);
                c.line(cx(a)-dx*width*.5f,cz(a)-dz*width*.5f,cx(b)+dx*width*.5f,cz(b)+dz*width*.5f,
                        width,pass==0?BLACK:colour,1);
            }
        }
        float phase=time*3.2f%5;
        for(float j=phase;j<path.size()-1;j+=5){
            int i=(int)j;
            var a=path.get(i);
            var b=path.get(i+1);
            float x=cx(a)+(cx(b)-cx(a))*(j-i),z=cz(a)+(cz(b)-cz(a))*(j-i);
            c.diamond(x,z,w*1.08f,BLACK,1);
            c.diamond(x,z,w*.67f,WHITE,1);
        }
    }

    private static float clamp(float x,float low,float high){return max(low,min(high,x));}

    void draw(WorkshopMaps.Slot slot,int routeMode,int tool,float time,boolean interactive){
        Draft d=slot.draft;
        float w=d.width()*size,h=d.height()*size;
        roof=ROOFS[slot.index];edge=BEVELS[slot.index];
        c.rect(X,Y,WIDTH,HEIGHT,0x171925);
        for(int i=0;i<WIDTH;i+=28)c.rect(X+i,Y,1,HEIGHT,STEEL,.3f);
        for(int i=0;i<HEIGHT;i+=28)c.rect(X,Y+i,WIDTH,1,STEEL,.3f);
        c.rect(x0-4,z0-4,w+8,h+12,0x090914);
        c.rect(x0,z0,w,h,PAPER);
        for(int z=0;z<d.height();z++)for(int x=0;x<d.width();x++){
            float px=x0+size*x, py=z0+size*z;
            char tile=d.at(x,z);
            if(tile=='#'){
                roof(px,py,size,x>0&&d.at(x-1,z)=='#',z>0&&d.at(x,z-1)=='#',
                        x<d.width()-1&&d.at(x+1,z)=='#',z<d.height()-1&&d.at(x,z+1)=='#');
            }else{
                c.rect(px,py,size,1,BLACK,.16f);
                c.rect(px,py,1,size,BLACK,.16f);
                if(d.at(x,z-1)=='#')c.rect(px,py,size,size*.14f,BLACK,.26f);
                if(d.at(x-1,z)=='#')c.rect(px,py,size*.10f,size,BLACK,.19f);
                if(tile=='.' && size>=23)c.diamond(px+size/2,py+size/2,size*.038f,BLACK,.25f);
            }
        }
        if(routeMode!=0){
            RoutePlan plan=routeMode==1?slot.walk:slot.open;
            line(plan,routeMode==1?ICE:GOLD,time);
            for(var point:plan.missing()){
                c.rect(cx(point)-.5f*size,cz(point)-.5f*size,size,size,0xfd4632);
            }
        }
        for(int z=1;z<d.height()-1;z++)for(int x=1;x<d.width()-1;x++){
            char t=d.at(x,z);
            if(t!='.'&&t!='#')glyph(t,x0+(x+.5f)*size,z0+(z+.5f)*size,size,false);
        }
        if(inside && interactive){
            float x=x0+size*col,z=z0+size*row;
            boolean border=col==0||row==0||col==d.width()-1||row==d.height()-1;
            int col=border?RED_INK:GOLD;
            c.rect(x-2,z-2,size+4,size+4,BLACK);
            c.rect(x,z,size,size,col);
            c.rect(x+3,z+3,size-6,size-6,BLACK);
            glyph(TOOLS.charAt(tool),x+size/2,z+size/2,size*.78f,true);
        }
    }

    // Cover each intervening tile when a drag moves faster than the display rate.
    static void stroke(Draft d,int x,int z,int tx,int tz,char tile){
        if(tile=='@'||tile=='E'){d.paint(tx,tz,tile);return;}
        int dx=abs(tx-x), dz=abs(tz-z), sx=Integer.signum(tx-x), sz=Integer.signum(tz-z);
        int a=0,b=0;
        while(a<dx || b<dz){
            if((2*a+1)*dz<(2*b+1)*dx){a++;x+=sx;}
            else {b++;z+=sz;}
            d.paint(x,z,tile);
        }
    }
}

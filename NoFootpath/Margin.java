package bell;

import bell.game.Aim;
import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.workshop.MapReplay;
import bell.workshop.RoutePlan;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import static java.lang.Math.*;

/** A synchronised teaching track. All typefaces come from the released game. */
final class Margin {
    static final int W=1920,H=1080;
    static final int PAPER=0xfff4dc, INK=0x11111e, DEEP=0x0b0c15, BASE=0x1c1c2c, LINE=0x39394e,
        MUTE=0xbabace, BLUE=0x55f4fe, RED=0xff6644, GOLD=0xffd537, GREEN=0x52feca, PLUM=0xbf9bff;
    static final int[] CUT={0,180,720,1080,1440,1800,2070,2700,3420,NoFootpath.COUNT};
    static final int[] COLOR={GOLD,BLUE,RED,GOLD,GREEN,PLUM,GOLD,BLUE,RED};
    static final String[] HEAD={"NO FOOTPATH","JAVA BFS","A CLEAN SHOT","SIDE STEP","LOW PASS","TAKE OVER","ABOVE IT ALL","ONE TILE","ALL CLEAR"};
    static final String[] SUB={"高墙内的封印","四向步行","跳板后方","换个角度","低顶滑铲","接手练习","越过高墙","打通步行路线","四张原图通关"};
    private record Card(int at,String keys,String chinese,String english){}
    private static final Card[] CARDS={
        new Card(0,"#intro","高墙围住了第 7 枚封印","High walls surround the last seal. Can you reach it?"),
        new Card(180,"TAB","切到破障后，红格还是走不到","Even with the planks gone, the red tile is out of reach."),
        new Card(315,"#steps","从起点逐层检查上、下、左、右四格","Breadth-first search checks four neighbours, one layer at a time."),
        new Card(540,"#count","步行能到 6 枚。能从格外击破第 7 枚？","Six seals on foot. Can you hit the seventh from another tile?"),
        new Card(720,"#range","跳板后有一枚封印","The seal sits just beyond the jump pad."),
        new Card(820,"F","拿到第 1 枚，向右转，射击第 2 枚","Take the first seal, turn slightly right and hit the second."),
        new Card(1080,"#left","换一张图，向左移 5 格","On this map, shift five tiles to the left."),
        new Card(1245,"F","朝北射击，射程 11 米","Face north and fire. Seals are in range within 11 metres."),
        new Card(1440,"#roof","这里的低顶离地只有 1.16 米","This passage has just 1.16 metres of headroom."),
        new Card(1620,"W+C>F","向前滑铲，抬头击破封印","Slide under the ceiling, look up and fire."),
        new Card(1800,"I>END>A","回到 3-321，复盘最后一枚封印","Back to 3-321. Jump to the final seal."),
        new Card(1915,"LEFT2>]>COMMA>B","退两秒，找到出钩动作，退一步接手","Back two seconds. Find the hook, step back one tick and take over."),
        new Card(2070,"G>W+SHIFT","钩住金环，向左下转并冲刺越墙","Hook the ring. Look down and left, then dash over the wall."),
        new Card(2235,"F","瞄准院内的封印，进入射程再开火","Aim into the courtyard. Wait until the seal is within 11 metres."),
        new Card(2430,"F>SHIFT","击破封印，空中再冲向钟门","Breaking a seal resets your dash. Use it to reach the gate."),
        new Card(2612,"#clear","原图通关，改动 0 格","Course clear. Zero tiles changed."),
        new Card(2700,"RMB","黄圈中选一格，右键擦掉高墙","Right-click a wall in a yellow circle to open a footpath."),
        new Card(2880,"RMB","低顶改成地面，两条步行路线都接通","Erase the low ceiling to open both walking routes."),
        new Card(3060,"RMB","跳板改成地面，步行就能到封印","Turn the pad into floor to reach the seal on foot."),
        new Card(3240,"#total","四张图有 14 种开法，每次只改一格","Four maps. Fourteen ways to open a footpath with one edit."),
        new Card(3420,"ENTER>G","拖入 .mazerun，按回车确认，再竞速","Drop a .mazerun into Workshop. Press Enter, then G to race.")
    };

    private static final class Study {
        final MapReplay tape;
        final Maze maze;
        final int goalX,goalZ,goalTick;
        final float[] x,y,z,yaw,height,range;
        final int[] seals;
        final boolean[] fired,visible;
        final List<Maze.Point> choices=new ArrayList<>();
        final int[] layers;
        final int depth;
        final int walkable;
        final int[] arrival;
        final double frameX,frameZ;
        final int zoom;
        private int index(int x,int z){return z*maze.width+x;}
        int layer(int x,int z){return layers[index(x,z)];}
        Study(Path inputs,String name,int tick,double frameX,double frameZ,int zoom)throws IOException{
            tape=MapReplay.load(inputs.resolve(name+".mazerun"));
            maze=new Maze(tape.source());
            this.frameX=frameX;this.frameZ=frameZ;this.zoom=zoom;
            if(!maze.layout.equals(Files.readString(inputs.resolve(name+".maze"))))throw new IOException("Map drift");
            var rp=RoutePlan.solve(tape.source(),true);
            if(rp.steps()!=-1||rp.missing().size()!=1)throw new IOException("Expected one isolated seal");
            var goal=rp.missing().get(0);
            goalX=goal.col();goalZ=goal.row();goalTick=tick;
            int goalId=maze.seals.indexOf(goal);
            for(String line:Files.readAllLines(inputs.resolve("alternatives.csv"))){
                String[] row=line.split(",");
                if(!name.equals(row[0]+"-"+row[1]))continue;
                int col=Integer.parseInt(row[2]),r=Integer.parseInt(row[3]);
                choices.add(new Maze.Point(col,r));
            }
            // Compute exact queue layers with the game's four-neighbour rules after planks break.
            layers=new int[maze.width*maze.depth];
            Arrays.fill(layers,-1);
            int[] queue=new int[layers.length];
            int tail=1, root=index(maze.start.col(),maze.start.row()),last=0;
            queue[0]=root;layers[root]=0;
            int[] offsets={-maze.width,1,maze.width,-1};
            for(int head=0;head<tail;head++){
                int cell=queue[head];
                for(int offset:offsets){
                    int neighbor=cell+offset;
                    if(layers[neighbor]>=0)continue;
                    char tile=maze.at(neighbor%maze.width,neighbor/maze.width);
                    if(Maze.walkable(tile)||tile=='%'){
                        layers[neighbor]=layers[cell]+1;
                        last=max(last,layers[neighbor]);
                        queue[tail++]=neighbor;
                    }
                }
            }
            walkable=tail;depth=last;
            arrival=new int[maze.seals.size()];
            for(int j=0;j<arrival.length;j++){
                var s=maze.seals.get(j);
                arrival[j]=layer(s.col(),s.row());
                if((arrival[j]==-1)!=(j==goalId))throw new IllegalStateException("Wrong target");
            }
            int size=tape.ticks()+1;
            x=new float[size];y=new float[size];z=new float[size];yaw=new float[size];height=new float[size];
            range=new float[size];seals=new int[size];visible=new boolean[size];fired=new boolean[size];
            Run run=tape.seek(0);
            Commands cmd=new Commands();
            for(int t=0;t<size;t++){
                if(t>0){
                    tape.apply(run,cmd);
                    int shots=run.shots;
                    run.step(cmd);run.events.clear();
                    fired[t]=run.shots>shots;
                }
                var p=run.player;
                x[t]=p.x;y[t]=p.y;z[t]=p.z;yaw[t]=p.yaw;height[t]=p.height();seals[t]=run.count;
                range[t]=(float)sqrt(goal.dist2(p.x,p.z)+Maze.sq(Aim.SEAL_Y-p.eyeY()));
                visible[t]=run.maze.visible(p.x,p.eyeY(),p.z,goal.x(),Aim.SEAL_Y,goal.z());
                if(run.taken[goalId]!=(t>=tick))throw new IllegalStateException("Goal time "+name);
            }
            if(!fired[tick]||!visible[tick]||range[tick]>Aim.SHOT_RANGE||run.hitsTaken!=0||run.state!=Run.State.CLEARED)
                throw new IllegalStateException("Invalid shot or finish");
            System.out.printf(Locale.ROOT,"%s  BFS %d cells / %d layers  goal (%d,%d)  hit %.3f m  #%d%n",
                name,walkable,depth+1,goalX,goalZ,range[tick],tick);
        }
    }

    private final NoFootpath a;
    private final Font title=face("Anton-Regular"), zh=face("NotoSansSC"), italic=face("BarlowCondensed-BoldItalic"), mono=face("SpaceMono-Bold");
    private final BufferedImage result=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
    private final Graphics2D g=result.createGraphics();
    private final byte[] raw=((DataBufferByte)result.getRaster().getDataBuffer()).getData();
    private final Map<String,Study> studies=new LinkedHashMap<>();
    private final Map<Integer,Color> palette=new HashMap<>();
    private final Map<String,Integer> touched=new HashMap<>();
    private int f,chapter,t,accent,wave;
    private Card card;
    private Study s;
    private boolean editor,trial;
    private final static int LEFT=0,MIDDLE=1,RIGHT=2;
    private static Font face(String name){
        try(InputStream bytes=Margin.class.getResourceAsStream("/fonts/"+name+".ttf")){
            if(bytes==null)throw new IOException(name);
            return Font.createFont(Font.TRUETYPE_FONT,bytes);
        }catch(Exception e){throw new IllegalStateException("Font "+name,e);}
    }
    Margin(NoFootpath app,Path inputs)throws IOException{
        a=app;
        studies.put("3-321",new Study(inputs,"3-321",2209,8.5,12.5,13));
        studies.put("3-992",new Study(inputs,"3-992",1523,9.5,8.5,9));
        studies.put("5-373",new Study(inputs,"5-373",137,15.5,24.5,11));
        studies.put("5-732",new Study(inputs,"5-732",325,11.5,24.5,13));
        if(studies.values().stream().mapToInt(m->m.choices.size()).sum()!=14)throw new IOException("Expect 14 alternatives");
        for(var item:CARDS)assertChars(zh,item.chinese);
        for(String term:SUB)assertChars(zh,term);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    int ticks(String name){return studies.get(name).tape.ticks();}
    void close(){g.dispose();}
    private static void assertChars(Font font,String line){
        int i=font.canDisplayUpTo(line);
        if(i>=0)throw new IllegalStateException("Missing "+line.charAt(i)+" in "+line);
    }
    private static String fmt(String pattern,Object...args){return String.format(Locale.ROOT,pattern,args);}
    private int px(double v){return (int)round(v);}
    private void color(int rgb){g.setColor(palette.computeIfAbsent(rgb,Color::new));}
    private void box(int x,int y,int w,int h,int rgb){color(rgb);g.fillRect(x,y,w,h);}
    private void line(int x1,int y1,int x2,int y2,int weight,int rgb){
        g.setStroke(new BasicStroke(weight,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));color(rgb);g.drawLine(x1,y1,x2,y2);
    }
    private void poly(int rgb,int...xy){
        Path2D path=new Path2D.Float();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        path.closePath();color(rgb);g.fill(path);
    }
    private void slant(int x,int y,int w,int h,int tilt,int rgb){
        poly(rgb,x+tilt,y,x+tilt+w,y,x+w,y+h,x,y+h);
    }
    private void disk(int x,int y,int r,int rgb){color(rgb);g.fillOval(x-r,y-r,r*2,r*2);}
    private void ring(int x,int y,int r,int weight,int rgb){
        color(rgb);g.setStroke(new BasicStroke(weight));g.drawOval(x-r,y-r,r*2,r*2);
    }
    private void diamond(int x,int y,int r,int rgb){poly(rgb,x,y-r,x+r,y,x,y+r,x-r,y);}
    private void text(Font base,int pt,int ink,int x,int y,int limit,int align,String words){
        if(words.isEmpty())return;
        assertChars(base,words);
        Font face=base.deriveFont((float)pt);
        double w=face.getStringBounds(words,g.getFontRenderContext()).getWidth();
        float sx=(float)min(1,limit/w);
        if(sx<.66)throw new IllegalStateException("Text overrun "+words+" "+sx);
        AffineTransform hold=g.getTransform();
        g.translate(x-align*.5*sx*w,y);
        g.scale(sx,1);g.setFont(face);color(ink);g.drawString(words,0,0);g.setTransform(hold);
    }
    private void stripe(int x,int y,int w,int h,int gap,int c){
        Shape save=g.getClip();g.clipRect(x,y,w,h);
        for(int i=-h;i<w;i+=gap)slant(x+i,y,4,h,h/3,c);
        g.setClip(save);
    }

    /** Update cue lights on every frame, even when exporting only selected stills. */
    void poll(){
        f=a.f;t=a.tick();s=studies.get(a.label);
        chapter=0;
        while(f>=CUT[chapter+1])chapter++;
        accent=COLOR[chapter];
        card=CARDS[0];
        for(var k:CARDS)if(k.at<=f)card=k;
        editor=a.page==Cutline.Page.HOME;
        trial=a.page==Cutline.Page.PLAY;
        wave=max(-1,min(s.depth,(f-315)*(s.depth+1)/180));
        if(f<315)wave=-1;
        if(f==CUT[chapter])touched.clear();
        if(!a.editorKey.isEmpty())touched.put(a.editorKey,f);
        for(int i=0;i<11;i++)if((a.keyMask&(1<<i))!=0)touched.put(
            switch(i){case 0->"W";case 1->"A";case 2->"S";case 3->"D";case 4->"F";case 5->"G";case 6->"SHIFT";case 7->"E";case 8->"SPACE";case 9->"C";default->"Q";},f);
    }


    private void seal(int x,int y,int r){
        diamond(x,y,r+2,INK);diamond(x,y,r,BLUE);diamond(x,y,max(2,r*3/5),INK);diamond(x,y,max(1,r/3),BLUE);
    }
    private int mapX(double cell){return 1762+px((cell-cx)*unit);}
    private int mapZ(double cell){return 387+px((cell-cz)*unit);}
    private int unit;
    private double cx,cz;
    private void patch(int x,int y,int r,boolean selected){
        diamond(x,y,r+2,INK);diamond(x,y,r,selected?GREEN:GOLD);
        line(x-r/2,y,x+r/2,y,3,INK);line(x,y-r/2,x,y+r/2,3,INK);
    }
    private void mapTile(int c,int r){
        int x=mapX(c+.5),y=mapZ(r+.5),lo=x-unit/2,up=y-unit/2;
        char tile=chapter==7?a.slot.draft.at(c,r):s.maze.at(c,r);
        boolean wall=tile=='#';
        int fill=a.label.startsWith("3-")?0x70559d:0x9b526d;
        box(lo,up,unit+1,unit+1,wall?fill:PAPER);
        if(wall){
            if(s.maze.at(c,r+1)!='#')box(lo,up+unit-3,unit,3,0x35284b);
            line(x-unit/5,y+unit/8,x,y-unit/10,1,0x452a57);
            line(x,y+unit/8,x+unit/5,y-unit/10,1,0x452a57);
        }else{
            box(lo,up,unit,1,0xd8d0bf);box(lo,up,1,unit,0xd8d0bf);
            int h=unit/3;
            switch(tile){
                case 'E' -> { box(x-h-1,y-h-1,2*h+2,2*h+2,INK);box(x-h+1,y-h+1,2*h-2,2*h-2,GOLD);box(x-2,y-1,4,h+2,INK); }
                case 'g' -> { disk(x,y,h+2,INK);disk(x,y,h,GOLD);disk(x,y,h-2,INK); }
                case 'S' -> {
                    if(c!=s.goalX||r!=s.goalZ)seal(x,y,h-1);
                }
                case '^' -> {
                    box(x-h,y-h,2*h,2*h,INK);
                    line(x-h+2,y+2,x,y-3,3,GOLD);line(x,y-3,x+h-2,y+2,3,GOLD);
                }
                case '%' -> {
                    box(x-h,y-h,2*h,2*h,0xf07b36);
                    line(x-h,y-h,x+h,y+h,2,INK);line(x-h,y+h,x+h,y-h,2,INK);
                }
                case 'v','c','=' -> {
                    box(x-h,y-h,2*h,2*h,INK);
                    if(tile!='v')box(x-h+1,y-h/2,2*h-2,3,tile=='='?PAPER:PLUM);
                    if(tile!='c')box(x-h+1,y+h/2-1,2*h-2,3,tile=='='?PAPER:BLUE);
                }
                default -> {
                    if(chapter==1&&wave>=0&&s.layer(c,r)>=0&&s.layer(c,r)<=wave)
                        disk(x,y,3,s.layer(c,r)==wave?RED:0x0e7f8e);
                }
            }
        }
    }
    private void path(Path2D p,float width,int rgb){
        color(rgb);g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);
    }
    private void trace(int last){
        Path2D route=new Path2D.Double();
        int first=s.goalTick==2209?min(last,1988):max(0,last-286);
        route.moveTo(mapX(s.x[first]/4),mapZ(s.z[first]/4));
        for(int i=first+1;i<=last;i++)route.lineTo(mapX(s.x[i]/4.),mapZ(s.z[i]/4.));
        path(route,7,INK);path(route,3.5f,RED);
    }
    private void walk(){
        if(a.slot.open.steps()<0)return;
        Path2D path=new Path2D.Double();
        int j=0;
        for(var tile:a.slot.open.path()){
            int x=mapX(tile.col()+.5),z=mapZ(tile.row()+.5);
            if(j++==0)path.moveTo(x,z);else path.lineTo(x,z);
        }
        path(path,7,INK);path(path,3,GOLD);
    }
    private void pointer(int x,int z,double theta){
        AffineTransform hold=g.getTransform();
        g.translate(x,z);g.rotate(theta);
        poly(INK,0,-18,12,12,0,7,-12,12);
        poly(RED,0,-12,8,8,0,4,-8,8);
        g.setTransform(hold);
    }
    private void map(){
        Shape clip=g.getClip();
        box(1626,251,272,272,LINE);
        g.clipRect(1630,255,264,264);
        box(1630,255,264,264,BASE);
        boolean near=chapter==1||chapter==7;
        cx=near?s.goalX+.5:s.frameX;cz=near?s.goalZ+.5:s.frameZ;
        unit=near?36:s.zoom==13?20:s.zoom==11?24:28;
        int radius=near?5:9;
        for(int r=(int)cz-radius;r<(int)cz+radius;r++)
            for(int c=(int)cx-radius;c<(int)cx+radius;c++)mapTile(c,r);
        int goalX=mapX(s.goalX+.5),goalZ=mapZ(s.goalZ+.5);
        boolean runner=(trial||a.page==Cutline.Page.RESULTS||a.page==Cutline.Page.REPLAY);
        int tick=runner?t:0;
        int x=mapX(s.x[tick]/4.),z=mapZ(s.z[tick]/4.);
        boolean hit=tick>=s.goalTick;
        if(chapter==7)walk();
        if(runner){
            trace(tick);
            int aimTick=min(tick,s.goalTick);
            if(tick<=s.goalTick+10 && s.range[aimTick]<=Aim.SHOT_RANGE && s.visible[aimTick]){
                int bx=mapX(s.x[aimTick]/4.),bz=mapZ(s.z[aimTick]/4.);
                line(bx,bz,goalX,goalZ,5,INK);line(bx,bz,goalX,goalZ,3,hit?GOLD:BLUE);
            }
        }
        if(chapter==7) {
            for(var pt:s.choices)patch(mapX(pt.col()+.5),mapZ(pt.row()+.5),11,a.slot.draft.at(pt.col(),pt.row())=='.');
        }
        int pulse=px(1.6*sin(f*PI/22));
        if(!hit){
            int h=unit/2;
            boolean open=chapter==7&&a.slot.open.steps()>=0;
            box(goalX-h,goalZ-h,unit,unit,open?GREEN:RED);
            seal(goalX,goalZ,h-2);
            ring(goalX,goalZ,h+5+pulse,2,INK);
        }else{
            disk(goalX,goalZ,12,INK);
            line(goalX-7,goalZ-1,goalX-1,goalZ+6,4,GREEN);
            line(goalX-2,goalZ+6,goalX+7,goalZ-5,4,GREEN);
        }
        if(runner)pointer(x,z,s.yaw[tick]);
        g.setClip(clip);
        for(int q=0;q<4;q++){
            int a=q%2==0?1626:1898,b=q<2?251:523;
            line(a,b,a+(q%2==0?17:-17),b,4,accent);
            line(a,b,a,b+(q<2?17:-17),4,accent);
        }
    }

    /** The high-contrast teaching annotations are clipped to the board's real floor. */
    private void boardMarks(){
        if(!editor)return;
        float u=a.board.size,x0=a.board.x0,z0=a.board.z0;
        if(chapter==1&&wave>=0){
            for(int z=0;z<s.maze.depth;z++)for(int x=0;x<s.maze.width;x++){
                int layer=s.layer(x,z);
                if(layer<0||layer>wave)continue;
                int bx=px(x0+(x+.5)*u),bz=px(z0+(z+.5)*u);
                char tile=s.maze.at(x,z);
                if(tile=='.'){
                    int radius=layer==wave&&wave<s.depth?7:layer==wave-1&&wave<s.depth?5:3;
                    disk(bx,bz,radius+1,0x124958);
                    disk(bx,bz,radius,layer==wave&&wave<s.depth?GOLD:0x29d8db);
                }
                if(tile=='S'&&wave<s.depth&&wave-layer<4)ring(bx,bz,px(u*.52),3,0x0a868e);
            }
        }
        if(chapter==7){
            if(a.slot.open.steps()==-1){
                for(var candidate:s.choices){
                    int bx=px(x0+(candidate.col()+.5)*u),bz=px(z0+(candidate.row()+.5)*u);
                    ring(bx,bz,px(u*.39),5,INK);ring(bx,bz,px(u*.39),3,GOLD);
                }
            }else{
                for(var candidate:s.choices)if(a.slot.draft.at(candidate.col(),candidate.row())=='.'){
                    int bx=px(x0+(candidate.col()+.5)*u),bz=px(z0+(candidate.row()+.5)*u);
                    ring(bx,bz,px(u*.48),5,INK);ring(bx,bz,px(u*.48),3,GREEN);
                }
            }
        }else{
            int bx=px(x0+(s.goalX+.5)*u),bz=px(z0+(s.goalZ+.5)*u);
            int r=px(u*.69)+px(2*sin(f*PI/27));
            for(int sign:new int[]{-1,1})for(int dy:new int[]{-1,1}){
                int x=bx+sign*r,y=bz+dy*r;
                for(int bold=1;bold>=0;bold--){
                    int rgb=bold==1?INK:RED,w=bold==1?7:4;
                    line(x,y,x-sign*12,y,w,rgb);line(x,y,x,y-dy*12,w,rgb);
                }
            }
        }
    }


    private void metric(String key,String large,String detail,int ink){
        line(1629,734,1896,734,3,LINE);
        text(mono,18,MUTE,1630,768,267,LEFT,key);
        text(title,76,ink,1629,858,detail.length()>3?153:210,LEFT,large);
        text(italic,29,PAPER,1894,856,detail.length()>3?103:50,RIGHT,detail);
    }
    private int xAt(int tick){return 1638+px((tick-1988)*247./403);}
    private int yAt(double height){return 688-px(height*5.8);}
    private void flight(){
        int k=max(1988,min(2391,t));
        text(italic,24,PAPER,1629,558,167,LEFT,"FLIGHT HEIGHT");
        text(mono,18,GOLD,1895,558,96,RIGHT,fmt("%.1f M",s.y[k]));
        for(int i=0;i<=3;i++)line(1638,688-i*36,1886,688-i*36,2,LINE);
        Path2D route=new Path2D.Double(),achieved=new Path2D.Double(),area=new Path2D.Double();
        route.moveTo(xAt(1988),688);achieved.moveTo(xAt(1988),688);area.moveTo(xAt(1988),688);
        for(int j=1988;j<=2391;j++){
            double x=1638+(j-1988)*247./403,y=688-s.y[j]*5.8;
            route.lineTo(x,y);
            if(j<=k){achieved.lineTo(x,y);area.lineTo(x,y);}
        }
        area.lineTo(xAt(k),688);area.closePath();color(0x164555);g.fill(area);
        path(route,3,MUTE);path(achieved,4,BLUE);
        int at=yAt(Maze.WALL);
        for(int x=1638;x<1883;x+=11)line(x,at,x+5,at,2,RED);
        text(mono,15,RED,1890,at-6,88,RIGHT,"5.4 M");
        for(int id:new int[]{1989,2209,2391}){
            diamond(xAt(id),yAt(s.y[id]),7,INK);
            diamond(xAt(id),yAt(s.y[id]),5,k<id?MUTE:GOLD);
        }
        int cx=xAt(k),cy=yAt(s.y[k]);
        line(cx,cy,cx,688,2,PAPER);disk(cx,cy,8,INK);disk(cx,cy,5,PAPER);
        text(mono,15,MUTE,1634,714,71,LEFT,"HOOK");
        text(mono,15,MUTE,xAt(2209),714,67,MIDDLE,"FIRE");
        text(mono,15,MUTE,1890,714,63,RIGHT,"EXIT");
        if(t>=2209){
            metric("SEALS COLLECTED","7 / 7","",GREEN);
        }else if(t>=2183){
            metric("TARGET DISTANCE",fmt("%.2f",s.range[t]),"M",s.range[t]<=11?GREEN:GOLD);
        }else{
            metric("SEALS COLLECTED","6 / 7","",GOLD);
        }
    }
    private void bfs(){
        text(italic,24,PAPER,1630,561,266,LEFT,"JAVA   /   FLOOD FILL");
        int k=0;
        for(int layer:s.arrival)if(layer>=0&&layer<=wave)k++;
        if(wave<0){
            text(mono,18,MUTE,1630,608,260,LEFT,"NORTH   SOUTH");
            text(mono,18,MUTE,1630,639,260,LEFT,"EAST    WEST");
            text(mono,18,GOLD,1630,691,260,LEFT,"NO DIAGONALS");
            metric("MOVES PER TILE","4","WAYS",BLUE);
        }else{
            text(mono,18,BLUE,1630,606,266,LEFT,"queue[tail++] =");
            text(mono,18,PAPER,1630,634,266,LEFT,"    neighbor;");
            text(mono,17,MUTE,1630,676,150,LEFT,"BFS LAYER");
            text(mono,18,BLUE,1894,676,112,RIGHT,fmt("%02d / %02d",wave,s.depth));
            for(int l=0;l<=s.depth;l++) {
                int x=1630+px(264.*l/(s.depth+1)),next=1630+px(264.*(l+1)/(s.depth+1));
                box(x,691,max(2,next-x-2),12,l<wave?BLUE:l==wave?GOLD:LINE);
            }
            metric("REACHABLE SEALS",k+" / 7","",wave==s.depth?RED:BLUE);
        }
    }
    private void distance(){
        int k=min(t,s.goalTick);
        float range=s.range[k];
        boolean inReach=range<=Aim.SHOT_RANGE;
        text(italic,24,PAPER,1629,558,166,LEFT,"SHOT RANGE");
        text(mono,19,accent,1895,558,95,RIGHT,"11 M");
        int base=1636, scale=7, limit=base+scale*11,at=base+min(249,px(range*scale));
        box(base,615,250,24,LINE);
        box(base,615,limit-base,24,0x22675a);
        for(int j=0;j<=35;j++)line(base+j*scale,615,base+j*scale,j%5==0?602:608,2,MUTE);
        line(limit,590,limit,655,4,GREEN);
        line(at,606,at,652,6,INK);line(at,606,at,652,3,PAPER);
        diamond(at,627,11,INK);diamond(at,627,8,inReach?BLUE:RED);
        text(mono,16,MUTE,1632,674,48,LEFT,"0");
        text(mono,16,GREEN,limit,674,49,MIDDLE,"11");
        text(mono,16,MUTE,1890,674,63,RIGHT,"35 M");
        String status=t>=s.goalTick?"SEAL BROKEN":inReach?"IN RANGE":"MOVE CLOSER";
        text(italic,24,t>=s.goalTick?GREEN:inReach?BLUE:GOLD,1630,712,260,LEFT,status);
        metric(t>=s.goalTick?"HIT DISTANCE":"TARGET DISTANCE",fmt("%.2f",range),"M",inReach?GREEN:GOLD);
    }
    private void ceiling(){
        int k=min(t,s.goalTick);
        text(italic,24,PAPER,1629,558,170,LEFT,"HEADROOM");
        text(mono,18,GOLD,1895,558,96,RIGHT,"1.16 M");
        int floor=688, scale=53,roof=floor-px(1.16*scale);
        box(1631,floor,261,6,MUTE);
        box(1744,578,147,roof-578,0x60478a);
        stripe(1744,578,147,roof-578,14,0x7d60ab);
        box(1744,roof-4,147,5,PLUM);
        text(mono,15,PAPER,1817,605,140,MIDDLE,"LOW ROOF");
        for(int j=1632;j<1744;j+=12)line(j,roof,j+6,roof,2,PLUM);
        int x=1651+px(max(0,min(1,(40.-s.z[k])/7.))*194);
        int h=px(s.height[k]*scale);
        int rgb=h>floor-roof?RED:GREEN;
        box(x-12,floor-h,24,h,rgb);
        box(x-6,floor-h+5,18,7,INK);
        box(x+4,floor-h+7,11,3,PAPER);
        line(x+16,floor-h+22,x+37,floor-h+22,4,rgb);
        poly(rgb,x+44,floor-h+22,x+34,floor-h+14,x+34,floor-h+30);
        text(mono,15,MUTE,1630,718,85,LEFT,"STAND");
        text(mono,15,MUTE,1891,718,85,RIGHT,"SLIDE");
        metric("PLAYER HEIGHT",fmt("%.2f",s.height[k]),"M",rgb);
    }
    private void checkpoints(){
        int[] marks={1988,1989,2209};
        String[] heading={"PRACTICE","HOOK","SHOT"};
        for(int j=0;j<3;j++){
            int at=571+j*58,ink=marks[j]==t?GOLD:marks[j]<t?BLUE:PLUM;
            if(j<2)line(1642,at+11,1642,at+47,2,LINE);
            diamond(1642,at,9,ink);
            if(marks[j]!=t)diamond(1642,at,4,INK);
            text(italic,24,PAPER,1666,at+7,126,LEFT,heading[j]);
            text(mono,18,ink,1891,at+6,97,RIGHT,"#"+marks[j]);
        }
        metric("120 TICKS / SEC",Integer.toString(t),"TICK",PLUM);
    }
    private void edits(){
        int i=(f-2700)/180;
        int[] options={4,4,3,3};
        int sum=0;
        for(int j=0;j<4;j++){
            int x=1631+j*67;
            if(j<=i)sum+=options[j];
            for(int y=0;y<options[j];y++){
                int ink=j<i?0x337885:j==i?GOLD:LINE;
                slant(x,664-y*22,52,16,5,ink);
            }
            text(mono,19,j==i?GOLD:MUTE,x+25,710,49,MIDDLE,""+options[j]);
        }
        text(italic,24,PAPER,1629,559,264,LEFT,"ONE-CELL OPTIONS");
        metric("TOTAL OPTIONS",Integer.toString(sum),"OF 14",GOLD);
    }
    private void finalTimes(){
        int r=0;
        for(var entry:studies.entrySet()){
            int y=568+41*r;
            text(mono,19,entry.getKey().equals(a.label)?GOLD:MUTE,1630,y,95,LEFT,entry.getKey());
            text(mono,19,PAPER,1893,y,132,RIGHT,fmt("%.3f S",entry.getValue().tape.ticks()/120.));
            r++;
        }
        metric("CLEAN FINISHES","4 / 4","",GREEN);
    }
    private void rail(){
        box(1600,0,320,900,INK);
        box(1600,0,4,900,accent);
        for(int i=0;i<3;i++)slant(1629+i*14,30,9,36,12,i==0?RED:i==1?BLUE:GOLD);
        text(title,33,PAPER,1686,64,137,LEFT,"CUTLINE");
        text(mono,17,accent,1894,62,85,RIGHT,fmt("%02d/09",chapter+1));
        box(1629,91,266,3,LINE);
        text(italic,24,accent,1630,126,162,LEFT,"MAZE WORKSHOP");
        slant(1813,104,78,27,6,accent);
        text(mono,18,INK,1855,125,70,MIDDLE,a.label);
        text(title,52,PAPER,1629,190,266,LEFT,HEAD[chapter]);
        text(zh,24,accent,1630,228,153,LEFT,SUB[chapter]);
        text(mono,16,MUTE,1895,224,110,RIGHT,"("+s.goalX+","+s.goalZ+")");
        map();
        switch(chapter){
            case 0,6 -> flight();
            case 1 -> bfs();
            case 2,3 -> distance();
            case 4 -> ceiling();
            case 5 -> checkpoints();
            case 7 -> edits();
            case 8 -> finalTimes();
        }
    }


    private void badge(String title,String value){
        slant(42,949,434,84,18,accent);
        text(italic,32,INK,68,1004,207,LEFT,title);
        text(this.title,46,INK,455,1011,169,RIGHT,value);
    }
    private void keyRow(){
        switch(card.keys){
            case "#intro" -> {
                slant(48,942,412,98,20,accent);
                slant(31,942,8,98,20,accent);
                slant(468,942,8,98,20,accent);
                text(zh,69,INK,264,1016,359,MIDDLE,"走不通？");
                return;
            }
            case "#steps" -> {badge("JAVA","BFS");return;}
            case "#count" -> {badge("ON FOOT","6 / 7");return;}
            case "#range" -> {badge("RANGE","11 M");return;}
            case "#left" -> {badge("MOVE LEFT","5 TILES");return;}
            case "#roof" -> {badge("CEILING","1.16 M");return;}
            case "#clear" -> {badge("FINISH","19.925");return;}
            case "#total" -> {badge("ONE TILE","14 WAYS");return;}
        }
        String[] keys=card.keys.split("[>+]");
        int all=0;
        int[] widths=new int[keys.length];
        for(int i=0;i<keys.length;i++){
            widths[i]=switch(keys[i]){
                case "SHIFT","ENTER" -> 166;
                case "END","TAB","RMB" -> 126;
                case "LEFT2" -> 134;
                default -> keys.length==1?128:84;
            };
            all+=widths[i];
        }
        all+=32*(keys.length-1);
        int x=(519-all)/2,offset=0;
        for(int i=0;i<keys.length;i++){
            String token=keys[i],key=token.equals("LEFT2")?"LEFT":token.equals("COMMA")?",":token;
            int recent=f-touched.getOrDefault(key,-999);
            boolean down=recent<3;
            int y=down?958:950,w=widths[i];
            box(x,960,w,74,LINE);
            box(x,y,w,74,down?accent:PAPER);
            if(recent<13)box(x,y-7,w,7,accent);
            if(token.equals("LEFT2")){
                text(zh,35,INK,x+30,y+49,50,MIDDLE,"←");
                text(mono,29,INK,x+88,y+47,66,MIDDLE,"x2");
            }else text(mono,token.length()==1||key.equals(",")?42:33,INK,x+w/2,y+50,w-16,MIDDLE,key);
            offset+=token.length();
            x+=w;
            if(i+1<keys.length){
                if(card.keys.charAt(offset++)=='+'){
                    line(x+6,990,x+26,990,4,accent);line(x+16,980,x+16,1000,4,accent);
                }else poly(accent,x+8,978,x+15,978,x+26,990,x+15,1002,x+8,1002,x+19,990);
                x+=32;
            }
        }
    }
    private void footer(){
        box(0,900,W,180,INK);
        box(0,900,W,6,LINE);
        for(int i=0;i<CUT.length-1;i++){
            int x=CUT[i]*W/NoFootpath.COUNT,last=min(f+1,CUT[i+1])*W/NoFootpath.COUNT;
            if(last>x)box(x,900,last-x,6,COLOR[i]);
            if(i>0)box(x-4,900,8,6,DEEP);
        }
        stripe(0,906,533,174,20,BASE);
        slant(518,934,5,112,22,accent);
        keyRow();
        text(zh,41,PAPER,580,984,1055,LEFT,card.chinese);
        text(italic,34,accent,581,1034,1050,LEFT,card.english);
        line(1671,941,1671,1040,3,LINE);
        String state=a.speed==0?"HOLD":a.speed==1?"1x SPEED":a.speed==.5?"1/2 SPEED":
                a.speed==.25?"1/4 SPEED":editor?"EDITOR":a.page==Cutline.Page.REPLAY?"REVIEW":
                a.page==Cutline.Page.RESULTS?"FINISH":"PRACTICE";
        text(mono,22,MUTE,1888,974,184,RIGHT,state);
        text(mono,29,PAPER,1888,1024,188,RIGHT,editor?fmt("00:%02d.%02d",f/60,f%60*100/60):fmt("#%04d",t));
    }
    byte[] compose(byte[] rgba,Path still)throws IOException{
        // Keep source pixels at native size. GL is bottom-up, AWT is top-down.
        for(int y=0;y<900;y++){
            int i=y*W*3,j=(899-y)*6400;
            for(int x=0;x<1600;x++,j+=4){
                raw[i++]=rgba[j+2];raw[i++]=rgba[j+1];raw[i++]=rgba[j];
            }
        }
        g.setClip(0,0,1600,900);boardMarks();
        g.setClip(1600,0,320,900);rail();
        g.setClip(0,900,1920,180);footer();
        g.setClip(null);
        if(still!=null)ImageIO.write(result,"PNG",still.toFile());
        return raw;
    }
}

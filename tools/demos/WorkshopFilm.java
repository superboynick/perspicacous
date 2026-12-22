package bell;

import bell.game.Commands;
import bell.game.Maze;
import bell.game.Run;
import bell.workshop.Challenges;
import bell.workshop.MapReplay;
import bell.workshop.MazeMaker;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;

import static java.lang.Math.*;

/** Add a live route diagram and key captions outside the 1600 x 900 game frame. */
public final class WorkshopFilm {
    private static final int W=1920,H=1080,TOTAL=2400;
    private static final int PAPER=0xfff4db, INK=0x10101c, DARK=0x181a2b, EDGE=0x36384c,
            MUTED=0xbcbccf, BLUE=0x57f7fd, RED=0xff6844, GOLD=0xffd436, MINT=0x52ffce;
    private static final int[] CUT={0,360,1100,1656,1992,TOTAL};
    private static final int[] COLORS={BLUE,RED,GOLD,MINT,RED};
    private static final String[] TITLE={"ONE TILE","KEYHOLE","SKYLINE","TAKEOVER","FULL RUN"};
    private static final String[] SUB={"改一格墙","钥匙孔","天际线","接手练习","高手示范"};
    private static final int[] HOOKS={1,81,221,253};

    // Controls are named as in frames.csv. A period separates tap groups.
    private record Card(int start,String keys,String zh,String en){}
    private static final Card[] CARDS={
        new Card(0,"TAB","按 Tab 看破障后的路线","Press Tab to compare the shortcut with the walk."),
        new Card(180,"LMB","木门改成高墙，多走十格","Paint a wall over the gate. The detour adds ten steps."),
        new Card(278,"Z","撤销，回到 16 格","Undo the wall to get the 16-step route back."),
        new Card(360,"J","打开三封挑战书","Open the three map challenges."),
        new Card(480,"1.ENTER","选择钥匙孔，回车载入","Choose Keyhole and press Enter to load it."),
        new Card(610,"ENTER","回车试跑，保持朝向","Press Enter to race. Keep the starting view."),
        new Card(684,"SHIFT+F","只用冲刺和射击，第 2 枪破印","Hold Shift and F. Shot two hits the seal."),
        new Card(810,"X","导出地图和本局录像","Export the map and run together in one .mazerun file."),
        new Card(922,"I.DOWN*2.SPACE","复盘本局，按两次下键再播放","Review the run. Tap Down twice to play at quarter speed."),
        new Card(1100,"ESC.J.3","回到工坊，选第三张挑战图","Return to the workshop and choose challenge three."),
        new Card(1250,"ENTER.I","载入天际线，复盘高手路线","Load Skyline and inspect the expert run."),
        new Card(1404,"]*4","按四次 ]，逐次看出钩","Tap the right bracket four times, once per hook."),
        new Card(1620,",.B","退一步，在第四钩前接手","Step back one tick. Take over just before hook four."),
        new Card(1734,"W+G.E+SHIFT","再出一钩，满能后化魔冲刺","Hook the seal. Transform and dash at full charge."),
        new Card(1828,"","练习通关，个人纪录不变","Practice clears leave your best time untouched."),
        new Card(1904,"ESC*2.V","回到工坊，播放完整示范","Back to the editor. Watch the whole expert run."),
        new Card(2035,"W+G","两钩高环，两钩封印","Two rings, then two seals. Four hooks in all."),
        new Card(2195,"W+E+SHIFT","化魔冲刺，撞过四道木门","Transform, dash and smash through four gates."),
        new Card(2280,"","不开枪，撞倒两名守卫","Two guards down. Zero shots fired.")
    };

    private record Frame(int route,int walk,int open,int tick,String keys){
        int routeSteps(){return route==1?walk:open;}
    }
    private final Frame[] frames=new Frame[TOTAL];
    private final Font title=font("Anton-Regular"), zh=font("NotoSansSC"),
            live=font("BarlowCondensed-BoldItalic"), mono=font("SpaceMono-Bold");
    private final BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
    private final Graphics2D g=image.createGraphics();
    private final byte[] raw=((DataBufferByte)image.getRaster().getDataBuffer()).getData();
    private final String twins=MazeMaker.create(0,42L);
    private final Maze maze=new Maze(twins);
    private final RoutePlan walk=RoutePlan.solve(twins,false), shortcut=RoutePlan.solve(twins,true);
    private final MapReplay expert=Challenges.expert(0,2);
    private final float[] height=new float[443];
    private final int[] kills=new int[443], hooks=new int[443];
    private final String[] expertKeys=new String[443];
    private final Map<Integer,Color> palette=new HashMap<>();
    private final Path base;
    private int f,section,accent,tick;
    private Card card;

    private static Font font(String name){
        try(InputStream input=WorkshopFilm.class.getResourceAsStream("/fonts/"+name+".ttf")){
            if(input==null)throw new IOException("Missing "+name);
            return Font.createFont(Font.TRUETYPE_FONT,input);
        }catch(Exception ex){throw new IllegalStateException(name,ex);}
    }

    private WorkshopFilm(Path base) throws IOException {
        this.base=base;
        List<String> data=Files.readAllLines(base.resolve("frames.csv"));
        check(data.size()==TOTAL+1 && walk.steps()==26 && shortcut.steps()==16,"Timeline or map changed");
        for(int i=0;i<TOTAL;i++){
            String[] s=data.get(i+1).split(",",-1);
            check(s.length==13 && Integer.parseInt(s[0])==i,"Unexpected frame "+i);
            String keys=s[11].toUpperCase(Locale.ROOT).replace("L-SHIFT","SHIFT")
                    .replace("BRUSH","LMB").replace("ESCAPE","ESC").replace("COMMA",",");
            frames[i]=new Frame(Integer.parseInt(s[5]),Integer.parseInt(s[6]),Integer.parseInt(s[7]),Integer.parseInt(s[10]),keys);
        }
        // Simulate once. Keep the guide's flight height and actions at every physics tick.
        check(expert.ticks()==442,"Skyline changed");
        Run run=expert.seek(0);
        Commands input=new Commands();
        expertKeys[0]="";
        for(int t=1;t<height.length;t++){
            expert.apply(run,input);
            expertKeys[t]=(input.forward>0?"W":"")+(input.grapple||input.heldRight?"+G":"")
                    +(input.transform?"+E":"")+(input.dash||input.heldShift?"+SHIFT":"");
            if(input.grapple)check(t==HOOKS[run.grapples],"Hook time");
            run.step(input);
            run.events.clear();
            height[t]=run.player.y;
            kills[t]=run.kills;
            hooks[t]=run.grapples;
        }
        check(run.grapples==4 && run.kills==2 && run.shots==0 && run.state==Run.State.CLEARED,"Expert finish");
        for(Card c:CARDS)check(zh.canDisplayUpTo(c.zh)<0,"Chinese font / "+c.zh);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static void check(boolean valid,String error){
        if(!valid)throw new IllegalStateException(error);
    }

    private void color(int rgb){g.setColor(palette.computeIfAbsent(rgb,Color::new));}
    private void box(int x,int y,int w,int h,int rgb){color(rgb);g.fillRect(x,y,w,h);}
    private void line(int x,int y,int xx,int yy,int width,int rgb){
        color(rgb);g.setStroke(new BasicStroke(width,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));
        g.drawLine(x,y,xx,yy);
    }
    private void shape(int color,int... points){
        Path2D p=new Path2D.Float();
        p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);
        p.closePath();
        color(color);g.fill(p);
    }
    private void diamond(int x,int y,int r,int rgb){
        shape(rgb,x,y-r,x+r,y,x,y+r,x-r,y);
    }
    private void slash(int x,int y,int w,int h,int tilt,int rgb){
        shape(rgb,x+tilt,y,x+w+tilt,y,x+w,y+h,x,y+h);
    }
    private void label(Font font,int pt,int ink,int x,int baseline,int maxWidth,int align,String word){
        if(word.isEmpty())return;
        check(font.canDisplayUpTo(word)<0,"Glyphs / "+word);
        Font face=font.deriveFont((float)pt);
        double w=face.getStringBounds(word,g.getFontRenderContext()).getWidth();
        float sx=(float)min(1,maxWidth/w);
        AffineTransform before=g.getTransform();
        g.translate(x-align*w*sx*.5,baseline);
        g.scale(sx,1);
        color(ink);g.setFont(face);g.drawString(word,0,0);
        g.setTransform(before);
    }
    private String s(String fmt,Object... args){return String.format(Locale.ROOT,fmt,args);}
    private void rail(){
        box(1600,0,320,900,INK);
        box(1600,0,4,900,accent);
        for(int j=0;j<3;j++)slash(1631+j*14,32,9,36,12,j==0?RED:j==1?BLUE:GOLD);
        label(title,33,PAPER,1687,66,138,0,"CUTLINE");
        label(mono,16,accent,1893,62,74,2,s("%02d/05",section+1));
        box(1632,95,260,3,EDGE);
        label(live,26,accent,1632,137,260,0,"MAZE WORKSHOP");
        label(title,61,PAPER,1630,213,264,0,TITLE[section]);
        label(zh,25,accent,1631,255,258,0,SUB[section]);
        box(1632,281,260,225,DARK);
        if(section==0)grid();
        else if(section==1)keyhole();
        else graph();
        for(int i=0;i<3;i++){
            int y=556+i*64;
            boolean active=completed(i);
            int rgb=active?accent:MUTED;
            if(i<2)line(1646,y+12,1646,y+52,3,EDGE);
            diamond(1646,y,13,rgb);
            if(!active)diamond(1646,y,9,INK);
            label(live,25,active?PAPER:MUTED,1672,y+8,133,0,rowTitle(i));
            label(mono,18,rgb,1890,y+7,94,2,rowData(i));
        }
        box(1632,729,260,3,EDGE);
        String cap=section==0?"GRID STEPS":s("%03d / %03d TICKS",tick,section==1?26:442);
        label(mono,17,MUTED,1633,774,260,0,cap);
        String result=section==0?Integer.toString(frames[f].routeSteps()):s("%.3f",tick/120.);
        label(title,78,accent,1631,864,226,0,result);
        label(live,32,PAPER,1889,860,section==0?156:38,2,section==0?"TILES":"S");
    }
    private boolean completed(int row){
        if(section==0)return row<2 || frames[f].walk>frames[f].open;
        if(section==1)return tick>=new int[]{1,23,26}[row];
        if(section==2)return tick>=new int[]{1,81,253}[row];
        return row==0?hooks[tick]==4:row==1?tick>=321:kills[tick]==2;
    }
    private String rowTitle(int i){
        if(section==0)return new String[]{"ON FOOT","GATES DOWN","SAVED"}[i];
        if(section==1)return new String[]{"BREAK GATE","HIT SEAL","FINISH"}[i];
        if(section==2)return new String[]{"FIRST RING","HIGH RING","SEAL HOOKS"}[i];
        return new String[]{"HOOKS","DEMON","GUARDS"}[i];
    }
    private String rowData(int i){
        if(section==0)return s("%02d",new int[]{frames[f].walk,frames[f].open,frames[f].walk-frames[f].open}[i]);
        if(section==1)return new String[]{"#001","#023","#026"}[i];
        if(section==2)return i==0?"#001":i==1?"#081":max(hooks[tick]-2,0)+" / 2";
        return i==0?hooks[tick]+" / 4":i==1?"#321":kills[tick]+" / 2";
    }

    private void route(RoutePlan plan,int rgb,int width){
        Path2D line=new Path2D.Float();
        int j=0;
        for(Maze.Point p:plan.path()){
            int x=1654+p.col()*12,y=310+p.row()*12;
            if(j++==0)line.moveTo(x,y);else line.lineTo(x,y);
        }
        color(rgb);g.setStroke(new BasicStroke(width,BasicStroke.CAP_SQUARE,BasicStroke.JOIN_MITER));
        g.draw(line);
    }
    private void grid(){
        boolean changed=frames[f].open==26, cut=frames[f].routeSteps()==16;
        for(int r=0;r<maze.depth;r++)for(int c=0;c<maze.width;c++){
            int x=1654+c*12,y=310+r*12;
            if(maze.at(c,r)=='#')box(x-6,y-6,12,12,EDGE);
            else box(x-1,y-1,2,2,0x505064);
        }
        if(!changed)route(cut?walk:shortcut,0x707082,3);
        route(cut?shortcut:walk,cut?GOLD:BLUE,5);
        for(var seal:maze.seals){
            int x=1654+seal.col()*12,y=310+seal.row()*12;
            diamond(x,y,11,INK);diamond(x,y,8,PAPER);diamond(x,y,4,INK);
        }
        int x=1762,y=406;
        if(changed){
            box(x-8,y-8,16,16,RED);
            line(x-4,y-4,x+4,y+4,3,INK);
            line(x-4,y+4,x+4,y-4,3,INK);
        }else{
            diamond(x,y,10,INK);diamond(x,y,7,GOLD);
        }
        int at=changed?192:f>=278?278:-60;
        if(f-at<30){
            color(RED);
            g.setStroke(new BasicStroke(3));
            int radius=12+(f-at)/2;
            g.drawRect(x-radius,y-radius,radius*2,radius*2);
        }
    }

    /** Diagram of the line of sight. The two impacts are physics ticks 1 and 23. */
    private void keyhole(){
        int x=1762,y=394;
        Shape clip=g.getClip();
        g.clipRect(1632,281,260,225);
        box(1632,281,260,225,tick>=26?0xf86848:0x9b3a37);
        for(int i=0;i<25;i++){
            double a=i*2*PI/25;
            int r=i%2==0?57:87;
            shape(0x4f2631,x+(int)(r*cos(a)),y+(int)(r*sin(a)),
                    x+(int)(200*cos(a-.11)),y+(int)(200*sin(a-.11)),
                    x+(int)(200*cos(a+.06)),y+(int)(200*sin(a+.06)));
        }
        g.setClip(clip);
        for(int i=0;i<4;i++){
            int radius=new int[]{91,84,78,67}[i];
            color(new int[]{INK,PAPER,GOLD,INK}[i]);
            g.fillOval(x-radius,y-radius,2*radius,2*radius);
        }
        for(int i=0;i<12;i++){
            double a=PI*i/6;
            int r=i%3==0?98:89;
            line(x+(int)(75*cos(a)),y+(int)(75*sin(a)),x+(int)(r*cos(a)),y+(int)(r*sin(a)),i%3==0?7:3,INK);
        }
        if(tick<23){
            diamond(x,y,53,BLUE);diamond(x,y,39,INK);
            diamond(x,y,28,PAPER);diamond(x,y,21,BLUE);
        }else{
            for(int i=0;i<8;i++){
                double a=i*PI/4;
                diamond(x+(int)(52*cos(a)),y+(int)(52*sin(a)),6,BLUE);
            }
            line(x-27,y,x-8,y+18,12,GOLD);
            line(x-13,y+19,x+28,y-23,12,GOLD);
        }
        if(tick==0){
            for(int i:new int[]{-1,1}){
                line(x-59,y-59*i,x+59,y+59*i,40,INK);
                line(x-59,y-59*i,x+59,y+59*i,28,PAPER);
                line(x-52,y-53*i,x+53,y+52*i,5,0xb66a44);
                diamond(x-45,y-45*i,5,INK);diamond(x+45,y+45*i,5,INK);
            }
        }
    }

    private int timeX(int index){return 1653+round(218*index/442f);}
    private int heightY(int index){return 461-round(height[index]*22);}
    private void curve(int from,int to,int ink){
        Path2D path=new Path2D.Float();
        path.moveTo(timeX(from),heightY(from));
        for(int i=from+1;i<=to;i++)path.lineTo(1653+218*i/442f,461-height[i]*22);
        g.setStroke(new BasicStroke(4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        color(ink);
        g.draw(path);
    }
    private void graph(){
        for(int y=461;y>=329;y-=44)line(1647,y,1876,y,2,EDGE);
        for(int i=0;i<HOOKS.length;i++){
            int mark=HOOKS[i];
            int x=timeX(mark),y=315+(i==3?27:0);
            int ink=tick>=mark?accent:MUTED;
            line(x,y+14,x,heightY(mark),2,ink);
            label(mono,17,ink,x,y,32,1,""+(i+1));
        }
        Path2D area=new Path2D.Float();
        area.moveTo(timeX(0),461);
        for(int i=0;i<=tick;i++)area.lineTo(timeX(i),heightY(i));
        area.lineTo(timeX(tick),461);
        area.closePath();
        color(0x30495a);g.fill(area);
        curve(tick,height.length-1,0x878ca1);
        curve(0,tick,BLUE);
        for(int mark:HOOKS){
            diamond(timeX(mark),heightY(mark),10,INK);
            diamond(timeX(mark),heightY(mark),7,tick>=mark?GOLD:PAPER);
        }
        int u=timeX(tick),v=heightY(tick);
        line(u,347,u,467,2,PAPER);
        diamond(u,v,13,INK);diamond(u,v,9,PAPER);diamond(u,v,5,RED);
        label(mono,16,MUTED,1647,492,133,0,"HEIGHT");
        label(mono,16,PAPER,1875,492,94,2,s("%.1f M",height[tick]));
    }

    private String controlsAt(int index){
        Frame sample=frames[index];
        if(index>=2035 && index<=2255){
            // Two 120 Hz ticks per displayed 60 Hz frame. Keep one-tick presses visible.
            return expertKeys[sample.tick-1]+"+"+expertKeys[sample.tick];
        }
        return sample.keys;
    }

    private static boolean held(String keys,String code){
        for(String key:keys.split("\\+"))if(key.equals(code))return true;
        return false;
    }
    private void keyRow(){
        if(card.keys.isEmpty()){
            slash(40,953,443,75,17,accent);
            label(live,43,INK,264,1004,396,1,section==3?"PRACTICE CLEAR":"0 SHOTS   /   2 GUARDS");
            return;
        }
        String[] keys=card.keys.split("[.+]");
        int count=keys.length;
        int[] widths=new int[count];
        int width=0;
        for(int i=0;i<count;i++){
            int chars=keys[i].length();
            widths[i]=max(81,chars*21+31);
            width+=widths[i];
        }
        int available=464-35*(count-1);
        float scale=min(1,available/(float)width);
        int x=266-(round(width*scale)+35*(count-1))/2;
        int at=0;
        for(int i=0;i<count;i++){
            String k=keys[i];
            String code=k.split("\\*")[0];
            boolean down=held(controlsAt(f),code);
            boolean recent=down;
            for(int d=1;d<10 && !recent && f-d>=card.start;d++)recent=held(controlsAt(f-d),code);
            int w=round(widths[i]*scale), y=down?961:954;
            box(x,965,w,69,EDGE);
            box(x,y,w,69,down?accent:PAPER);
            if(recent)box(x,y-7,w,7,accent);
            String name=k.replace("*"," ×");
            label(mono,32,INK,x+w/2,y+45,w-13,1,name);
            x+=w;at+=k.length();
            if(i+1<count){
                if(card.keys.charAt(at++)=='+'){
                    line(x+9,989,x+26,989,4,accent);line(x+18,980,x+18,998,4,accent);
                }else{
                    shape(accent,x+11,979,x+17,979,x+27,989,x+17,999,x+11,999,x+20,989);
                }
                x+=35;
            }
        }
    }
    private void captions(){
        box(0,900,W,180,INK);
        box(0,900,W,6,EDGE);
        for(int i=0;i<5;i++){
            int x=CUT[i]*W/TOTAL,end=min(f+1,CUT[i+1])*W/TOTAL;
            if(end>x)box(x,900,end-x,6,COLORS[i]);
            if(i>0)box(x-4,900,8,6,INK);
        }
        for(int x=0;x<525;x+=21)slash(x-30,907,5,173,42,DARK);
        slash(521,934,5,112,22,accent);
        keyRow();
        label(zh,42,PAPER,587,985,1060,0,card.zh);
        label(live,33,accent,588,1032,1055,0,card.en);
        line(1678,941,1678,1040,3,EDGE);
        label(mono,22,MUTED,1885,973,178,2,"WORKSHOP");
        label(mono,29,PAPER,1886,1023,181,2,s("00:%02d.%02d",f/60,f%60*100/60));
    }

    private void annotate(int frame){
        f=frame;
        section=0;
        while(f>=CUT[section+1])section++;
        tick=f<1250 && section>=2?0:frames[f].tick;
        accent=COLORS[section];
        card=CARDS[0];
        for(Card next:CARDS){
            if(next.start>f)break;
            card=next;
        }
        // Clip the margin explicitly so no glyph or decoration can cover a game pixel.
        g.setClip(1600,0,320,900);
        rail();
        g.setClip(0,900,W,180);
        captions();
        g.setClip(null);
    }

    private void stills(Path out) throws IOException{
        Files.createDirectories(out);
        try(var files=Files.list(base.resolve("stills"))){
            for(Path png:files.sorted().toList()){
                String file=png.getFileName().toString();
                if(!file.matches("[0-9]{4}\\.png"))continue;
                g.drawImage(ImageIO.read(png.toFile()),0,0,null);
                annotate(Integer.parseInt(file.substring(0,4)));
                ImageIO.write(image,"PNG",out.resolve(file).toFile());
            }
        }
        System.out.println("Workshop stills in "+out);
    }

    private void deliver(Path destination,Path chapters) throws IOException,InterruptedException{
        String filter="scale=in_range=full:out_range=tv:out_color_matrix=bt709,format=yuv420p,"
                +"addroi=x=0:y=0:w=272:h=144:qoffset=-3/7,"
                +"addroi=x=608:y=0:w=368:h=96:qoffset=-1/4,"
                +"addroi=x=1600:y=0:w=320:h=900:qoffset=-1/7,"
                +"addroi=x=0:y=900:w=1920:h=180:qoffset=-1/7,"
                +"setparams=range=tv:color_primaries=bt709:color_trc=bt709:colorspace=bt709";
        ProcessBuilder encode=new ProcessBuilder("ffmpeg","-v","error","-n","-f","rawvideo","-pix_fmt","bgr24",
                "-r","60","-s","1920x1080","-i","pipe:0","-i",base.resolve("master.wav").toString(),
                "-f","ffmetadata","-i",chapters.toString(),"-map","0:v","-map","1:a","-map_metadata","2",
                "-map_chapters","2","-vf",filter,"-c:v","libx264","-threads","4","-preset","medium",
                "-crf","18","-maxrate","7000k","-bufsize","9600k","-g","60","-force_key_frames",
                "0,6,18.333333,27.6,33.2","-pix_fmt","yuv420p",
                "-bsf:v","h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1",
                "-colorspace","bt709","-color_primaries",
                "bt709","-color_trc","bt709","-color_range","tv","-c:a","aac","-b:a","160k","-movflags",
                "+faststart",destination.toString());
        Process decoder=new ProcessBuilder("ffmpeg","-v","error","-nostdin","-threads","3","-i",
                base.resolve("master.mp4").toString(),"-pix_fmt","bgr24","-f","rawvideo","pipe:1")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        Process encoder=null;
        try{
            encoder=encode.redirectError(ProcessBuilder.Redirect.INHERIT).start();
            try(InputStream in=decoder.getInputStream();OutputStream out=encoder.getOutputStream()){
                byte[] frame=new byte[1600*900*3];
                for(int i=0;i<TOTAL;i++){
                    check(in.readNBytes(frame,0,frame.length)==frame.length,"Short decode at "+i);
                    for(int y=0;y<900;y++)System.arraycopy(frame,y*4800,raw,y*W*3,4800);
                    annotate(i);
                    out.write(raw);
                    if((i+1)%600==0)System.out.println((i+1)+" / "+TOTAL+" frames");
                }
                check(in.read()==-1,"Unexpected extra frames");
            }
            check(decoder.waitFor()==0 && encoder.waitFor()==0,"FFmpeg failed");
        }finally{
            if(decoder.isAlive())decoder.destroy();
            if(encoder!=null && encoder.isAlive())encoder.destroy();
        }
    }
    public static void main(String[] args) throws Exception {
        WorkshopFilm film=new WorkshopFilm(Path.of(args[0]));
        try{
            if(args[1].equals("--stills"))film.stills(Path.of(args[2]));
            else film.deliver(Path.of(args[1]),Path.of(args[2]));
        }finally{film.g.dispose();}
    }
}

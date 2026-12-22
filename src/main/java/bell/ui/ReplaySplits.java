package bell.ui;

import bell.Catalog;
import bell.Cutline;
import bell.RaceSplits;
import bell.RaceSplits.Row;
import bell.Session;
import bell.game.Trace;

import static bell.ui.Canvas.*;
import static bell.ui.Canvas.Face.*;
import static bell.ui.CourseChart.REFERENCE;
import static java.lang.Math.*;

/** The split sheet shares the viewer's playhead and never advances a second
 * simulation. Selecting a row seeks to its start so the turn is playable. */
final class ReplaySplits {
    private static final float LEFT_X=794, RIGHT_X=1532, FIRST=191;
    private final Canvas c;
    private final RaceSplits data;
    private final float stride;
    private final String[] durations,segments,totals;
    private final Trace[] routes;
    private final boolean compare;
    private int focus=-1;
    private float lastX=Float.NaN,lastY;

    ReplaySplits(Canvas canvas,RaceSplits splits,Trace route) {
        c=canvas;
        data=splits;
        compare=data.comparison!=RaceSplits.Reference.NONE;
        int n=data.rows.size();
        stride=min(50,452f/max(1,n));
        routes=new Trace[n];
        durations=new String[n];segments=new String[n];totals=new String[n];
        for(int i=0;i<n;i++) {
            Row row=data.rows.get(i);
            routes[i]=row.section(route);
            durations[i]=Catalog.time(row.duration());
            segments[i]=Catalog.diff(row.segmentDelta());
            totals[i]=compare?Catalog.diff(row.totalDelta()):Catalog.time(row.until());
        }
    }

    void resetPointer(){
        focus=-1;
        lastX=Float.NaN;
    }

    private int selectedRow(int current){
        return focus>=0?focus:current;
    }

    /** Follow the playhead on opening. A parked pointer must not steal a
     * keyboard selection, even when it happens to sit over another row. */
    Row point(float x,float y,double time,int move,boolean accept,boolean mouseClick){
        boolean moved=!Float.isNaN(lastX) && (x!=lastX || y!=lastY);
        lastX=x;lastY=y;
        if(mouseClick || moved){
            int row=(int)floor((y-FIRST)/stride);
            focus=x>=LEFT_X && x<RIGHT_X && row>=0 && row<data.rows.size()?row:-1;
        } else if(move!=0) {
            focus=floorMod(selectedRow(data.current(time))+move,data.rows.size());
        }
        // A click outside the table belongs to the other replay controls.
        if(accept && focus<0 && !mouseClick)focus=data.current(time);
        return focus<0?null:data.rows.get(focus);
    }

    static String title(Cutline a,Session s,Row row){
        String label=s.mode==Session.BELL?a.t("SEAL","封印"):
                s.mode==Session.SNOW?a.t("DRONE","无人机"):a.t("GATE","计时门");
        return switch(row.event()) {
            case OBJECTIVE -> label+"  "+(row.first()!=row.number()?Catalog.number(row.first())+"-":"")
                    +Catalog.number(row.number());
            case EXIT -> a.t("EXIT","出口")+(row.number()>0?" + "+Catalog.number(row.number()):"");
            case LOSS -> a.t("CAUGHT","失手");
        };
    }

    static String reference(Cutline a,RaceSplits.Reference comparison){
        return switch(comparison){
            case GUIDE -> a.t("S ROUTE","S 级示范");
            case BEST -> a.t("PERSONAL BEST","个人最佳");
            case RIVAL -> a.t("RIVAL","对手");
            case NONE -> "";
        };
    }

    void draw(Cutline a,RouteMap map,Session s,int accent,double time) {
        String reference=reference(a,data.comparison);
        c.rect(68,97,710,550,BLACK,.97f);
        c.rect(LEFT_X,97,RIGHT_X-LEFT_X,550,BLACK,.97f);
        int now=data.current(time);
        int selected=selectedRow(now);
        c.slash(68,97,194,47,10,accent,1);
        c.text(LABEL,title(a,s,data.rows.get(selected)),92,121,23,BLACK,LEFT,154);
        c.line(309,121,353,121,4,WHITE,1);
        c.text(LABEL,a.t("PLAYBACK","当前回放"),369,121,18,WHITE,LEFT,148);
        if(compare) {
            c.line(531,121,577,121,5,REFERENCE,1);
            c.circle(554,121,8,3,REFERENCE,1);
            c.text(LABEL,reference,596,121,18,REFERENCE,LEFT,170);
        }
        map.draw(s,data.reference,87,164,672,462,true,true,routes[selected],accent);

        c.slash(LEFT_X,97,194,47,10,accent,1);
        c.text(LABEL,a.t("SPLITS","分段计时"),817,121,24,BLACK,LEFT,160);
        if(compare)c.text(LABEL,a.t("VS   ","对比   ")+reference,1026,121,20,REFERENCE,LEFT,272);
        c.text(MONO,Catalog.time(time),1507,121,19,WHITE,RIGHT,182);
        c.text(LABEL,a.t("TARGET","目标"),834,168,16,MUTED,LEFT,166);
        c.text(LABEL,a.t("LEG TIME","用时"),1183,168,16,MUTED,RIGHT,159);
        if(compare)c.text(LABEL,a.t("LEG  +/-","本段差"),1344,168,16,MUTED,RIGHT,145);
        c.text(LABEL,compare?a.t("TOTAL  +/-","累计差"):a.t("TOTAL TIME","累计用时"),1507,168,16,MUTED,RIGHT,150);
        c.rect(810,186,706,1,0x575467);
        for(int i=0;i<data.rows.size();i++){
            Row row=data.rows.get(i);
            float y=FIRST+stride*i,cy=y+stride*.5f;
            boolean lost=i==data.mostTimeLost;
            c.rect(800,y,726,stride-1,i==focus?0x46485b:i==now?0x333546:
                    (i%2==0?0x1e1f2e:0x161624));
            if(i==now)c.tri(812,cy-7,812,cy+7,823,cy,accent,1);
            if(i==focus)c.rect(800,y,4,stride-1,WHITE);
            int ink=i==selected?accent:lost?GOLD:WHITE;
            c.text(LABEL,title(a,s,row),834,cy,17,ink,LEFT,125);
            if(data.longest>0) {
                float bar=(float)(row.duration()/data.longest);
                c.rect(964,cy-3,70,6,0x4e4f5e);
                c.rect(964,cy-3,70*bar,6,ink);
            }
            c.text(MONO,durations[i],1183,cy,17,WHITE,RIGHT,142);
            if(compare)c.text(MONO,segments[i],1344,cy,17,deltaColor(row.segmentDelta()),RIGHT,151);
            c.text(MONO,totals[i],1507,cy,17,compare?deltaColor(row.totalDelta()):accent,RIGHT,151);
        }
        c.rect(68,657,1464,54,BLACK,.97f);
        String instruction=data.rows.get(selected).event()==RaceSplits.Event.LOSS?
                a.t("UP / DOWN   Select     ENTER or click   Rewind     B   Take over",
                        "上下键选段    回车或点击跳回失手前    B 接手练习"):
                a.t("UP / DOWN   Select     ENTER or click   Go to start of leg     B   Time this leg",
                        "上下键选段    回车或点击跳到分段起点    B 计时练习");
        c.text(LABEL,instruction,94,683,20,WHITE,LEFT,810);
        if(data.mostTimeLost>=0) {
            int i=data.mostTimeLost;
            String loss=a.t("BIGGEST TIME LOSS   ","失时最多   ")+title(a,s,data.rows.get(i))+"   "+segments[i]+" s";
            c.text(LABEL,loss,1507,683,20,GOLD,RIGHT,566);
        } else if(compare) {
            c.text(LABEL,a.t("NEGATIVE   Faster than reference","负数表示快于对照路线"),1507,683,19,MINT,RIGHT,561);
        }
    }
}

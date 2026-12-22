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
    private int hover=-1;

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
            segments[i]=diff(row.segmentDelta());
            totals[i]=compare?diff(row.totalDelta()):Catalog.time(row.until());
        }
    }

    private static String diff(double d){
        if(!Double.isFinite(d))return "--";
        return abs(d)<.0005?"0.000":Catalog.diff(d);
    }

    private static int tint(double delta) {
        if(!Double.isFinite(delta) || abs(delta)<.0005)return MUTED;
        return delta>0?0xff836f:MINT;
    }

    double point(float x,float y){
        int row=(int)floor((y-FIRST)/stride);
        hover=x>=LEFT_X && x<RIGHT_X && row>=0 && row<data.rows.size()?row:-1;
        return hover<0?-1:data.rows.get(hover).from();
    }

    private String title(Cutline a,Session s,Row row){
        String label=s.mode==Session.BELL?a.t("SEAL","封印"):
                s.mode==Session.SNOW?a.t("DRONE","无人机"):a.t("GATE","计时门");
        return switch(row.event()) {
            case OBJECTIVE -> label+"  "+(row.first()!=row.number()?Catalog.number(row.first())+"-":"")
                    +Catalog.number(row.number());
            case EXIT -> a.t("EXIT","出口");
            case LOSS -> a.t("CAUGHT","失手");
        };
    }

    void draw(Cutline a,RouteMap map,Session s,int accent,double time) {
        String reference=switch(data.comparison){
            case GUIDE -> a.t("S ROUTE","S 级示范");
            case BEST -> a.t("PERSONAL BEST","个人最佳");
            case RIVAL -> a.t("RIVAL","对手");
            case NONE -> "";
        };
        c.rect(68,97,710,550,BLACK,.97f);
        c.rect(LEFT_X,97,RIGHT_X-LEFT_X,550,BLACK,.97f);
        int now=data.current(time);
        int selected=hover>=0?hover:now;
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
            c.rect(800,y,726,stride-1,i==hover?0x46485b:i==now?0x333546:
                    (i%2==0?0x1e1f2e:0x161624));
            if(i==now)c.tri(812,cy-7,812,cy+7,823,cy,accent,1);
            if(i==hover)c.rect(800,y,4,stride-1,WHITE);
            int ink=i==selected?accent:lost?GOLD:WHITE;
            c.text(LABEL,title(a,s,row),834,cy,17,ink,LEFT,125);
            if(data.longest>0) {
                float bar=(float)(row.duration()/data.longest);
                c.rect(964,cy-3,70,6,0x4e4f5e);
                c.rect(964,cy-3,70*bar,6,ink);
            }
            c.text(MONO,durations[i],1183,cy,17,WHITE,RIGHT,142);
            if(compare)c.text(MONO,segments[i],1344,cy,17,tint(row.segmentDelta()),RIGHT,151);
            c.text(MONO,totals[i],1507,cy,17,compare?tint(row.totalDelta()):accent,RIGHT,151);
        }
        c.rect(68,657,1464,54,BLACK,.97f);
        c.text(LABEL,a.t("CLICK A LEG   Jump to its start.   B   Practice from there.",
                "点击分段，跳到这一段的起点。按 B 从这里练习。"),94,683,20,WHITE,LEFT,810);
        if(data.mostTimeLost>=0) {
            int i=data.mostTimeLost;
            String loss=a.t("BIGGEST TIME LOSS   ","失时最多   ")+title(a,s,data.rows.get(i))+"   "+segments[i]+" s";
            c.text(LABEL,loss,1507,683,20,GOLD,RIGHT,566);
        } else if(compare) {
            c.text(LABEL,a.t("NEGATIVE   Faster than reference","负数表示快于对照路线"),1507,683,19,MINT,RIGHT,561);
        }
    }
}

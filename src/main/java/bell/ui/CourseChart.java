package bell.ui;

import bell.Session;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import java.util.List;

import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/**
 * Common north-up projection. Each game draws its actual, independently
 * simulated level through this small set of map primitives. Distances in
 * the level are metres, while the marker sizes are in UI pixels.
 */
public abstract class CourseChart {
    static final int REFERENCE=0xb4a2de;
    protected final Canvas c;
    protected float k;
    protected boolean live,detail;
    private float left=Float.POSITIVE_INFINITY,top=left,right=-left,bottom=-left;
    private float originX,originZ;
    private final Trail current=new Trail(), personalBest=new Trail();
    private Trail highlight;

    protected CourseChart(Canvas canvas){c=canvas;}

    protected final void include(float x,float z){
        left=min(left,x);top=min(top,z);
        right=max(right,x);bottom=max(bottom,z);
    }

    protected final float sx(float x){return originX+x*k;}
    protected final float sy(float z){return originZ+z*k;}

    protected final void line(float x,float z,float a,float b,float width,int color,float opacity){
        c.line(sx(x),sy(z),sx(a),sy(b),width,color,opacity);
    }

    protected final void diamond(float x,float z,float radius,int rgb) {
        c.diamond(sx(x),sy(z),radius+1.8f,BLACK,.96f);
        c.diamond(sx(x),sy(z),radius,rgb,1);
    }

    protected final void ring(float x,float z,float radius,int rgb) {
        float weight=detail?3:1.8f;
        c.circle(sx(x),sy(z),radius,weight+2.3f,BLACK,.94f);
        c.circle(sx(x),sy(z),radius,weight,rgb,1);
    }

    /** Draw the geography first, paths second, then interactive points. */
    protected abstract void terrain(Session s);
    protected abstract void markers(Session s);
    protected boolean covered(float x,float y,float z){return false;}

    final void paint(Session s,Trace old,float l,float t,float w,float h,boolean live,boolean detail,
                     Trace section,int ink) {
        this.live=live;this.detail=detail;
        float x0=left,z0=top,x1=right,z1=bottom;
        if(!live || detail) {
            current.prepare(s.trace);
            x0=min(x0,current.x0); z0=min(z0,current.z0);
            x1=max(x1,current.x1); z1=max(z1,current.z1);
        }
        boolean compare=old!=null && (!live || detail);
        if(compare) {
            personalBest.prepare(old);
            x0=min(x0,personalBest.x0); z0=min(z0,personalBest.z0);
            x1=max(x1,personalBest.x1); z1=max(z1,personalBest.z1);
        }
        if(section!=null) {
            if(highlight==null)highlight=new Trail();
            highlight.prepare(section);
            x0=min(x0,highlight.x0); z0=min(z0,highlight.z0);
            x1=max(x1,highlight.x1); z1=max(z1,highlight.z1);
        }
        // A drone can be hit far outside the player's path, even before
        // leaving the starting line. Include all markers and the runner.
        for(Trace.Split split:s.trace.splits) {
            x0=min(x0,split.x());z0=min(z0,split.z());
            x1=max(x1,split.x());z1=max(z1,split.z());
        }
        Runner p=s.player;
        x0=min(x0,p.x);z0=min(z0,p.z);x1=max(x1,p.x);z1=max(z1,p.z);
        boolean compact=live&&!detail;
        float margin=s.bell!=null?(compact?3:5):(compact?6:14);
        k=min((w-2*margin)/(x1-x0),(h-2*margin)/(z1-z0));
        if(!(k>0))return;
        originX=l+(w-(x1-x0)*k)*.5f-x0*k;
        originZ=t+(h-(z1-z0)*k)*.5f-z0*k;

        c.rect(l-7,t-7,w+14,h+14,BLACK,live&&!detail?.84f:.96f);
        if(s.bell==null&&detail) grid(l,t,w,h);
        terrain(s);
        if(compare) personalBest.stroke(REFERENCE,4.2f,.92f);
        if(!live||detail) current.stroke(WHITE,live?2.4f:3.1f,1);
        if(section!=null && !section.points.isEmpty()){
            highlight.stroke(ink,6.5f,1);
            Trace.Sample start=section.points.get(0),end=section.points.get(section.points.size()-1);
            ring(start.x(),start.z(),10,ink);
            diamond(end.x(),end.z(),7,ink);
        }
        markers(s);
        if(live && compare) {
            Trace.Sample ghost=old.position((float)s.time());
            if(ghost!=null)ring(ghost.x(),ghost.z(),9.5f,REFERENCE);
        }
        if(!s.trace.points.isEmpty()&&(!live||detail)) {
            Trace.Sample first=s.trace.points.get(0);
            ring(first.x(),first.z(),7.8f,GOLD);
        }
        if(live||!s.ended()) {
            float radius=detail?12:7;
            arrow(p,radius+2.7f,BLACK);
            arrow(p,radius,WHITE);
        } else {
            // A run ends a few metres inside a gate's trigger. A single flag
            // on the last sample stays readable even on a narrow course.
            float x=sx(p.x),y=sy(p.z);
            boolean complete=s.state()==Run.State.CLEARED;
            c.diamond(x,y,16,BLACK,1);
            c.diamond(x,y,13,complete?MINT:RED,1);
            if(complete) {
                c.line(x-5,y-1,x-1,y+3,3,BLACK,1);
                c.line(x-2,y+3,x+5,y-4,3,BLACK,1);
            } else {
                c.line(x-4,y-4,x+4,y+4,3,BLACK,1);
                c.line(x-4,y+4,x+4,y-4,3,BLACK,1);
            }
        }
    }

    private void grid(float l,float t,float w,float h){
        int spacing=k>=3?10:20;
        float step=spacing*k;
        if(step<8)return;
        for(float ax=l+(originX-l)%step;ax<=l+w;ax+=step)
            if(ax>=l)c.rect(ax,t,1,h,0x36394d,.39f);
        for(float ay=t+(originZ-t)%step;ay<=t+h;ay+=step)
            if(ay>=t)c.rect(l,ay,w,1,0x36394d,.39f);
        // The north arrow and scale need room in the outer margin.
        if(sx(left)-l<step+18||sy(top)<t||step>94)return;
        float ax=l+17,ay=t+36;
        c.tri(ax,ay-15,ax-7,ay+4,ax,ay+1,MUTED,.9f);
        c.tri(ax,ay-15,ax+7,ay+4,ax,ay+1,MUTED,.55f);
        c.centre("N",ax,t+10,10,MUTED);
        c.rect(l+4,t+h-10,step,2,MUTED,.85f);
        for(int i=0;i<=2;i++)c.rect(l+4+(step-1)*.5f*i,t+h-14,1,7,MUTED,.85f);
        c.text(Face.MONO,spacing+" m",l+4+step*.5f,t+h-25,10,MUTED,MID,step);
    }

    private void arrow(Runner p,float r,int rgb){
        float x=sx(p.x),y=sy(p.z),dx=(float)sin(p.yaw),dy=(float)-cos(p.yaw);
        c.tri(x+dx*r*1.27f,y+dy*r*1.27f,x+dy*r*.73f-dx*r*.71f,
                y-dx*r*.73f-dy*r*.71f,x-dy*r*.73f-dx*r*.71f,
                y+dx*r*.73f-dy*r*.71f,rgb,1);
    }

    /**
     * Freeze the line segments once per new sample. The cached lines stay
     * in world space so changes of window size need no geometry queries.
     */
    private final class Trail {
        private static final int LIMIT=1150;
        private final float[] segments=new float[LIMIT*4];
        private Trace source;
        private Trace.Sample last;
        private int samples,used;
        private float x0,z0,x1,z1;
        void prepare(Trace trace) {
            List<Trace.Sample> list=trace.points;
            int n=list.size();
            Trace.Sample endpoint=n==0?null:list.get(n-1);
            if(source==trace&&samples==n&&last==endpoint)return;
            source=trace;samples=n;last=endpoint;
            x0=z0=Float.POSITIVE_INFINITY;x1=z1=Float.NEGATIVE_INFINITY;
            used=0;
            for(Trace.Sample p:list) {
                x0=min(x0,p.x());z0=min(z0,p.z());
                x1=max(x1,p.x());z1=max(z1,p.z());
            }
            int skip=max(1,(n+LIMIT-2)/LIMIT);
            for(int i=0;i<n-1;i+=skip) {
                Trace.Sample a=list.get(i),b=list.get(min(i+skip,n-1));
                if(hypot(a.x()-b.x(),a.z()-b.z())>=max(8,skip*3f))continue;
                if(covered((a.x()+b.x())*.5f,(a.y()+b.y())*.5f,(a.z()+b.z())*.5f))continue;
                segments[used++]=a.x();segments[used++]=a.z();
                segments[used++]=b.x();segments[used++]=b.z();
            }
        }

        void stroke(int color,float thickness,float alpha){
            for(int pass=0;pass<2;pass++)for(int i=0;i<used;i+=4) {
                line(segments[i],segments[i+1],segments[i+2],segments[i+3],
                        pass==0?thickness+2:thickness,pass==0?BLACK:color,pass==0?.65f:alpha);
            }
        }
    }
}

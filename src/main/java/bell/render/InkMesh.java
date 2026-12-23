package bell.render;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;

import java.util.Arrays;

import static java.lang.Math.*;

/** A pen for building batches of flat-shaded triangles in local coordinates.
 * Transforms are applied to vertices on the CPU. All normals are generated
 * from the transformed triangles, including for non-uniform scales. */
public final class InkMesh {
    public static final int PLAIN=0, PLASTER=1, WOOD=2, STONE=3, ROAD=4, CLOTH=5, METAL=6,
            LEAF=7, GHOST=8, SKYLINE=9, SHADOW=10, FLAME=11;
    private static final int STRIDE=9;
    private float[] buffer = new float[STRIDE * 4096];
    private int n, level;
    private final float[][] stack = new float[64][12];
    private float[] t = stack[0];
    private float glow, material;
    private float x0,y0,z0,x1,y1,z1;

    public InkMesh() { clear(); }

    public void clear() {
        n=0; level=0; t=stack[0];
        Arrays.fill(t, 0);
        t[0]=t[5]=t[10]=1;
        x0=y0=z0=Float.POSITIVE_INFINITY;
        x1=y1=z1=Float.NEGATIVE_INFINITY;
        glow=material=0;
    }

    public int size() { return n / STRIDE; }
    public int depth() { return level; }
    public void glow(float strength) { glow=strength; }
    public void mat(int value) { material=value; }

    public void push() {
        float[] next=stack[++level];
        System.arraycopy(t,0,next,0,12);
        t=next;
    }

    public void pop() { t=stack[--level]; }

    public void translate(float x,float y,float z) {
        for (int i=0;i<12;i+=4) t[i+3] += t[i]*x+t[i+1]*y+t[i+2]*z;
    }

    /** Resolve an attachment point in the same space as the submitted vertices. */
    void point(float x,float y,float z,float[] out,int offset){
        for(int i=0;i<12;i+=4)out[offset++]=t[i]*x+t[i+1]*y+t[i+2]*z+t[i+3];
    }

    public void scale(float x,float y,float z) {
        for (int i=0;i<12;i+=4) { t[i]*=x; t[i+1]*=y; t[i+2]*=z; }
    }

    private void rotate(int a,int b,float degrees) {
        double angle = toRadians(degrees);
        float c=(float)cos(angle), s=(float)sin(angle);
        for (int i=0;i<12;i+=4) {
            float u=t[i+a], v=t[i+b];
            t[i+a]=u*c+v*s; t[i+b]=v*c-u*s;
        }
    }

    public void rotateX(float deg) { rotate(1,2,deg); }
    public void rotateY(float deg) { rotate(2,0,deg); }
    public void rotateZ(float deg) { rotate(0,1,deg); }

    private void vertex(float x,float y,float z,float nx,float ny,float nz,float rgb) {
        x0=min(x0,x); y0=min(y0,y); z0=min(z0,z);
        x1=max(x1,x); y1=max(y1,y); z1=max(z1,z);
        buffer[n++]=x; buffer[n++]=y; buffer[n++]=z;
        buffer[n++]=nx; buffer[n++]=ny; buffer[n++]=nz;
        buffer[n++]=rgb; buffer[n++]=glow; buffer[n++]=material;
    }

    public void tri(float x,float y,float z, float a,float b,float c, float d,float e,float f,int rgb) {
        float ax=t[0]*x+t[1]*y+t[2]*z+t[3], ay=t[4]*x+t[5]*y+t[6]*z+t[7], az=t[8]*x+t[9]*y+t[10]*z+t[11];
        float bx=t[0]*a+t[1]*b+t[2]*c+t[3], by=t[4]*a+t[5]*b+t[6]*c+t[7], bz=t[8]*a+t[9]*b+t[10]*c+t[11];
        float cx=t[0]*d+t[1]*e+t[2]*f+t[3], cy=t[4]*d+t[5]*e+t[6]*f+t[7], cz=t[8]*d+t[9]*e+t[10]*f+t[11];
        float nx=(by-ay)*(cz-az)-(bz-az)*(cy-ay);
        float ny=(bz-az)*(cx-ax)-(bx-ax)*(cz-az);
        float nz=(bx-ax)*(cy-ay)-(by-ay)*(cx-ax);
        float norm=(float)sqrt(nx*nx+ny*ny+nz*nz);
        if (norm < 1e-10f) return;
        nx/=norm; ny/=norm; nz/=norm;
        float packed=Float.intBitsToFloat(0xfe000000|((rgb&255)<<16)|(rgb&0xff00)|(rgb>>16&255));
        if (n + 3 * STRIDE > buffer.length) buffer=Arrays.copyOf(buffer,buffer.length*2);
        vertex(ax,ay,az,nx,ny,nz,packed);
        vertex(bx,by,bz,nx,ny,nz,packed);
        vertex(cx,cy,cz,nx,ny,nz,packed);
    }

    public void quad(float x,float y,float z, float a,float b,float c,
                     float d,float e,float f, float g,float h,float i,int rgb) {
        tri(x,y,z, a,b,c, d,e,f,rgb);
        tri(x,y,z, d,e,f, g,h,i,rgb);
    }

    public void box(float x,float y,float z,float w,float h,float d,int rgb) {
        float l=x-w*.5f, r=x+w*.5f, a=y-h*.5f, b=y+h*.5f, s=z-d*.5f, t=z+d*.5f;
        quad(l,a,t, r,a,t, r,b,t, l,b,t,rgb);
        quad(r,a,s, l,a,s, l,b,s, r,b,s,rgb);
        quad(l,a,s, l,a,t, l,b,t, l,b,s,rgb);
        quad(r,a,t, r,a,s, r,b,s, r,b,t,rgb);
        quad(l,b,t, r,b,t, r,b,s, l,b,s,rgb);
        quad(l,a,s, r,a,s, r,a,t, l,a,t,rgb);
    }

    /** Capped prism between arbitrary endpoints, with optional taper. */
    public void rod(float x,float y,float z, float a,float b,float c, float r0,float r1,int sides,int rgb) {
        float dx=a-x, dy=b-y, dz=c-z;
        float length=(float)sqrt(dx*dx+dy*dy+dz*dz);
        if (length < .000001f) return;
        dx/=length; dy/=length; dz/=length;
        float ux,uy,uz;
        if (abs(dy)>.99f) { ux=dy; uy=-dx; uz=0; }
        else { ux=-dz; uy=0; uz=dx; }
        float len=(float)sqrt(ux*ux+uy*uy+uz*uz);
        ux/=len; uy/=len; uz/=len;
        float vx=dy*uz-dz*uy, vy=dz*ux-dx*uz, vz=dx*uy-dy*ux;
        float px=ux,py=uy,pz=uz;
        float sa=(float)sin(PI*2/sides), ca=(float)cos(PI*2/sides);
        float s=0,co=1;
        for (int i=1;i<=sides;i++) {
            float q=co*ca-s*sa;
            s=co*sa+s*ca; co=q;
            float qx=ux*co+vx*s,qy=uy*co+vy*s,qz=uz*co+vz*s;
            quad(x+px*r0,y+py*r0,z+pz*r0, x+qx*r0,y+qy*r0,z+qz*r0,
                    a+qx*r1,b+qy*r1,c+qz*r1, a+px*r1,b+py*r1,c+pz*r1,rgb);
            if (r0>0) tri(x,y,z,x+qx*r0,y+qy*r0,z+qz*r0,x+px*r0,y+py*r0,z+pz*r0,rgb);
            if (r1>0) tri(a,b,c,a+px*r1,b+py*r1,c+pz*r1,a+qx*r1,b+qy*r1,c+qz*r1,rgb);
            px=qx; py=qy; pz=qz;
        }
    }

    /** Ring in the local XY plane, facing the player at zero yaw. */
    public void ring(float x,float y,float z,float radius,float thickness,int sides,int rgb) {
        float r=radius-thickness;
        float u=1,v=0;
        for (int i=1;i<=sides;i++) {
            float a=(float)cos(PI*2*i/sides), b=(float)sin(PI*2*i/sides);
            quad(x+u*r,y+v*r,z,x+u*radius,y+v*radius,z,
                    x+a*radius,y+b*radius,z,x+a*r,y+b*r,z,rgb);
            u=a; v=b;
        }
    }

    /** An uploaded batch can be immutable scenery or a reused dynamic effect buffer. */
    public static final class Batch implements Disposable {
        private Mesh mesh;
        private final boolean fixed;
        private int count, capacity;
        public float x,y,z,w,h,d;

        public Batch(boolean fixed) { this.fixed=fixed; }
        public int triangles() { return count / 3; }
        public void set(InkMesh data) {
            if (data.level != 0) throw new IllegalStateException("Unbalanced mesh transforms");
            count=data.size();
            if (count==0) return;
            // Scenery keeps its exact size across edits. Dynamic effects can
            // reuse a larger buffer when the number of particles falls.
            if (fixed ? count != capacity : count > capacity) {
                if (mesh != null) mesh.dispose();
                capacity=fixed ? count : max(2048,Integer.highestOneBit(count)*2);
                mesh=new Mesh(fixed,capacity,0,VertexAttribute.Position(),VertexAttribute.Normal(),
                        VertexAttribute.ColorPacked(),VertexAttribute.TexCoords(0));
            }
            mesh.setVertices(data.buffer,0,data.n);
            x=(data.x0+data.x1)*.5f; y=(data.y0+data.y1)*.5f; z=(data.z0+data.z1)*.5f;
            w=(data.x1-data.x0)*.5f+.05f; h=(data.y1-data.y0)*.5f+.05f; d=(data.z1-data.z0)*.5f+.05f;
        }

        public void draw(ShaderProgram shader) {
            if (count>0) mesh.render(shader,GL20.GL_TRIANGLES,0,count);
        }

        @Override public void dispose() {
            if (mesh!=null) mesh.dispose();
            mesh=null;
            count=capacity=0;
        }
    }
}

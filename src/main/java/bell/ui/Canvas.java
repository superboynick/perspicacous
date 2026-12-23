package bell.ui;

import bell.Catalog;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

import java.util.Random;
import static java.lang.Math.*;

/** Top-left coordinates inside a 1600 by 900 safe area. Backgrounds bleed to any aspect ratio. */
public final class Canvas implements Disposable {
    public static final int BLACK=0x10101a, NAVY=0x1d2130, WHITE=0xfff6e4, MUTED=0xb9bbc3,
            RED=0xff4526, GOLD=0xffd733, ICE=0x57f7fd, MINT=0x52ffce, PLUM=0xe08dff;
    public enum Face { TITLE, LABEL, MONO, HAN, HEADLINE }
    public static final int LEFT=0, MID=1, RIGHT=2;

    static int deltaColor(double seconds){
        if(!Double.isFinite(seconds) || abs(seconds)<.0005)return MUTED;
        return seconds>0?0xff836f:MINT;
    }

    private final SpriteBatch batch = new SpriteBatch(4096);
    private final GlyphLayout layout = new GlyphLayout();
    private final float[] vertices=new float[20];
    private final Matrix4 projection=new Matrix4();
    // HUD glyphs and solid shapes can share a draw call even when interleaved.
    private final PixmapPacker atlas=new PixmapPacker(2048,2048,Pixmap.Format.RGBA8888,3,false);
    private final Texture white, speckle;
    private final float whiteU,whiteV;
    private final Texture[] art=new Texture[Catalog.MODES];
    private final BitmapFont[] fonts=new BitmapFont[Face.values().length];
    private float scale;
    public float left,right,top,bottom,span,height;

    public Canvas() {
        atlas.setTransparentColor(new Color(1,1,1,0));
        Pixmap pixel=new Pixmap(4,4,Pixmap.Format.RGBA8888);
        pixel.setColor(1,1,1,1); pixel.fill();
        // Sample a constant white centre so even thin lines avoid nearby glyphs.
        var solid=atlas.pack(pixel);
        whiteU=(solid.getX()+2f)/atlas.getPageWidth();
        whiteV=(solid.getY()+2f)/atlas.getPageHeight();
        pixel.dispose();
        Pixmap dots=new Pixmap(256,256,Pixmap.Format.RGBA8888);
        Random random=new Random(60291);
        for(int i=0;i<65536;i++) {
            int v=random.nextInt(256);
            dots.drawPixel(i%256,i/256,0xffffff00|v);
        }
        speckle=new Texture(dots); dots.dispose();
        speckle.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
        for(int i=0;i<art.length;i++) {
            art[i]=new Texture(Gdx.files.internal("art/"+Catalog.KEYS[i]+".png"),true);
            art[i].setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
        }
        StringBuilder ascii=new StringBuilder();
        for(int i=32;i<127;i++) ascii.append((char)i);
        String latin=ascii+"·×°";
        fonts[0]=font("Anton-Regular",174,latin,null);
        fonts[1]=font("BarlowCondensed-BoldItalic",78,latin,atlas);
        fonts[2]=font("SpaceMono-Bold",102,latin,atlas);
        fonts[3]=font("NotoSansSC",64,Gdx.files.internal("fonts/glyphs.txt").readString("UTF-8"),atlas);
        fonts[4]=font("NotoSansSC",144," 暂停操作指南设置退出游戏？过关失手终钟地牢钟狱",null);
        white=solid.page.getTexture();
        resize();
    }

    private BitmapFont font(String id,int size,String chars,PixmapPacker packer) {
        FreeTypeFontGenerator generator=new FreeTypeFontGenerator(Gdx.files.internal("fonts/"+id+".ttf"));
        FreeTypeFontGenerator.FreeTypeFontParameter p=new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.characters=chars;
        p.packer=packer;
        p.size=size;
        p.kerning=!id.equals("NotoSansSC");
        p.magFilter=Texture.TextureFilter.Linear;
        p.minFilter=Texture.TextureFilter.MipMapLinearLinear;
        p.genMipMaps=true;
        BitmapFont result=generator.generateFont(p);
        result.setUseIntegerPositions(false);
        generator.dispose();
        return result;
    }

    public void resize() {
        resize(max(1,Gdx.graphics.getWidth()),max(1,Gdx.graphics.getHeight()));
    }

    public void resize(int w,int h) {
        scale=min(w/1600f,h/900f);
        span=w/scale; height=h/scale;
        left=(1600-span)*.5f; top=(900-height)*.5f;
        right=1600-left; bottom=900-top;
        projection.setToOrtho2D(left,top,span,height);
        batch.setProjectionMatrix(projection);
    }

    public float mouseX(int x){return left+x/scale;}
    public float mouseY(int y){return top+y/scale;}
    /** Keep a feature visible at small sizes, in the current drawing target's pixels. */
    public float atLeastPixels(float size,float minimum){return max(size,minimum/scale);}
    public void begin(){
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        batch.begin(); batch.enableBlending();
        batch.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
    }
    public void end(){batch.end();}

    private static float packed(int c,float alpha) {
        int a=(int)(255*max(0,min(1,alpha)))&254;
        return Float.intBitsToFloat(a<<24 | (c&255)<<16 | (c&0xff00) | (c>>16&255));
    }

    private void vertex(int i,float x,float y,float color,float u,float v) {
        vertices[i]=x; vertices[i+1]=900-y; vertices[i+2]=color; vertices[i+3]=u; vertices[i+4]=v;
    }

    private void solid(int i,float x,float y,float color) {
        vertex(i,x,y,color,whiteU,whiteV);
    }

    private void color(int c,float alpha) {
        batch.setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,alpha);
    }

    public void rect(float x,float y,float w,float h,int c) { rect(x,y,w,h,c,1); }
    public void rect(float x,float y,float w,float h,int c,float alpha) {
        if (w<=0 || h<=0 || alpha<=0) return;
        color(c,alpha); batch.draw(white,x,900-y-h,w,h,whiteU,whiteV,whiteU,whiteV);
    }
    public void fill(int c,float alpha) { rect(left,top,span,height,c,alpha); }

    public void grain(int c,float amount){
        color(c,amount); batch.draw(speckle,left,top,span,height,0,0,span/256,height/256);
    }

    public void quad(float a,float b,float c,float d,float e,float f,float g,float h,int rgb,float alpha) {
        float col=packed(rgb,alpha);
        solid(0,a,b,col);solid(5,c,d,col);
        solid(10,e,f,col);solid(15,g,h,col);
        batch.draw(white,vertices,0,20);
    }

    public void tri(float a,float b,float c,float d,float e,float f,int rgb,float alpha){
        quad(a,b,c,d,e,f,e,f,rgb,alpha);
    }

    public void slash(float x,float y,float w,float h,float slant,int c,float alpha) {
        quad(x+slant,y,x+w+slant,y,x+w,y+h,x,y+h,c,alpha);
    }

    public void line(float x1,float y1,float x2,float y2,float thickness,int rgb,float alpha) {
        float dx=x2-x1,dy=y2-y1;
        float length=(float)hypot(dx,dy);
        if (length<.001f) return;
        float tx=-dy/length*thickness*.5f,ty=dx/length*thickness*.5f;
        quad(x1+tx,y1+ty,x2+tx,y2+ty,x2-tx,y2-ty,x1-tx,y1-ty,rgb,alpha);
    }

    public void diamond(float cx,float cy,float r,int c,float a){
        quad(cx-r,cy,cx,cy-r,cx+r,cy,cx,cy+r,c,a);
    }

    public void circle(float x,float y,float r,float thick,int rgb,float alpha){
        float px=x+r,py=y;
        int n=r>20?32:14;
        for(int i=1;i<=n;i++){
            float ax=x+r*(float)cos(i*PI*2/n),ay=y+r*(float)sin(i*PI*2/n);
            line(px,py,ax,ay,thick,rgb,alpha);px=ax;py=ay;
        }
    }

    public void arrow(float x,float y,float r,boolean forward,int c) {
        int s=forward?1:-1;
        quad(x-r*s,y-r,x,y-r,x+r*s,y,x,y,c,1);
        quad(x-r*s,y+r,x,y+r,x+r*s,y,x,y,c,1);
    }

    public void gradient(float x,float y,float w,float h,int color,float start,float end,boolean vertical){
        float a=packed(color,start),b=packed(color,end);
        solid(0,x,y,a);solid(5,x+w,y,vertical?a:b);
        solid(10,x+w,y+h,b);solid(15,x,y+h,vertical?b:a);
        batch.draw(white,vertices,0,20);
    }

    public void background(int mode) {
        Texture t=art[mode];
        float s=max(span/t.getWidth(),height/t.getHeight());
        float w=t.getWidth()*s,h=t.getHeight()*s;
        color(0xffffff,1);batch.draw(t,800-w*.5f,450-h*.5f,w,h);
    }

    /** Crop the illustration into a parallelogram without shearing the artwork. */
    public void poster(int mode,float x,float y,float w,float h,float slant,float focal,float dim) {
        Texture t=art[mode];
        float tw=h*t.getWidth()/t.getHeight();
        float u=focal-(w+slant)*.5f/tw;
        u=min(1-(w+slant)/tw,max(0,u));
        int v=(int)(255*dim);
        float col=packed((v<<16)|(v<<8)|v,1);
        vertex(0,x+slant,y,col,u+slant/tw,0);
        vertex(5,x+w+slant,y,col,u+(w+slant)/tw,0);
        vertex(10,x+w,y+h,col,u+w/tw,1);
        vertex(15,x,y+h,col,u,1);
        batch.draw(t,vertices,0,20);
    }

    private static boolean needsHan(String s) {
        for(int i=0;i<s.length();i++) if(s.charAt(i)>255) return true;
        return false;
    }

    private BitmapFont configure(Face face,String s,float height) {
        if (needsHan(s)) {
            face=Face.HAN;
            if(height>44) {
                face=Face.HEADLINE;
                for (int i=0;i<s.length();i++)
                    if(fonts[4].getData().getGlyph(s.charAt(i))==null) {face=Face.HAN;break;}
            }
        }
        BitmapFont font=fonts[face.ordinal()];
        float scale=height/(font.getCapHeight()/font.getData().scaleY);
        font.getData().setScale(face==Face.HAN||face==Face.HEADLINE?scale*.86f:scale);
        return font;
    }

    public float measure(Face face,String text,float size) {
        BitmapFont font=configure(face,text,size);
        layout.setText(font,text);
        return layout.width;
    }

    public void text(Face face,String text,float x,float y,float size,int rgb,int align,float width) {
        if(text==null||text.isEmpty()) return;
        BitmapFont font=configure(face,text,size);
        font.setColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,1);
        layout.setText(font,text);
        if(width>0 && layout.width>width){
            float change=width/layout.width;
            font.getData().setScale(font.getData().scaleX*change,font.getData().scaleY*change);
            layout.setText(font,text);
        }
        float top=y-layout.height*.5f;
        if(font==fonts[Face.HAN.ordinal()]||font==fonts[Face.HEADLINE.ordinal()]) top+=size*.025f;
        font.draw(batch,layout,x-(align==MID?layout.width*.5f:align==RIGHT?layout.width:0),900-top);
    }

    public void title(String s,float x,float y,float size,int c) { text(Face.TITLE,s,x,y,size,c,LEFT,0); }
    public void label(String s,float x,float y,float size,int c) { text(Face.LABEL,s,x,y,size,c,LEFT,0); }
    public void mono(String s,float x,float y,float size,int c) { text(Face.MONO,s,x,y,size,c,LEFT,0); }
    public void centre(String s,float x,float y,float size,int c) { text(Face.LABEL,s,x,y,size,c,MID,0); }
    public void right(String s,float x,float y,float size,int c) { text(Face.LABEL,s,x,y,size,c,RIGHT,0); }

    @Override public void dispose() {
        batch.dispose(); speckle.dispose();
        for(BitmapFont font:fonts)font.dispose();
        // Shared fonts do not own textures. Release each atlas page exactly once.
        for(var page:atlas.getPages())page.getTexture().dispose();
        atlas.dispose();
        for(Texture t:art)t.dispose();
    }
}

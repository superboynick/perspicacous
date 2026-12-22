import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Run at the repository root. Use --versus for the split-screen launcher. */
public final class BuildIcon {
    private static final int[] SIZES={16,24,32,48,64,128,256};
    private static void polygon(Graphics2D g,int color,int...xy) {
        int n=xy.length/2;
        int[] x=new int[n],y=new int[n];
        for(int i=0;i<n;i++){ x[i]=xy[2*i];y[i]=xy[2*i+1]; }
        g.setColor(new Color(color));
        g.fillPolygon(x,y,n);
    }

    private static byte[] icon(int size,boolean versus) throws Exception {
        BufferedImage image=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size/256.,size/256.);
        polygon(g,0x111221, 3,43,41,5,219,5,253,39,253,213,216,251,40,251,3,214);
        if(versus) {
            polygon(g,0x57f7fd, 19,56,75,56,125,196,116,218,79,218);
            polygon(g,0xffd733, 182,56,237,56,176,218,127,218);
            polygon(g,0xfff6e4, 91,56,165,56,127,156);
        }else{
            polygon(g,0xfd4828, 20,200,74,55,119,55,65,200);
            polygon(g,0x50efff, 81,200,135,55,179,55,125,200);
            polygon(g,0xffdc34, 141,200,195,55,239,55,185,200);
        }
        g.dispose();
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        ImageIO.write(image,"png",bytes);
        return bytes.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        boolean versus=args.length>0&&args[0].equals("--versus");
        Path dest=versus?Path.of("versus/src/main/resources/versus/icons"):Path.of("src/main/resources/icons");
        Files.createDirectories(dest);
        byte[][] icons=new byte[SIZES.length][];
        int header=6+16*icons.length,total=header;
        for(int i=0;i<icons.length;i++) {
            icons[i]=icon(SIZES[i],versus);
            total+=icons[i].length;
            Files.write(dest.resolve("mark"+SIZES[i]+".png"),icons[i]);
        }
        ByteBuffer data=ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        data.putShort((short)0).putShort((short)1).putShort((short)icons.length);
        int offset=header;
        for(int i=0;i<icons.length;i++) {
            data.put((byte)SIZES[i]).put((byte)SIZES[i]).putShort((short)0);
            data.putShort((short)1).putShort((short)32).putInt(icons[i].length).putInt(offset);
            offset+=icons[i].length;
        }
        for(byte[] bytes:icons)data.put(bytes);
        Files.write(versus?Path.of("versus/Versus.ico"):Path.of("tools/CUTLINE.ico"),data.array());
    }
}

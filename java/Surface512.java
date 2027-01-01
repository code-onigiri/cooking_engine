package cooking.engine;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Generated 32px food textures for the final row of the serving atlas. */
public final class Surface512 {
    private static final int SIZE = 256, TILE = 32;

    private Surface512() {}

    public static byte[] atlas(byte[] original) throws IOException {
        BufferedImage source = read(original);
        if (source.getWidth() != SIZE || source.getHeight() != SIZE)
            throw new IOException("Expected a 256x256 serving atlas");
        BufferedImage result = copy(source);
        int[] bases = {4,4,4,4,4,4,4,4,23,20,19,32,32,41,42,33};
        for (int tile = 48; tile < 64; tile++) {
            double heat = tile <= 55 ? (tile - 48) / 7.0 : 0;
            paint(result, source, tile, bases[tile - 48], heat, false, -1);
        }
        return write(result);
    }

    record Tile(int base,double heat,boolean across){}
    // One UV scale for both the static serving atlas and the per-meal texture pages.
    static java.util.List<byte[]> pages(byte[] atlas,java.util.Collection<Tile> tiles)throws IOException{
        var source=read(atlas);
        var pages=new java.util.ArrayList<byte[]>();
        BufferedImage page=null;int index=0;
        for(var tile:tiles){
            if(index==0)page=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB);
            paint(page,source,index,tile.base,tile.heat,tile.across,tile.base);
            if(++index==64){pages.add(write(page));index=0;}
        }
        if(index>0)pages.add(write(page));
        return pages;
    }

    static void paint(BufferedImage out, BufferedImage source, int destination, int base, double heat, boolean across, int seed) {
        int ox = (destination % 8) * TILE, oy = (destination / 8) * TILE;
        int bx = (base % 8) * TILE, by = (base / 8) * TILE;
        int kind=seed<0?destination:-1;
        // All destinations are fresh TYPE_INT_ARGB pages (or one tile for the top view).
        int stride=out.getWidth(),start=oy*stride+ox;
        int[] pixels=((java.awt.image.DataBufferInt)out.getRaster().getDataBuffer()).getData();
        source.getRGB(bx,by,TILE,TILE,pixels,start,stride);
        double brown=Math.min(1,heat*1.65),charcoal=Math.max(0,(heat-.55)/.45);
        double sear=Math.min(1,heat*1.8);
        for (int y = 0; y < TILE; y++) for (int x = 0; x < TILE; x++) {
            int index=start+y*stride+x;
            int argb = pixels[index];
            int a = argb >>> 24, r = argb >>> 16 & 255, g = argb >>> 8 & 255, b = argb & 255;
            double n=noise(x,y,seed<0?base:seed);
            int along=across?y:x,cross=across?x:y;
            int fiber=(cross+along/9+(int)(n*1.4))%6;
            if(kind<56){
                // Keep the grain in the same place through all stages of browning.
                double stripe=(along+cross/3)%7<2?sear:0;
                double shade=(r+g+b)/12.-27+(fiber==0?19:fiber==1?-11:0)+n*15-7;
                if(base==4||base==13||base==18){
                    r=clamp((int)(198+shade));g=clamp((int)(73+shade));b=clamp((int)(70+shade));
                }
                double dark=1-.78*charcoal-.28*stripe;
                r=clamp((int)((r*(1-brown)+(167+shade)*brown)*dark));
                g=clamp((int)((g*(1-brown)+(84+shade)*brown)*dark));
                b=clamp((int)((b*(1-brown)+(37+shade)*brown)*dark));
            }else{
                int v=(int)(n*23)-11;
                switch(kind){
                    case 56 -> {boolean yolk=(x-16)*(x-16)+(y-16)*(y-16)<14;r=250+v;g=(yolk?173:242)+v;b=(yolk?24:218)+v;}
                    case 57 -> {r=r*3/4;g=g*3/4;b=b*2/3;}
                    case 58 -> {r=248+v;g=(n>.9?218:179)+v;b=(n>.9?89:35)+v;}
                    case 59 -> {r=r*4/5+18;g=g/2+8;b=b/3;}
                    case 60 -> {r=239+v;g=202+v;b=145+v;if(n<.08){r-=32;g-=36;b-=26;}}
                    case 61 -> {r=246+v;g=208+v;b=117+v;}
                    case 62 -> {r=248+v;g=244+v;b=223+v;if(n<.12){r-=20;g-=27;b-=30;}}
                    case 63 -> {r=197+v*3;g=121+v*3;b=43+v;}
                }
            }
            pixels[index]=a<<24|clamp(r)<<16|clamp(g)<<8|clamp(b);
        }
    }

    private static double noise(int x, int y, int seed) {
        int n = x * 0x1f1f1f1f ^ y * 0x45d9f3b ^ seed * 0x119de1f3;
        n ^= n >>> 16; n *= 0x7feb352d; n ^= n >>> 15;
        return (n & 0x7fffffff) / (double) Integer.MAX_VALUE;
    }
    private static int clamp(int n) { return Math.max(0, Math.min(255, n)); }
    private static BufferedImage read(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) throw new IOException("Invalid PNG atlas");
        return image;
    }
    private static BufferedImage copy(BufferedImage image) {
        BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        var graphics = out.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return out;
    }
    private static byte[] write(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", out)) throw new IOException("PNG writer unavailable");
        return out.toByteArray();
    }
}

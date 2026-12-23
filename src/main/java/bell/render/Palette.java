package bell.render;

import bell.game.Stage;

/** Screen-print inks, then the six sets of environmental colours. RGB, no alpha. */
public record Palette(int sky, int horizon, int sun, int fog, int shade, int paving, int plaster, int timber,
                      int beam, int roof, int foliage, int accent, int leaf, int stone) {
    public static final int DARK=0x161523, INK=0x100f1c, BLACK=0x0b0a18, PAPER=0xffedce, IVORY=0xfff7df,
            RED=0xef3926, FIRE=0xff6240, GOLD=0xffb633, MINT=0x41ffe3, CYAN=0x3becff, PURPLE=0xbc68ee;

    public static Palette dungeon(Stage stage) {
        return new Palette(0x15122a,0x351a2c,0xff6a0c,0x431e38,0x35366a,0x837d8c,0x797c99,0x4e2632,
            0x9a1c1b,0x21142a,0x249ab2,0xff5620,0x67f4ff,0x828096);
    }

    public static Palette of(Stage stage) {
        return switch (stage) {
            case THRESHOLD -> new Palette(0xff9a60,0xffe2a9,0xff5326,0xfbb794,0x564263,0xd09c75,0xffdcaa,0x75353a,
                    0xd74023,0x293042,0xbb3021,0xff5d1b,0xf44a1b,0x817070);
            case SNOW -> new Palette(0x5099bc,0xf7f4e7,0xffcf78,0xbad8e4,0x354d76,0xe0ecf1,0xccc9b4,0x303e50,
                    0x9e2531,0x253953,0x176369,0x82c6b8,0xf1ffff,0x879bb1);
            case MARKET -> new Palette(0x161339,0xbd527c,0xffd4ae,0x694e93,0x393667,0x82668b,0xe68770,0x59264b,
                    0xb82641,0x261932,0x413766,0xff4c60,0xff863f,0x66577b);
            case FOUNDRY -> new Palette(0xb73328,0xffac49,0xffffbe,0xc66b49,0x553142,0x96705d,0xbf7546,0x63333a,
                    0x9d3822,0x302530,0x4c3432,0xff7e1c,0xffda45,0x5b5053);
            case BLOOM -> new Palette(0x8489d0,0xffd5bc,0xff684d,0xefadca,0x654b81,0xe0b0ae,0xffddcd,0x692e52,
                    0xc93749,0x393053,0xc64672,0xff91a1,0xffc0d6,0x88798f);
            case ECLIPSE -> new Palette(0x261938,0xdd3228,0x1c0f23,0x9c3d56,0x452341,0x805468,0xcd7661,0x421e31,
                    0xc92220,0x1c182a,0x3a1727,0xff3126,0xf44235,0x574257);
        };
    }

    public static int tint(int rgb,float amount) {
        int r=Math.min(255,(int)((rgb>>16&255)*amount));
        int g=Math.min(255,(int)((rgb>>8&255)*amount));
        int b=Math.min(255,(int)((rgb&255)*amount));
        return (r<<16)|(g<<8)|b;
    }
}

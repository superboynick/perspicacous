package bell.net;

public final class EchoTest {
    private static final String[] BASE = {"S","7","60000","3","2","64","1.25","-2.5","3.75","-90.5"};

    public static void run() {
        Echo e = Echo.parse(BASE);
        if (e.round() != 7 || e.attempt() != 3 || e.gates() != 2 || e.sample() == null) throw new AssertionError();
        good(1,"1"); good(1,"2147483647"); bad(1,"0"); bad(1,"2147483648");
        good(2,"0"); good(2,"600000"); bad(2,"-1"); bad(2,"600001");
        good(3,"1"); good(3,"9999"); bad(3,"0"); bad(3,"10000");
        good(4,"0"); good(4,"15"); bad(4,"-1"); bad(4,"16");
        for (String p : new String[]{"0","64","100","127"}) good(5,p);
        for (String p : new String[]{"-1","1","63","128","NaN","Infinity","1e999"}) bad(5,p);
        for (int i=6;i<=8;i++) { good(i,"-255.75"); good(i,"255.75"); bad(i,"-256"); bad(i,"256"); }
        good(9,"-9999"); good(9,"9999"); bad(9,"-10000"); bad(9,"10000");
        for (int i=6;i<=9;i++) for (String v : new String[]{"NaN","Infinity","-Infinity","1e999"}) bad(i,v);
    }

    private static Echo parse(int i, String v) { String[] f = BASE.clone(); f[i] = v; return Echo.parse(f); }
    private static void good(int i, String v) { if (parse(i,v) == null) throw new AssertionError(v); }
    private static void bad(int i, String v) { try { parse(i,v); throw new AssertionError(v); } catch (IllegalArgumentException ok) { } }
}

package bell.net;

/** Room codes use a 32-character alphabet without zero, one, I or O. */
public final class RoomCode {
    private RoomCode() {}

    public static String format(String s) {
        if (s == null) throw new IllegalArgumentException("null");
        StringBuilder out = new StringBuilder(8);
        boolean hyphen = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') continue;
            if (c > 0x7F) throw new IllegalArgumentException("non-ASCII");
            if (c == '-') {
                if (hyphen || out.length() != 4) throw new IllegalArgumentException("hyphen");
                hyphen = true;
                continue;
            }
            if (c >= 'a' && c <= 'z') c = (char) (c - ('a' - 'A'));
            boolean ok = (c >= '2' && c <= '9')
                    || (c >= 'A' && c <= 'Z' && c != 'I' && c != 'O');
            if (!ok || out.length() >= 8) throw new IllegalArgumentException("invalid");
            out.append(c);
        }
        if (out.length() != 8) throw new IllegalArgumentException("length");
        return out.toString();
    }

    public static String pretty(String s) {
        String f = format(s);
        return f.substring(0, 4) + "-" + f.substring(4);
    }
}

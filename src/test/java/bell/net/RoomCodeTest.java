package bell.net;

public final class RoomCodeTest {
    public static void run() {
        if (!RoomCode.format("abcd-efgh").equals("ABCDEFGH")) throw new AssertionError();
        if (!RoomCode.format(" ab cd ef gh ").equals("ABCDEFGH")) throw new AssertionError();
        if (!RoomCode.pretty(" abcd efgh ").equals("ABCD-EFGH")) throw new AssertionError();
        bad("ABCDEFG"); bad("ABCDEFGHI");
        bad("ABCD0FGH"); bad("ABCD1FGH"); bad("ABCDIFGH"); bad("ABCDOFGH");
        bad("-ABCDEFGH"); bad("ABCDEFG-H"); bad("ABCD--EFGH"); bad("ABCD-EFG-H");
        bad("ABCD\u00C9FGH"); bad("ABCD\tFGH"); bad("ABCD\0FGH");
    }
    static void bad(String s) {
        try { RoomCode.format(s); throw new AssertionError(s); } catch (IllegalArgumentException ok) {}
    }
}

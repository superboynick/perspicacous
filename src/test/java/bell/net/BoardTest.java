package bell.net;

public final class BoardTest {
    public static void run() {
        Board b = Board.parse("ROOM 0 0 3 1 1 -2 -1".split(" "));
        if (b.round() != 0 || b.start() != 0 || b.present() != 3 || !b.online(0) || b.online(1)
                || !b.ready(0) || b.ready(1) || b.complete() || b.finish(0) != -2 || b.finish(1) != -1)
            throw new AssertionError();
        Board e = new Board(1, Long.MAX_VALUE, 3, 3, 3, 1, 600000);
        if (e.finish(0) != 1 || e.finish(1) != 600000 || !e.online(1) || !e.ready(1) || !e.complete())
            throw new AssertionError();
        if(!new Board(2,5000,3,3,0,6000,-1).complete())throw new AssertionError();
        bad(() -> Board.parse(new String[]{"ROOM"}));
        bad(() -> Board.parse("ROOM -1 0 0 0 0 -2 -2".split(" ")));
        bad(() -> Board.parse("ROOM 0 0 0 0 0 -2 x".split(" ")));
        bad(() -> new Board(0, 0, 4, 0, 0, -2, -2));
        bad(() -> new Board(0, 0, -1, 0, 0, -2, -2));
        bad(() -> new Board(0, 0, 1, 2, 0, -2, -2));
        bad(() -> new Board(0, 0, 3, 3, 3, 0, -2));
        bad(() -> new Board(0, 0, 3, 3, 3, 600001, -2));
        bad(() -> new Board(0, 0, 3, 3, 3, -3, -2));
        bad(() -> e.finish(2));
        bad(() -> e.ready(-1));
        bad(() -> e.online(2));
    }

    private static void bad(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException x) { return; }
        throw new AssertionError();
    }
}

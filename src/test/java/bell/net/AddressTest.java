package bell.net;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

public final class AddressTest {
    private AddressTest() {}
    public static void run() {
        Path cfg = null;
        try {
            String fp = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
            cfg = Files.createTempFile("cutline-relay-", ".txt");
            Files.writeString(cfg, "CUT1 localhost:34403,[::1]:34403 " + fp + " NEW-ABCDEFGHIJKLMNOPQRSTUVWXYZ234567");
            RelayAddress host = RelayAddress.local(cfg);
            require(host != null && host.host());
            require(host.endpoints.equals(java.util.List.of(URI.create("wss://localhost:34403/cutline/v1"), URI.create("wss://[::1]:34403/cutline/v1"))));
            RelayAddress inv = RelayAddress.invite("CUT1 localhost:34403,[::1]:34403 " + fp + " ABCD-EFGH");
            String shared = inv.share("ABCD-EFGH");
            require(!inv.host() && inv.room.equals("ABCDEFGH"));
            require(shared.endsWith(" ABCD-EFGH") && !shared.contains("NEW-"));
            require(inv.hello("ABCD-EFGH", 0).equals("HELLO port1 JOIN ABCDEFGH"));
            require(host.hello("", 0).equals("HELLO port1 NEW ABCDEFGHIJKLMNOPQRSTUVWXYZ234567 0"));
            expect(IllegalArgumentException.class, () -> RelayAddress.invite("CUT1 localhost:34403,[::1]:34403 " + fp + " NEW-ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"));
            expect(IllegalArgumentException.class, () -> RelayAddress.invite("CUT1 localhost:34403,[::1]:34403 " + fp + " ABCD-EFGH EXTRA"));
            expect(IllegalArgumentException.class, () -> RelayAddress.invite("CUT1 localhost:34403;evil,[::1]:34403 " + fp + " ABCD-EFGH"));
            expect(IllegalArgumentException.class, () -> inv.hello("ABCD-EFGH\r\nJOIN X", 0));
        } catch (Exception e) {
            throw new AssertionError(e);
        } finally {
            if (cfg != null) try { Files.deleteIfExists(cfg); } catch (Exception ignored) { }
        }
    }
    private static void require(boolean ok) { if (!ok) throw new AssertionError(); }
    private static void expect(Class<? extends Throwable> type, Runnable r) {
        try { r.run(); } catch (Throwable t) { if (type.isInstance(t)) return; }
        throw new AssertionError();
    }
}

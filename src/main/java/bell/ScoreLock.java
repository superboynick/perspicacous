package bell;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

/** Coordinate game windows using the same profile. Always lock the same
 * small file. The score and replay files themselves are replaced by rename.
 * The empty file may outlive the process. Its existence never implies a lock. */
final class ScoreLock {
    static final String FILE="records.lock";
    private ScoreLock() {}

    interface Update {
        boolean apply(boolean canWrite);
    }

    /** Serialize same-JVM callers as well. Only a finish screen may wait for
     * another writer, and a busy disk must still allow a best in memory. */
    static synchronized boolean update(Path home, Update update) {
        FileChannel channel=null;
        try {
            Files.createDirectories(home);
            channel=FileChannel.open(home.resolve(FILE),CREATE,WRITE);
            long begin=System.nanoTime();
            do {
                if(channel.tryLock()!=null) return update.apply(true);
                Thread.sleep(4);
            } while(System.nanoTime()-begin<120_000_000L);
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch(IOException | OverlappingFileLockException e) {
            System.err.println("Could not lock personal records. "+e.getMessage());
        } finally {
            // Closing the channel releases the lock, including on a failed save.
            if(channel!=null) try { channel.close(); }
            catch(IOException e) { System.err.println("Could not close score lock. "+e.getMessage()); }
        }
        return update.apply(false);
    }
}

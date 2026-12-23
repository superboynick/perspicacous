package bell;

import bell.game.Trace;
import java.io.*;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;
import static java.nio.file.StandardCopyOption.*;

/**
 * One independent, versioned file per level. Finish writing a sibling temporary
 * file before replacing the score, using an atomic move when supported.
 */
public final class RecordBook {
    private static final int POSITION_ONLY = 0x43555431;
    private static final int WITH_POSE = 0x43555432;
    private final Path home,directory;
    private final Map<Integer, Best> saved = new HashMap<>();
    public record Best(double time, Trace trace) {}
    /** Result of the latest score write. A later success does not retry earlier saves. */
    public boolean writable = true;
    public boolean replaySaved = true;

    public RecordBook(Path home) {
        this.home=home;
        directory = home.resolve("times");
        for (int mode=0; mode<Catalog.MODES; mode++) {
            for (int level=0; level<Catalog.COUNTS[mode]; level++) {
                int key=mode*100+level;
                Best result=read(key);
                if (result!=null) saved.put(key,result);
            }
        }
    }

    public Best best(int key) { return saved.get(key); }
    public double time(int key) { Best b=best(key); return b==null?0:b.time; }
    public int finished() { return saved.size(); }

    public int completed(int mode) {
        int count=0;
        for (int i=0; i<Catalog.COUNTS[mode]; i++) if (saved.containsKey(mode*100+i)) count++;
        return count;
    }

    public boolean record(Session s) {
        return record(s,null);
    }

    /** Recheck the current record under the same lock used to write both
     * files. A second game window may have set a faster time since launch. */
    public boolean record(Session s,Tape tape) {
        if (s.state()!=bell.game.Run.State.CLEARED || s.trace.points.size() < 2 || s.trace.splits.isEmpty()) return false;
        return ScoreLock.update(home,canWrite->submit(s,tape,canWrite));
    }

    private boolean submit(Session s,Tape tape,boolean canWrite) {
        int key=s.key();
        Best previous=best(key);
        Best disk=read(key);
        if (disk!=null && (previous==null || disk.time<previous.time)) {
            previous=disk;
            saved.put(key,disk);
        }
        if (previous!=null && previous.time<=s.time()) return false;
        Best b=new Best(s.time(),s.trace);
        saved.put(key,b);
        writable=canWrite && write(key,b);
        replaySaved=tape!=null && writable && tape.key()==key && tape.matches(b) && tape.save(home);
        return true;
    }

    private Path path(int key) { return directory.resolve(Catalog.recordName(key)+".bin"); }

    private boolean write(int key, Best best) {
        Path target=path(key);
        Path tmp=null;
        try {
            Files.createDirectories(directory);
            tmp=Files.createTempFile(directory,Catalog.recordName(key)+"-", ".tmp");
            try (DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                out.writeInt(WITH_POSE);
                out.writeInt(key);
                out.writeDouble(best.time);
                out.writeInt(best.trace.splits.size());
                for (Trace.Split split:best.trace.splits) {
                    out.writeInt(split.seal()); out.writeFloat(split.time());
                    out.writeFloat(split.x()); out.writeFloat(split.z());
                }
                out.writeInt(best.trace.points.size());
                for (Trace.Sample s:best.trace.points) {
                    out.writeByte(s.pose());
                    out.writeFloat(s.time()); out.writeFloat(s.x()); out.writeFloat(s.y());
                    out.writeFloat(s.z()); out.writeFloat(s.yaw());
                }
            }
            try { Files.move(tmp,target,REPLACE_EXISTING,ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(tmp,target,REPLACE_EXISTING); }
            tmp=null;
            return true;
        } catch (IOException e) {
            System.err.println("Could not persist " + target.getFileName() + ". " + e);
            return false;
        } finally {
            if(tmp!=null) try { Files.deleteIfExists(tmp); }
            catch(IOException e) { System.err.println("Could not remove " + tmp.getFileName() + ". " + e); }
        }
    }

    private static float number(DataInputStream in) throws IOException {
        float n=in.readFloat();
        if(!Float.isFinite(n) || Math.abs(n)>1_000_000) throw new IOException("Bad sample");
        return n;
    }

    private Best read(int key) {
        Path path=path(key);
        if (!Files.isRegularFile(path)) return null;
        try (DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            int format=in.readInt();
            if ((format!=POSITION_ONLY && format!=WITH_POSE) || in.readInt()!=key) return null;
            double seconds=in.readDouble();
            if (!(seconds>0 && seconds<1_000_000)) return null;
            Trace trace=new Trace();
            int splits=in.readInt();
            if(splits<1 || splits>128) return null;
            float last=0;
            for(int i=0;i<splits;i++) {
                int id=in.readInt();
                float t=number(in);
                if(t<last || t>seconds+.1 || id<0 || id>512) return null;
                trace.splits.add(new Trace.Split(id,t,number(in),number(in)));
                last=t;
            }
            int count=in.readInt();
            if(count<2 || count>Trace.MAX_SAMPLES) return null;
            last=-1;
            for(int i=0;i<count;i++) {
                int pose=format==WITH_POSE?in.readUnsignedByte():0;
                if (!Trace.Sample.validPose(pose)) return null;
                float t=number(in);
                if(t<=last || (i==0 && t!=0)) return null;
                trace.points.add(new Trace.Sample(t,number(in),number(in),number(in),number(in),pose));
                last=t;
            }
            if(Math.abs(last-seconds)>.1 || in.read()!=-1) return null;
            return new Best(seconds,trace);
        } catch (EOFException truncated) {
            return null; // Incomplete record, like a bad header or trailing data.
        } catch (IOException e) {
            System.err.println("Could not read " + path.getFileName() + ". " + e);
            return null;
        }
    }
}

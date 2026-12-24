package bell;

import bell.breakline.Breakline;
import bell.game.Commands;
import bell.game.Run;
import bell.game.Trace;

import java.io.IOException;
import java.io.InputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.CRC32;

import static java.lang.Math.*;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/**
 * A replay stores the input samples needed to rebuild a run.
 * At 120 Hz every tick stores two angles, two movement axes and a button mask.
 * Playback uses a fresh simulation and has no access to score persistence.
 */
public final class Tape {
    private static final int MAGIC = 0x43544150; // CTAP
    // Each rules change keeps the file layout. Rewinds reconstruct the same
    // movement and combat rules that produced the original finish.
    private static final int ORIGINAL=1, HELD_JUMP=2, WELL_COMBAT=3, WELL_PRESS=4;
    // Leave the gap marker and all ten original button bits untouched.
    private static final int SKIP = 1 << 10, PRESS = 1 << 11;
    private static final int FRAME_BYTES = 18, SKIP_BYTES = 10;
    private static final int HEADER_BYTES = 36, SPLIT_BYTES = 16, FOOTER_BYTES = 4;
    private static final int MAX_SECONDS = 900, MAX_TICKS = MAX_SECONDS * Run.HZ, MAX_SPLITS = 128;
    private static final int MAX_INPUT = (FRAME_BYTES + SKIP_BYTES) * MAX_TICKS;
    private static final int MAX_FILE = HEADER_BYTES + MAX_SPLITS * SPLIT_BYTES + MAX_INPUT + FOOTER_BYTES;

    private final int version, key, ticks, routeStamp;
    private final double duration;
    private final Run.State state;
    private final List<Trace.Split> splits;
    private final ByteBuffer input;
    private InputTrack track;

    private Tape(int version, int key, int ticks, double duration, Run.State state, List<Trace.Split> splits,
                 int routeStamp, ByteBuffer input) {
        this.version = version;
        this.key = key;
        this.ticks = ticks;
        this.duration = duration;
        this.state = state;
        this.splits = List.copyOf(splits);
        this.routeStamp = routeStamp;
        this.input = input.asReadOnlyBuffer();
    }

    public int key() { return key; }
    public int mode() { return key / 100; }
    public int index() { return key % 100; }
    public int ticks() { return ticks; }
    public double duration() { return duration; }
    public Run.State state() { return state; }
    public List<Trace.Split> splits() { return splits; }
    public Player player() { return new Player(this); }

    /** Build a shared index only when someone inspects the recorded inputs. */
    public synchronized InputTrack inputs() {
        if (track == null) track = new InputTrack(this);
        return track;
    }

    /** Read any recorded tick without moving a player or consuming its input. */
    public static final class InputTrack {
        private final ByteBuffer data;
        private final int[] offsets;
        private final double[] times;

        private InputTrack(Tape tape) {
            data = tape.input;
            offsets = new int[tape.ticks + 1];
            times = new double[offsets.length];
            int offset = 0;
            double skipped = 0;
            for (int i = 1; i <= tape.ticks; i++) {
                // A stall belongs to the next executed tick. Sum consecutive
                // gaps in playback order to preserve the exact seek position.
                while (data.getShort(offset) == SKIP) {
                    skipped += data.getDouble(offset + 2);
                    offset += SKIP_BYTES;
                }
                offsets[i] = offset;
                times[i] = i / (double)Run.HZ + skipped;
                offset += FRAME_BYTES;
            }
        }

        public int ticks() { return offsets.length - 1; }

        /** Race time after the given tick, clamped to the start and finish. */
        public double timeAt(int tick) { return times[max(0, min(tick, ticks()))]; }

        /** Copy the axes and buttons for ticks 1 through ticks(). The starting
         * position (tick 0) and out-of-range requests return neutral controls. */
        public void read(int tick, Commands dest) {
            if (tick < 1 || tick > ticks()) {
                dest.clear();
                return;
            }
            int offset = offsets[tick];
            decode(dest, data.getShort(offset));
            // The two movement axes follow a two-byte mask and two look angles.
            dest.forward = data.getFloat(offset + 10);
            dest.strafe = data.getFloat(offset + 14);
        }
    }

    /** A stale tape left by a failed write cannot become the new best's replay. */
    public boolean matches(RecordBook.Best best) {
        return best != null && state == Run.State.CLEARED && duration == best.time()
                && splits.equals(best.trace().splits) && routeStamp == stamp(best.trace());
    }

    private static int stamp(Trace trace) {
        // Check the original five motion fields. Cosmetic poses were added
        // after version 1 and are absent from older personal bests.
        CRC32 crc = new CRC32();
        ByteBuffer row = ByteBuffer.allocate(20);
        for (Trace.Sample s : trace.points) {
            row.clear();
            row.putFloat(s.time()).putFloat(s.x()).putFloat(s.y()).putFloat(s.z()).putFloat(s.yaw());
            crc.update(row.array());
        }
        return (int)crc.getValue();
    }

    private static int buttons(Commands c) {
        return (c.fire ? 1 : 0) | (c.slide ? 2 : 0) | (c.jump ? 4 : 0) | (c.dash ? 8 : 0)
                | (c.grapple ? 16 : 0) | (c.turn ? 32 : 0) | (c.transform ? 64 : 0)
                | (c.heldJump ? 128 : 0) | (c.heldRight ? 256 : 0) | (c.heldShift ? 512 : 0);
    }

    private static void decode(Commands c, int bits) {
        c.fire = (bits & 1) != 0;
        c.firePressed = (bits & PRESS) != 0;
        c.slide = (bits & 2) != 0;
        c.jump = (bits & 4) != 0;
        c.dash = (bits & 8) != 0;
        c.grapple = (bits & 16) != 0;
        c.turn = (bits & 32) != 0;
        c.transform = (bits & 64) != 0;
        c.heldJump = (bits & 128) != 0;
        c.heldRight = (bits & 256) != 0;
        c.heldShift = (bits & 512) != 0;
    }

    private static boolean validInput(float yaw, float pitch, float forward, float strafe) {
        // Comparisons also reject NaN and infinities.
        return abs(yaw) <= (float)PI && abs(pitch) <= 1.46f && abs(forward) <= 1 && abs(strafe) <= 1;
    }

    private static int tick(Session s) { return s.bell != null ? s.bell.ticks : s.other.ticks; }

    /** One per attempt. The first active input allocates the buffer. */
    public static final class Recorder {
        private ByteBuffer data;
        private int key = -1, count, gaps;
        private double skipped;
        private boolean closed;

        private void stop() {
            data = null;
            closed = true;
        }

        private void reserve(int bytes) {
            if (data == null) data = ByteBuffer.allocate(4096);
            if (data.remaining() < bytes) {
                ByteBuffer next = ByteBuffer.allocate(min(MAX_INPUT, data.capacity() * 2));
                next.put(data.flip());
                data = next;
            }
        }

        /** Call immediately before Session.skipTime. Repeated skips retain their order. */
        public void skip(Session s, double seconds) {
            if (closed || s.state() != Run.State.RACING || !(seconds > 0)) return;
            if (s.key() != key || tick(s) != count || gaps >= MAX_TICKS || s.time() + seconds > MAX_SECONDS) {
                stop();
                return;
            }
            reserve(SKIP_BYTES);
            data.putShort((short)SKIP).putDouble(seconds);
            gaps++;
            skipped += seconds;
        }

        /** Capture after mouse look and before Session.step consumes the button edges. */
        public void capture(Session s, Commands c) {
            if (closed || s.ended() || (s.state() == Run.State.READY && !c.active())) return;
            if (key < 0) key = s.key();
            float yaw = s.player.yaw, pitch = s.player.pitch;
            if (s.key() != key || tick(s) != count || count >= MAX_TICKS
                    || (count + 1) / (double)Run.HZ + skipped > MAX_SECONDS
                    || !validInput(yaw, pitch, c.forward, c.strafe)) {
                stop();
                return;
            }
            reserve(FRAME_BYTES);
            int bits=buttons(c);
            if(s.mode==Session.DEPTHS && c.fire && c.firePressed)bits|=PRESS;
            data.putShort((short)bits).putFloat(yaw).putFloat(pitch).putFloat(c.forward).putFloat(c.strafe);
            count++;
        }

        /** Return null for incomplete attempts or when the time limit was exceeded.
         * The race, the score and the lightweight route ghost continue independently. */
        public Tape finish(Session s) {
            if (closed || data == null || !s.ended() || key != s.key() || count != tick(s)
                    || count / (double)Run.HZ + skipped != s.time() || s.trace.splits.size() > MAX_SPLITS) return null;
            int version = switch(s.mode) {
                case Session.PORT -> HELD_JUMP;
                case Session.DEPTHS -> WELL_PRESS;
                default -> ORIGINAL;
            };
            Tape result = new Tape(version, key, count, s.time(), s.state(), s.trace.splits, stamp(s.trace), data.flip());
            stop();
            return result;
        }
    }

    public static final class Player {
        private final Tape tape;
        private final ByteBuffer data;
        private final Commands command = new Commands();
        private Session session;
        private int frame, gapStart, checkedSplits;
        private double head, skipped, nextTime;
        private boolean valid;

        private Player(Tape tape) {
            this.tape = tape;
            data = tape.input.duplicate();
            rewind();
        }

        public Session session() { return session; }
        /** Number of executed ticks. Zero until the first input takes effect. */
        public int tickNumber() { return frame; }
        /** Race seconds at the playhead, including partial ticks and any recorded stall. */
        public double time() { return head; }
        public boolean finished() { return !valid || frame == tape.ticks; }
        public boolean valid() { return valid; }

        private void rewind() {
            session = Catalog.start(tape.mode(), tape.index());
            if (tape.version == ORIGINAL && session.other instanceof Breakline race) race.useLegacyJumps();
            if (tape.version < WELL_PRESS && session.mode == Session.DEPTHS)
                session.bell.chainMoves.useLegacyCombat(tape.version < WELL_COMBAT);
            frame = checkedSplits = 0;
            head = skipped = 0;
            valid = true;
            data.rewind();
            prepare();
            // The original player's free look can differ from the level's initial facing.
            session.player.yaw = data.getFloat(2);
            session.player.pitch = data.getFloat(6);
        }

        private void prepare() {
            gapStart = data.position();
            while (data.getShort(data.position()) == SKIP) {
                data.getShort();
                skipped += data.getDouble();
            }
            nextTime = (frame + 1) / (double)Run.HZ + skipped;
        }

        /** Advance one whole tick. Only events from this tick remain on the session.
         * The winning or losing tick returns true. A further call returns false. */
        public boolean step() {
            session.events.clear();
            if (finished()) return false;
            for (int offset = gapStart; offset < data.position(); offset += SKIP_BYTES)
                session.skipTime(data.getDouble(offset + 2));
            decode(command, data.getShort());
            session.player.yaw = data.getFloat();
            session.player.pitch = data.getFloat();
            command.forward = data.getFloat();
            command.strafe = data.getFloat();
            session.step(command);
            frame++;
            head = nextTime;
            valid = tick(session) == frame && session.time() == head && session.ended() == (frame == tape.ticks);
            List<Trace.Split> actual = session.trace.splits;
            while (valid && checkedSplits < actual.size()) {
                valid = checkedSplits < tape.splits.size()
                        && tape.splits.get(checkedSplits).equals(actual.get(checkedSplits));
                checkedSplits++;
            }
            if (valid && frame == tape.ticks)
                valid = session.state() == tape.state && checkedSplits == tape.splits.size()
                        && stamp(session.trace) == tape.routeStamp;
            if (!finished()) prepare();
            return valid;
        }

        /** Play all due ticks, forwarding each tick's events exactly once. */
        public void advance(double deltaSeconds, Consumer<Session> afterTick) {
            advance(deltaSeconds,null,afterTick);
        }

        /** A viewer may sample the previous eye position just before each step. */
        public void advance(double deltaSeconds, Consumer<Session> beforeTick, Consumer<Session> afterTick) {
            if (!(deltaSeconds > 0) || finished()) return;
            playTo(min(head + deltaSeconds, tape.duration), false, beforeTick,afterTick);
        }

        /** Watch at the live presentation rate. Seeking, split timestamps
         * and direct advance() are all expressed in unscaled race seconds.
         * Charge a recorded stall once, even if it was next to a kill. */
        public void watch(double elapsed,Consumer<Session> beforeTick,Consumer<Session> afterTick) {
            if(session.mode!=Session.DEPTHS){advance(elapsed,beforeTick,afterTick);return;}
            if(!(elapsed>0) || finished())return;
            session.events.clear();
            while(elapsed>0 && !finished()){
                double gap=max(0,nextTime-1.0/Run.HZ-head);
                double wait=min(elapsed,gap);
                head+=wait;
                elapsed-=wait;
                if(elapsed<=0)return;
                double cost=session.tickCost();
                double needed=(nextTime-head)*cost;
                if(elapsed+1e-10<needed){head+=elapsed/cost;return;}
                elapsed-=needed;
                if(beforeTick!=null)beforeTick.accept(session);
                if(step() && afterTick!=null)afterTick.accept(session);
                session.events.clear();
            }
        }

        /** Seek silently. Backward seeks can replace the session, so read session() again. */
        public void seek(double seconds) {
            if (Double.isNaN(seconds) || !valid) return;
            double target = max(0, min(seconds, tape.duration));
            // Split times are stored as floats. Land on the triggering tick even
            // when a float rounded a checkpoint slightly below its true time.
            boolean checkpoint = false;
            for (Trace.Split split : tape.splits) if (target == split.time()) checkpoint = true;
            if (target < session.time() && !(checkpoint && target == (float)session.time())) rewind();
            playTo(target, checkpoint, null,null);
        }

        private void playTo(double target, boolean checkpoint, Consumer<Session> beforeTick, Consumer<Session> afterTick) {
            session.events.clear();
            while (!finished() && (nextTime <= target + 1e-9 || checkpoint && (float)nextTime == target)) {
                if(beforeTick!=null) beforeTick.accept(session);
                if (step() && afterTick != null) afterTick.accept(session);
                session.events.clear();
            }
            if (valid) head = finished() ? tape.duration : max(session.time(), target);
        }
    }

    public static Path path(Path home, int key) { return home.resolve("replays").resolve(Catalog.recordName(key) + ".ctape"); }

    private static int checksum(byte[] bytes, int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, length);
        return (int)crc.getValue();
    }

    /** One file format for personal bests and races shared between players. */
    byte[] encoded() {
        int size = HEADER_BYTES + splits.size() * SPLIT_BYTES + input.remaining() + FOOTER_BYTES;
        ByteBuffer out = ByteBuffer.allocate(size);
        out.putInt(MAGIC).putInt(version).putInt(Run.HZ).putInt(key).putInt(ticks);
        out.putDouble(duration).putInt(routeStamp).putInt(splits.size());
        for (Trace.Split s : splits) out.putInt(s.seal()).putFloat(s.time()).putFloat(s.x()).putFloat(s.z());
        out.put(input.duplicate());
        out.putInt(checksum(out.array(), out.position()));
        return out.array();
    }

    /** Save only a completed course. Call this when the separate record book
     * actually accepted a new personal best. Failed attempts can be watched in memory. */
    public boolean save(Path home) {
        if (state != Run.State.CLEARED || splits.isEmpty()) return false;
        Path target = path(home, key), temporary = null;
        try {
            Files.createDirectories(target.getParent());
            temporary = Files.createTempFile(target.getParent(), Catalog.recordName(key) + "-", ".tmp");
            Files.write(temporary, encoded());
            try { Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, target, REPLACE_EXISTING); }
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        }
    }

    private static boolean validKey(int key) {
        return key >= 0 && key / 100 < Catalog.MODES && key % 100 < Catalog.COUNTS[key / 100];
    }

    /** Read-only, bounded loading. Reject unknown versions, invalid controls,
     * inconsistent timings, truncated writes and unexpected trailing data. */
    public static Tape load(Path home, int key) {
        if (!validKey(key)) return null;
        Path path = path(home, key);
        if (!Files.isRegularFile(path)) return null;
        try {
            long size = Files.size(path);
            if (size < HEADER_BYTES + FOOTER_BYTES || size > MAX_FILE) return null;
            byte[] bytes;
            try (InputStream in = Files.newInputStream(path)) {
                bytes = in.readNBytes((int)size + 1);
            }
            Tape tape = bytes.length == size ? parse(bytes) : null;
            return tape != null && tape.key == key ? tape : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** A classpath stream has no reliable size. Bound it before decoding,
     * using the same format and consistency checks as personal replays. */
    static Tape read(InputStream in, int key) throws IOException {
        if (!validKey(key)) return null;
        Tape tape = read(in);
        return tape != null && tape.key == key ? tape : null;
    }

    /** Shared files identify the course in the header, independent of the file name. */
    static Tape read(InputStream in) throws IOException {
        if (in == null) return null;
        byte[] bytes = in.readNBytes(MAX_FILE + 1);
        if (bytes.length < HEADER_BYTES + FOOTER_BYTES || bytes.length > MAX_FILE) return null;
        return parse(bytes);
    }

    private static Tape parse(byte[] bytes) {
        try {
            int length = bytes.length - FOOTER_BYTES;
            ByteBuffer source = ByteBuffer.wrap(bytes);
            if (checksum(bytes, length) != source.getInt(length)) return null;
            source.limit(length);
            if (source.getInt() != MAGIC) return null;
            int version = source.getInt();
            if (version < ORIGINAL || version > WELL_PRESS || source.getInt() != Run.HZ) return null;
            int key = source.getInt();
            if (!validKey(key) || version >= WELL_COMBAT && key / 100 != Session.DEPTHS) return null;
            int ticks = source.getInt();
            double duration = source.getDouble();
            int stamp = source.getInt(), count = source.getInt();
            if (ticks < 1 || ticks > MAX_TICKS || !(duration > 0 && duration <= MAX_SECONDS)
                    || count < 1 || count > MAX_SPLITS) return null;
            List<Trace.Split> splits = new ArrayList<>(count);
            boolean[] seen = new boolean[count];
            float last = 0;
            for (int i = 0; i < count; i++) {
                int id = source.getInt();
                float t = source.getFloat(), x = source.getFloat(), z = source.getFloat();
                if (id < 0 || id >= count || seen[id] || !(t >= last && t <= (float)duration && t > 0)
                        || !(abs(x) < 1_000_000 && abs(z) < 1_000_000)) return null;
                seen[id] = true;
                splits.add(new Trace.Split(id, t, x, z));
                last = t;
            }
            ByteBuffer input = source.slice();
            if (!verifyInput(source, ticks, duration, version)) return null;
            return new Tape(version, key, ticks, duration, Run.State.CLEARED, splits, stamp, input);
        } catch (BufferUnderflowException e) {
            return null;
        }
    }

    private static boolean verifyInput(ByteBuffer in, int ticks, double duration, int version) {
        int count = 0, gaps = 0;
        double skipped = 0;
        Commands first = new Commands();
        while (in.hasRemaining()) {
            int bits = in.getShort();
            if (bits == SKIP) {
                double delta = in.getDouble();
                if (count == 0 || count >= ticks || ++gaps > MAX_TICKS || !(delta > 0 && delta <= duration))
                    return false;
                skipped += delta;
            } else {
                if ((bits & PRESS) != 0) {
                    if (version < WELL_PRESS || (bits & 1) == 0) return false;
                    bits &= ~PRESS;
                }
                if (bits < 0 || bits >= SKIP || count >= ticks) return false;
                float yaw = in.getFloat(), pitch = in.getFloat();
                float forward = in.getFloat(), strafe = in.getFloat();
                if (!validInput(yaw, pitch, forward, strafe)) return false;
                if (count++ == 0) {
                    decode(first, bits);
                    first.forward = forward;
                    first.strafe = strafe;
                    if (!first.active()) return false;
                }
            }
        }
        return count == ticks && duration == ticks / (double)Run.HZ + skipped;
    }
}

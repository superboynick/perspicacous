package bell.game;

import java.util.ArrayList;
import java.util.List;

import static bell.game.Cue.Kind.*;
import static bell.game.Maze.*;
import static java.lang.Math.*;

/**
 * One attempt. Neither a graphics context nor real-time sleeping is needed
 * to play an input sequence, which makes the game testable in the classroom.
 */
public final class Run {
    public enum State { READY, RACING, CLEARED, LOST }
    public static final int HZ = 120;
    public static final float STEP = 1f / HZ;
    public static final float DEMON_TIME = 5.5f;
    public final Stage stage;
    public final Depth depth;
    /** A duel reuses the Well arena without guards, seals or the exit. */
    public final boolean duel;
    /** Set only on a duel run; receives the local player's attacks. */
    public DuelSink duelSink;
    public final Chain chainMoves;
    public final Maze maze;
    public final Runner player;
    public final Navigation nav;
    public final boolean[] taken, spent;
    public final List<Shade> shades = new ArrayList<>();
    public final List<Shade.Bolt> bolts = new ArrayList<>();
    public final List<Cue> events = new ArrayList<>();
    public final Trace trace = new Trace();
    private final Motion motion;
    private final Pursuit pursuit;

    public State state = State.READY;
    public int count, shots, kills, grapples, jumps, dashes, slides, hitsTaken, changes;
    public int chain, longest, ticks;
    public float chainTimer, splitTimer, lockedTimer, chargeTimer;
    private double timeLost;

    public Run(Stage stage) { this(stage, stage.maze()); }

    public Run(Depth floor) {
        this(Stage.values()[floor.ordinal()], floor.maze(), floor);
    }

    /** One seat's copy of the shared 1v1 arena. No guards, seals or bell. */
    public Run(Depth floor, int seat) {
        this(Stage.values()[floor.ordinal()], floor.maze(), floor, true, seat);
    }

    public Run(Stage stage, Maze maze) { this(stage,maze,null); }

    Run(Stage stage, Maze maze, Depth depth) { this(stage,maze,depth,false,0); }

    Run(Stage stage, Maze maze, Depth depth, boolean duel, int seat) {
        this.depth=depth;
        this.duel=duel;
        this.stage = stage;
        this.maze = maze;
        if(duel)for(Lock lock:maze.locks)maze.open(lock);
        player = new Runner(maze.start);
        if(maze.terrain!=null){
            player.y=maze.deck(maze.start);
            player.pitch=-.245f;
            if(depth==Depth.WELL)player.z-=1.2f;
        }
        taken = new boolean[maze.seals.size()];
        spent = new boolean[maze.tokens.size()];
        if(duel){
            for(int i=0;i<taken.length;i++)taken[i]=true;
            count=taken.length;
            Point spawn=seat==1?maze.exit:maze.start;
            player.x=spawn.x();player.z=spawn.z();player.y=maze.deck(spawn);player.pitch=0;
        }else{
            for (Point p : maze.watchers) shades.add(new Shade(false, p));
            for (Point p : maze.hunters) shades.add(new Shade(true, p));
        }
        for(Shade s:shades)s.y=maze.deck(tile(s.x),tile(s.z));
        chainMoves = depth==null ? null : new Chain(this);
        motion = new Motion(this);
        nav = new Navigation(maze);
        nav.update(player.x,player.y,player.z);
        pursuit = new Pursuit(this);
        trace.sample(0, 0, player, true);
    }

    public boolean open() { return count == taken.length; }
    public boolean ended() { return state == State.CLEARED || state == State.LOST; }
    public double time() { return ticks / (double) HZ + timeLost; }
    public void skipTime(double seconds) { if (state == State.RACING && seconds > 0) timeLost += seconds; }
    public Aim.Target aim(boolean tether) { return Aim.pick(this, tether); }

    void sound(Cue.Kind kind) { cue(kind, player.x, player.y + .74f, player.z); }
    void cue(Cue.Kind kind, float x, float y, float z) { events.add(new Cue(kind, x, y, z)); }

    /** Called at exactly 120 steps per simulated second. Looking around is free before the start. */
    public void step(Commands in) {
        if (ended()) return;
        if (in.turn) player.look((float)PI, 0);
        if (state == State.READY && !in.active()) {
            in.consumeEdges();
            return;
        }
        state = State.RACING;
        ticks++;
        player.cool(STEP);
        splitTimer = max(0, splitTimer - STEP);
        lockedTimer = max(0, lockedTimer - STEP);
        chargeTimer = max(0, chargeTimer - STEP);
        chainTimer = max(0, chainTimer - STEP);
        if (chainTimer <= 0) chain = 0;
        if (in.transform && player.charge >= 1 && !player.powered()) {
            player.charge = 0;
            player.demon = DEMON_TIME;
            player.dashCooldown = player.hurt = chargeTimer = 0;
            player.hearts = 3;
            changes++;
            sound(DEMON);
        }
        if(chainMoves!=null)chainMoves.begin(in);
        motion.step(in, STEP);
        in.consumeEdges();
        if (chainMoves!=null) chainMoves.trigger(in);
        else if(in.fire && player.gun<=0) shoot(player.fx(),player.fy(),player.fz());
        pickups();
        nav.update(player.x,player.y,player.z);
        if (state == State.RACING) pursuit.step(STEP);
        if(chainMoves!=null)chainMoves.weapons.collect();
        trace.sample(ticks, (float) time(), player, ended());
    }

    private void score(float charge) {
        chain++;
        longest = max(longest, chain);
        chainTimer = 3.2f;
        if (!player.powered() && player.charge < 1) {
            player.charge = min(1, player.charge + charge);
            if (player.charge >= 1) {
                chargeTimer = 2.2f;
                sound(CHARGED);
            }
        }
    }

    private void pickups() {
        if(duel)return;
        Runner p = player;
        for (int i = 0; i < taken.length; i++) {
            Point seal = maze.seals.get(i);
            if (!taken[i] && seal.dist2(p.x, p.z) < sq(p.powered() ? 2.75f : 1.67f)
                    && (abs(p.y-maze.deck(seal)) < 2.5f || p.powered())
                    && maze.visible(p.x, p.eyeY(), p.z, seal.x(), maze.deck(seal)+Aim.SEAL_Y, seal.z())) take(i);
        }
        for (int i = 0; i < spent.length; i++) {
            Point token = maze.tokens.get(i);
            if (!spent[i] && token.dist2(p.x, p.z) < sq(1.6f) && abs(p.y-maze.deck(token)) < 2) {
                spent[i] = true;
                p.dashCooldown = 0;
                p.overdrive = 1;
                score(.28f);
                cue(BOOST, token.x(), maze.deck(token)+1.1f, token.z());
            }
        }
        if (maze.exit.dist2(p.x, p.z) < sq(1.95f) && abs(p.y-maze.deck(maze.exit)) < (maze.terrain==null?3.9f:2.35f)) {
            if (open()) {
                state = State.CLEARED;
                sound(WIN);
            } else if (lockedTimer <= 0) {
                sound(LOCKED);
                lockedTimer = 2;
            }
        }
    }

    void take(int id) {
        if (taken[id]) return;
        taken[id] = true;
        count++;
        if(chainMoves!=null)chainMoves.unlock(count);
        Point seal = maze.seals.get(id);
        trace.splits.add(new Trace.Split(id, (float) time(), seal.x(), seal.z()));
        splitTimer = 1.6f;
        player.dashCooldown = player.pullCooldown = 0;
        player.overdrive = .84f;
        player.hit = .14f;
        player.hearts = min(3, player.hearts + 1);
        score(.50f);
        cue(SEAL, seal.x(), maze.deck(seal)+Aim.SEAL_Y, seal.z());
        if (open()) cue(EXIT, maze.exit.x(), maze.deck(maze.exit)+2, maze.exit.z());
    }

    public void breakGate(int col, int row) {
        if (!maze.breakGate(col,row)) return;
        if (chainMoves!=null) chainMoves.weapons.lostSupport(col,row);
        cue(BREAK, center(col), maze.deck(col,row)+1.4f, center(row));
    }

    void shoot(float fx, float fy, float fz) {
        Runner p = player;
        shots++;
        p.gun = p.powered() ? .113f : .182f;
        sound(FIRE);
        Aim.Target target = Aim.pick(this,false,fx,fy,fz);
        if(chainMoves!=null)chainMoves.muzzle(fx,fy,fz,target);
        if (target != null) {
            if (target.type() == Aim.Type.SEAL) take(target.id());
            else {
                Shade victim=shades.get(target.id());
                if(chainMoves==null)strike(victim,p.powered()?4:1);
                else {
                    float dx=victim.x-p.x,dy=victim.eye()-p.eyeY(),dz=victim.z-p.z;
                    float along=fx*dx+fy*dy+fz*dz;
                    boolean head=along>0 && dx*dx+dy*dy+dz*dz-along*along<.16f;
                    chainMoves.harm(victim,p.powered() || head?4:1,head?Chain.Finish.HEAD:Chain.Finish.SHOT);
                }
            }
        } else {
            float d = maze.cast(p.x, p.eyeY(), p.z, fx, fy, fz, 60);
            float x = p.x + (d + .015f) * fx, z = p.z + (d + .015f) * fz;
            float y = p.eyeY() + d * fy;
            float base=maze.deck(tile(x),tile(z));
            if (maze.at(x, z) == '%' && y>=base && y<=base+2.81f) {
                breakGate(tile(x), tile(z));
                p.hit = .11f;
            } else if (d < 55) cue(IMPACT, x - fx * .07f, y - fy * .07f, z - fz * .07f);
        }
        if(duelSink!=null)duelSink.fired(this,fx,fy,fz);
    }

    void strike(Shade s, int amount) {
        if (!s.alive()) return;
        player.hit = .135f;
        s.health -= amount;
        s.windup = 0;
        s.stun = .42f;
        s.flash = .115f;
        if (!s.alive()) {
            s.sleep = 7;
            kills++;
            score(s.hunter ? .50f : .34f);
            player.dashCooldown = 0;
            cue(chainMoves==null?BREAK:SLAY, s.x, s.eye(), s.z);
        } else cue(HIT, s.x, s.eye(), s.z);
    }

    void damage(float x, float z) {
        if (player.invulnerable > 0 || player.powered() || player.dash > 0 || ended()) return;
        player.invulnerable = 1.8f;
        player.hurt = .49f;
        hitsTaken++;
        chain = 0;
        cue(HURT, x, 1, z);
        if (--player.hearts <= 0) {
            state = State.LOST;
            sound(DEATH);
        }
    }
}

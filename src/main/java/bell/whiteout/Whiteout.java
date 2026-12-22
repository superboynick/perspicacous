package bell.whiteout;

import bell.Alternative;
import bell.game.Commands;
import bell.game.Cue;
import bell.game.Run;
import bell.game.Runner;
import bell.game.Trace;
import bell.render.InkMesh;
import bell.render.Palette;
import bell.whiteout.Swarm.Drone;
import bell.whiteout.Valley.Solid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static java.lang.Math.*;

/** A snow-rescue sprint. Disable every red rotor, then reach the lit gantry. */
public final class Whiteout extends Alternative {
    public static final int COUNT=6;
    static final int ALERT=0xff412b, SAFE=0x43ffac, ICE=0x53ecff;
    final Valley valley;
    final Downhill movement;
    final Swarm swarm;
    final Magnet magnet;
    final Arsenal arsenal=new Arsenal();
    final AlpineArt art;
    final List<Solid> aid=new ArrayList<>();
    private final Drone[] nearest=new Drone[3];
    private int waypointTick=-1;
    private float gateWarning;
    int disabled;

    public Whiteout(int index) {
        super(index);
        valley=Valley.map(index);
        movement=new Downhill(this);
        swarm=new Swarm(this);
        magnet=new Magnet(this);
        art=new AlpineArt(this);
        for (Solid s : valley.solids) if (s.kind==Valley.Kind.CASE) aid.add(s);
    }

    @Override public float width() { return valley.width; }
    @Override public float depth() { return valley.depth; }
    @Override public String title(boolean zh) { return zh ? valley.titleZh : valley.title; }
    @Override public String story(boolean zh) { return zh ? valley.storyZh : valley.story; }
    @Override public int target() { return valley.target; }
    @Override public Palette palette() { return valley.palette; }

    public boolean open() { return disabled==swarm.drones.size(); }
    public int count() { return disabled; }
    public int total() { return swarm.drones.size(); }
    public int tool() { return magnet.mode; }

    /** In Lift Pass, give up the straight run at the log before a pine hides the left scout. */
    public String secondThrow(boolean zh,String forward,String hurl) {
        if (index!=0 || disabled!=1 || swarm.drones.get(0).alive() || magnet.mode!=Magnet.SPARK ||
                magnet.takedowns!=1 || magnet.throwsMade!=1 || magnet.shots!=0 || movement.jets!=0 ||
                movement.leaps!=0 || player.low || abs(player.x-valley.startX)>1 ||
                abs(player.pitch)>.14f || player.yaw>.12f) return null;
        String keys=forward+" + "+hurl;
        if (movement.vaults==0) {
            if (player.vz>=0 || abs(player.yaw)>.12f) return null;
            return zh ? "上横木就松开 "+keys+"，向左瞄准" : "Release "+keys+" on the log, then aim left";
        }
        Drone left=swarm.drones.get(1);
        if (magnet.toss<=0 && magnet.sight(true)==left)
            return zh ? "金色双箭头    再按 "+hurl+" 投掷" : "Gold arrows    Press "+hurl+" again to throw";
        if (player.yaw<atan2(left.x-player.x,player.z-left.z) || player.grounded && !magnet.visible(left))
            return null;
        return zh ? "松开 "+keys+"，向左瞄准无人机" : "Release "+keys+" and aim at the left drone";
    }

    // The rescue arch spans the X axis. A skinny pine can hide its centre
    // even when a shoulder still has a clear line into the opening.
    private boolean gateVisible() {
        float y=valley.arch.floor+Runner.EYE;
        if (valley.visible(player.x,player.eyeY(),player.z,valley.endX,y,valley.endZ)) return true;
        for (int side=-1;side<=1;side+=2) {
            if (valley.visible(player.x+side*Runner.RADIUS,player.eyeY(),player.z,
                    valley.endX+side*2,y,valley.endZ)) return true;
        }
        return false;
    }

    private String hint(boolean zh,boolean canKick) {
        boolean exiting=open();
        if (exiting && gateVisible())
            return zh ? "穿过绿灯救援门" : "Cross the green rescue gate";
        if (!exiting && gateWarning>0) return zh ? "仍有无人机在空中" : "Clear the drones to open the gate";
        if (movement.nearBeam(14) && !player.low)
            return zh ? "按 Ctrl 从横木下滑过" : "CTRL  Slide under the stacked timber";
        if (canKick) return zh ? "按空格借树弹跃" : "SPACE  Kick off the striped pine";
        if (exiting) {
            // Let the final hit flash finish before suggesting a detour.
            if (player.hit>0) return "";
            return zh ? "绕行前往绿门    按住 TAB 看地图" : "Go around cover    Hold TAB for map";
        }
        if (magnet.returning!=null || magnet.mode==0 && magnet.inFlight())
            return zh ? "金色轨迹投出    青色轨迹接回" : "Gold trail out     Cyan trail back";
        if (magnet.mode==0)
            return zh ? "等待补发时可贴近敌机按左键磁击" : "LMB  Pulse nearby drones while the glove recharges";
        if (magnet.ammo==0)
            return zh ? "右键投掷空枪，命中后自动接枪" : "RMB  Hurl the empty tool to steal a fresh one";
        if (player.hearts<3) {
            for (Solid s : aid) if (player.dist(s.x,s.z)<11)
                return zh ? "靠近黄色急救箱，恢复一格生命" : "Pass a yellow aid crate to regain one heart";
        }
        if (magnet.swapMessage>0 && magnet.mode!=0) {
            return switch (magnet.mode) {
                case Magnet.ARC -> zh ? "电弧可连锁击破邻近目标" : "ARC  Chains to a nearby drone";
                case Magnet.FAN -> zh ? "横切可同时击落一排敌机" : "FAN  Sweep a group at close range";
                default -> zh ? "闪锥速射，右键可直接投掷" : "SPARK  Rapid fire or hurl with RMB";
            };
        }
        if (valley.ice(player.x,player.z))
            return zh ? "冰面上按 Ctrl 滑铲加速" : "CTRL  Carry speed across blue ice";
        if (magnet.request>0)
            return zh ? "已准备吸取下一件掉落装备" : "Ready to catch your next drop";
        if (!magnet.tools.isEmpty() && ticks>360)
            return zh ? "E 吸取装备，右键投掷" : "E  Catch salvage     RMB  Hurl";
        return zh ? "青色准星  左键射击    金色双箭头  右键投掷" : "Cyan cross  LMB  Fire     Gold arrows  RMB  Hurl";
    }

    @Override public Panel panel(boolean zh) {
        String goal=open() ? (zh ? "前往救援门" : "EXTRACT") : (zh ? "击落无人机" : "DOWN DRONES");
        boolean canKick=movement.spring()!=null;
        String jet=canKick ? (zh ? "树跃" : "PINE KICK") : (zh ? "喷射" : "JET");
        return new Panel(goal, disabled+"/"+total(),jet,player.charge,
                magnet.label(zh),hint(zh,canKick),open() ? SAFE : ICE);
    }

    void emit(Cue.Kind kind,float x,float y,float z) { cue(kind,x,y,z); }
    void soundAtPlayer(Cue.Kind kind) { sound(kind); }

    void disable(Drone d,int power,boolean stolen) {
        if (!d.alive()) return;
        player.hit=.135f;
        d.hp-=power;
        d.flash=.115f;
        d.warn=d.charge=0;
        d.wait=.60f;
        if (d.alive()) {
            cue(Cue.Kind.HIT,d.x,d.y,d.z);
            return;
        }
        d.crash=.37f;
        disabled++;
        trace.splits.add(new Trace.Split(d.id,(float)time(),d.x,d.z));
        cue(Cue.Kind.BREAK,d.x,d.y,d.z);
        player.overdrive=1.2f;
        player.dashCooldown=max(0,player.dashCooldown-.74f);
        if (disabled%2==0) player.hearts=min(3,player.hearts+1);
        magnet.release(d,stolen);
        if (open()) {
            swarm.pulses.clear();
            player.dashCooldown=0;
            cue(Cue.Kind.EXIT,valley.endX,valley.ground(valley.endX,valley.endZ)+2,valley.endZ);
        }
    }

    void lose() {
        state=Run.State.LOST;
        sound(Cue.Kind.DEATH);
    }

    /** These rays belong to the optional guide. Query the same eye-to-core
     * line as the weapon, once per displayed simulation tick at most. */
    @Override public List<Marker> guideMarkers() {
        if (waypointTick==ticks) return markers;
        waypointTick=ticks;
        markers.clear();
        if (open()) {
            markers.add(new Marker(valley.endX,valley.ground(valley.endX,valley.endZ)+3.5f,
                    valley.endZ,SAFE,"OUT"));
            return markers;
        }
        Drone hidden=null;
        for (int i=0;i<nearest.length;i++) nearest[i]=null;
        for (Drone d : swarm.drones) {
            if (!d.alive()) continue;
            float distance=player.dist(d.x,d.z);
            Drone last=nearest[nearest.length-1];
            if (last!=null && distance>=player.dist(last.x,last.z)) continue;
            if (!magnet.visible(d)) {
                if (hidden==null || distance<player.dist(hidden.x,hidden.z)) hidden=d;
                continue;
            }
            for (int i=0;i<nearest.length;i++) {
                Drone previous=nearest[i];
                if (previous==null || distance<player.dist(previous.x,previous.z)) {
                    for (int j=nearest.length-1;j>i;j--) nearest[j]=nearest[j-1];
                    nearest[i]=d;
                    break;
                }
            }
        }
        for (Drone d : nearest) if (d!=null)
            markers.add(new Marker(d.x,d.y+1.25f,d.z,ALERT,Integer.toString(d.id+1)));
        if (markers.isEmpty() && hidden!=null)
            markers.add(new Marker(hidden.x,hidden.y,hidden.z,ALERT,Integer.toString(hidden.id+1),true));
        return markers;
    }

    private void firstAid() {
        if (player.hearts>=3) return;
        for (int i=0;i<aid.size();i++) {
            Solid s=aid.get(i);
            if (player.y<s.top+1.2f && s.gap(player.x,player.z)<1.36f
                    && valley.visible(player.x,player.eyeY(),player.z,s.x,s.top+.16f,s.z)) {
                aid.remove(i);
                player.hearts++;
                cue(Cue.Kind.SEAL,s.x,s.top+.2f,s.z);
                return;
            }
        }
    }

    @Override protected void simulate(Commands c,float dt) {
        gateWarning=max(0,gateWarning-dt);
        movement.step(c,dt);
        firstAid();
        magnet.step(c,dt);
        swarm.step(dt);
        if (ended()) return;
        if (player.dist(valley.endX,valley.endZ)<3.45f
                && player.y-valley.ground(valley.endX,valley.endZ)<6.4f) {
            if (open()) {
                state=Run.State.CLEARED;
                sound(Cue.Kind.WIN);
            } else if (gateWarning<=0) {
                gateWarning=2.25f;
                sound(Cue.Kind.LOCKED);
            }
        }
    }

    @Override public void scenery(InkMesh m,Consumer<InkMesh> flush) { art.scenery(m,flush); }
    @Override public void actors(InkMesh m,float time) { art.actors(m,time); }
    @Override public void hands(InkMesh m,float time,float swayX,float swayY) {
        arsenal.draw(m,magnet.mode,magnet.ammo,time,player.stride,
                min(1,player.speed/11)*(player.grounded ? 1 : .28f),
                min(1,player.slide*9),min(1,player.gun/Magnet.FIRE_TIME),
                magnet.toss/Magnet.THROW_TIME,magnet.catchIn/Magnet.CATCH_TIME,
                min(1,max(player.dash*8,max(movement.lift*3,player.overdrive))),
                swayX,swayY);
    }
}

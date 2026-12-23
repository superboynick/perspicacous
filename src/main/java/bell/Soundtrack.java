package bell;

import bell.game.Cue;
import bell.game.Runner;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import static java.lang.Math.*;

/** Short effects are kept resident. Only the current music loop is streamed. */
public final class Soundtrack implements Disposable {
    private final Map<String,Sound> sounds = new HashMap<>();
    private final Set<Sound> played = new HashSet<>();
    private final Random random = new Random();
    private final Options options;
    private boolean enabled;
    private Music music;
    private float musicMix;
    private int step;
    private String current = "";

    public Soundtrack(Options options,boolean enabled) {
        this.options=options;
        this.enabled=enabled;
        if (!enabled) return;
        try {
            for(int mode=0; mode<3; mode++) {
                for(Cue.Kind kind:Cue.Kind.values()) load(name(mode,kind));
                for(int i=1;i<=4;i++) load(prefix(mode)+"foot"+i);
            }
            for(String id:new String[]{"confirm","ready","restart","bell","ui","snow_fire0","snow_fire2","snow_fire3"}) load(id);
        } catch(RuntimeException ex) {
            this.enabled=false;
            System.err.println("Audio output unavailable. "+ex.getMessage());
        }
    }

    private static String prefix(int mode) { return mode==1 ? "snow_" : mode==2 ? "port_":""; }
    static String name(int mode, Cue.Kind kind) {
        return Session.bellMode(mode) && kind==Cue.Kind.BREAK ? "shatter" : prefix(mode)+kind.name().toLowerCase(Locale.ROOT);
    }

    private void load(String id) {
        FileHandle file=Gdx.files.internal("audio/"+id+".wav");
        if (file.exists() && !sounds.containsKey(id)) sounds.put(id,Gdx.audio.newSound(file));
    }

    public void menu(){ loop("cutline"); }
    static String stageMusic(int mode,int level) {
        return switch(mode) {
            case 1 -> level<3?"snowfall":"avalanche";
            case 2 -> level<3?"wake":"redline";
            default -> level<2?"chase":level<4?"middle":"fury";
        };
    }
    public void stage(int mode,int level) { loop(stageMusic(mode,level)); }
    public void browse(int mode) { loop(mode==1?"snowfall":mode==2?"wake":"menu"); }

    private void loop(String id) {
        if(!enabled || current.equals(id)) return;
        FileHandle file=Gdx.files.internal("audio/"+id+".ogg");
        if(!file.exists()) file=Gdx.files.internal("audio/menu.ogg");
        if(music!=null){ music.stop(); music.dispose(); music=null; }
        try {
            music=Gdx.audio.newMusic(file);
            music.setLooping(true); music.setVolume(0); music.play();
            musicMix=0;
            current=id;
        } catch(RuntimeException ex) { System.err.println("Cannot start music. "+ex.getMessage()); }
    }

    public void volume(float dt,boolean soft,boolean focused) {
        if(!focused || options.effects<=0) stopEffects();
        if(music==null) return;
        float target=focused?(soft?.29f:.70f)*options.music*.01f:0;
        musicMix+=(target-musicMix)*(1-(float)exp(-7*dt));
        music.setVolume(musicMix);
    }

    /** A Sound can have several overlapping voices. Stop all instances of
     * each effect used since the last transition, leaving the music in place. */
    public void stopEffects() {
        if(played.isEmpty()) return;
        for(Sound s:played) s.stop();
        played.clear();
    }

    public void ui(String id) {
        if(id.equals("ready") || id.equals("restart")) stopEffects();
        play(id,id.equals("ui")?.34f:.46f,1,0);
    }

    private void play(String id,float gain,float pitch,float pan) {
        Sound s=sounds.get(id);
        if(s==null || !enabled || options.effects<=0) return;
        long voice=s.play(gain*options.effects*.01f,pitch,pan);
        if(voice>=0) played.add(s);
    }

    /** Shared by the desktop sound device and the offline movie exporter. */
    static String effect(Cue cue,Session session,int step) {
        Cue.Kind kind=cue.kind();
        int mode=session.mode;
        if(kind==Cue.Kind.FOOT)return prefix(mode)+"foot"+(step%4+1);
        if(kind==Cue.Kind.FIRE && session.other instanceof Whiteout game && game.tool()!=1)
            return "snow_fire"+game.tool();
        return name(mode,kind);
    }

    static float gain(Cue.Kind kind){
        return switch(kind) {
            case FOOT -> .30f;
            case FIRE -> .46f;
            case IMPACT -> .25f;
            case HIT -> .36f;
            case SEAL,CHARGED,EXIT -> .47f;
            case WIN -> .60f;
            case HUNT,STRIKE -> .41f;
            case BARS -> .23f;
            case SLAY -> .53f;
            case PICK_GUN,PICK_KNIFE -> .37f;
            case PUNCH,SLASH,TOSS_GUN,TOSS_KNIFE -> .44f;
            case GUARD_FIRE -> .42f;
            case GUARD_AIM -> .29f;
            case WHIZ -> .28f;
            case BASH -> .44f;
            case FLY_KICK,STOMP -> .40f;
            case DRY -> .38f;
            default -> .52f;
        };
    }

    private static boolean spatial(Cue.Kind kind){
        return switch(kind){
            case HUNT,HURT,STRIKE,IMPACT,BREAK,GUARD_FIRE,GUARD_AIM,WHIZ,BARS -> true;
            default -> false;
        };
    }

    static float gain(Cue cue,Runner p){
        float volume=gain(cue.kind());
        if(!spatial(cue.kind()))return volume;
        float d=(float)hypot(cue.x()-p.x, cue.z()-p.z);
        return volume*min(1,13/max(1,d));
    }

    static float pan(Cue cue,Runner p){
        if(!spatial(cue.kind()))return 0;
        float dx=cue.x()-p.x,dz=cue.z()-p.z;
        float d=(float)hypot(dx,dz);
        return (float)(dx*cos(p.yaw)+dz*sin(p.yaw))*.76f/max(1,d);
    }

    public void emit(Cue cue,Session session) {
        if(!enabled) return;
        Cue.Kind kind=cue.kind();
        Runner p=session.player;
        String id=effect(cue,session,step);
        if(kind==Cue.Kind.FOOT)step++;
        if(!sounds.containsKey(id)) id=kind==Cue.Kind.FOOT?"foot1":name(0,kind);
        float pitch=switch(kind) {
            case FIRE,HIT,IMPACT,BREAK,FOOT,PUNCH,SLASH,GUARD_FIRE,WHIZ,BASH -> .94f+random.nextFloat()*.105f;
            default -> 1;
        };
        play(id,gain(cue,p),pitch,pan(cue,p));
    }

    @Override public void dispose() {
        if (music!=null) music.dispose();
        for(Sound s:sounds.values()) s.dispose();
        played.clear();
        sounds.clear();
    }
}

package bell;

import bell.game.Run;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Optional hidden WATCH renderer. Supply an empty destination and a TSV with
 * map and tick as the first two fields. The app never opens a real profile.
 */
public final class Spotlights extends TwinDesk {
    private final Path out;
    private final List<String> targets;
    private final boolean cinematic;
    private boolean ran;
    private int shots, pressed=-1, loops, takeovers;

    private Spotlights(Path output, List<String> lines, boolean en, boolean cleanShots) {
        super(null, Versus.defaults(), true);
        out=output;
        targets=lines;
        options.zh=!en;
        cinematic=cleanShots;
    }

    @Override protected void capture(boolean on) {
        if (on) throw new AssertionError("Cursor lock");
    }
    @Override protected void open(Path path) {
        throw new AssertionError("Desktop link");
    }
    @Override void focus(boolean on) {}

    private Input idle(Input original) {
        return (Input) Proxy.newProxyInstance(Input.class.getClassLoader(), new Class<?>[]{Input.class},
                (proxy,method,args) -> switch (method.getName()) {
                    case "getX", "getY" -> -100;
                    case "isKeyJustPressed" -> pressed==(int)args[0];
                    case "isKeyPressed", "isButtonPressed", "isButtonJustPressed" -> false;
                    case "setCursorCatched", "setCursorPosition" -> throw new AssertionError("Desktop pointer");
                    default -> method.invoke(original,args);
                });
    }

    private void press(int key) {
        pressed=key;
        frame(0);
        pressed=-1;
    }
    private void tap(int key) {
        press(key);
        if (page!=Page.REVIEW || !frozen || panel!=Panel.NONE)
            throw new AssertionError("Replay navigation "+key);
    }

    // Actual game handlers advance the two tracks. 'R' below denotes the
    // right arrow in the compact data file. The letter R would rewind.
    private void navigateTo(String route,int target) {
        tap(Input.Keys.HOME);
        for (String move:route.split(" ")) {
            int key=switch (move.charAt(0)) {
                case 'L' -> Input.Keys.LEFT;
                case 'R' -> Input.Keys.RIGHT;
                case 'A' -> Input.Keys.A;
                case 'D' -> Input.Keys.D;
                case '[' -> Input.Keys.LEFT_BRACKET;
                case ']' -> Input.Keys.RIGHT_BRACKET;
                case ',' -> Input.Keys.COMMA;
                case '.' -> Input.Keys.PERIOD;
                default -> throw new IllegalArgumentException(move);
            };
            int repeats=move.length()==1?1:Integer.parseInt(move.substring(1));
            for (int i=0;i<repeats;i++) tap(key);
        }
        at(target,route);
    }
    private void at(int target,String what) {
        if (page!=Page.REVIEW || Math.abs(race.elapsed()*Run.HZ-target)>.000001)
            throw new AssertionError(what+" reached "+race.elapsed()*Run.HZ+" instead of "+target);
        for(int side=0;side<2;side++) {
            Session s=race.game(side);
            if((s.bell==null?s.other.ticks:s.bell.ticks)!=target)
                throw new AssertionError(what+" side "+side+" at target "+target);
        }
    }

    private void takeOverCheck(int key,int target) {
        TwinRace original=race;
        press(key);
        if (page!=Page.READY || !race.live(0) || !race.live(1))
            throw new AssertionError("Two-player practice");
        Session left=race.game(0), right=race.game(1);
        var a=left.player;
        var b=right.player;
        if (left==right || a==b || a.x!=b.x || a.y!=b.y || a.z!=b.z ||
                a.yaw!=b.yaw || a.pitch!=b.pitch || a.speed!=b.speed || a.charge!=b.charge ||
                a.hearts!=b.hearts || !left.trace.splits.equals(right.trace.splits))
            throw new AssertionError("Unequal practice state");
        tap(Input.Keys.BACKSPACE);
        if (race!=original || !inputs) throw new AssertionError("Lost review");
        at(target,"Return to cue");
        takeovers++;
    }

    private void lessonCheck(String[] cells,int target) {
        tap(Input.Keys.F6);
        at(target,"F6");
        if (!inputs || !tags[0].equals("PUSH") || !tags[1].equals("ROOKIE") || SPEED[rate]!=.5f)
            throw new AssertionError("Lesson pairing, keys or rate");
        shot(cells[0]+"-cue");
        int from=Integer.parseInt(cells[4]), to=Integer.parseInt(cells[5]);
        press(Input.Keys.SPACE);
        at(from,"Clip start");
        int tick=from;
        while (tick<to) {
            int next=Math.min(tick<target?target:to,tick+12);
            frame((next-tick)*2d/Run.HZ);
            if (frozen) throw new AssertionError("Unexpected pause");
            at(next==to?from:next,"Half speed");
            tick=next;
        }
        loops++;
        tap(Input.Keys.F6);
        at(target,"Return after loop");
        tap(Input.Keys.PERIOD);
        at(target+1,"Step after cue");
        tap(Input.Keys.F6);
        at(target,"Restore cue");
        takeOverCheck(Input.Keys.B,target);
        takeOverCheck(Input.Keys.N,target);
        room();
    }

    private void shot(String id) {
        paint(0);
        int w=Gdx.graphics.getBackBufferWidth(), h=Gdx.graphics.getBackBufferHeight();
        Pixmap pixels=Pixmap.createFromFrameBuffer(0,0,w,h);
        try {
            PixmapIO.writePNG(Gdx.files.absolute(out.resolve(id+".png").toString()),pixels,3,true);
        } finally { pixels.dispose(); }
        if (Gdx.gl.glGetError()!=GL20.GL_NO_ERROR) throw new AssertionError("OpenGL "+id);
        shots++;
    }

    private void scene(String line) {
        String[] cells=line.split("\t",-1);
        String id=cells[0];
        if (!id.matches("[123]-[123456]")) throw new IllegalArgumentException(id);
        int target=Integer.parseInt(cells[1]);
        choose(id.charAt(0)-'1',id.charAt(2)-'1');
        start(TwinSet.Event.WATCH);
        if (!tags[0].equals("PUSH") || !tags[1].equals("ROOKIE") || !inputs)
            throw new AssertionError("Select PUSH / ROOKIE");
        if (cells.length>=7) navigateTo(cells[6],target);
        // Warm up camera easing, hit flashes and particles in real playback.
        int span=Math.min(target,60);
        seek((target-span)/(double)Run.HZ);
        frozen=false;
        while (span>0) {
            int steps=Math.min(span,2);
            advance(steps/(double)Run.HZ);
            if (span>2) paint(steps/(float)Run.HZ);
            span-=steps;
        }
        frozen=true;
        for (int side=0;side<2;side++) {
            Session s=race.game(side);
            int at=s.bell==null?s.other.ticks:s.bell.ticks;
            if (at!=target || page!=Page.REVIEW) throw new AssertionError(id+" tick "+at+" != "+target);
        }
        System.out.println(id+" #"+target+"   "+actions[0].label(target,false)+"   "+actions[1].label(target,false));
        shot(id);
        map=true;
        shot(id+"-map");
        map=false;
        if (cinematic) {
            clean=true;
            shot(id+"-clean");
        }
        room();
        if (cells.length>=7) lessonCheck(cells,target);
    }

    @Override public void render() {
        if (ran) return;
        ran=true;
        Input original=Gdx.input;
        try {
            Gdx.input=idle(original);
            for (String line:targets) scene(line);
            System.out.println(shots+" WATCH images, "+loops+" F6 loops, "+takeovers+" practice starts.");
        } finally {
            Gdx.input=original;
            Gdx.app.exit();
        }
    }

    public static void main(String[] args) throws Exception {
        Path out=Files.createDirectory(Path.of(args[0])).toAbsolutePath();
        List<String> rows=Files.readAllLines(Path.of(args[1]));
        if (rows.size()<2) throw new IllegalArgumentException("Missing scenes");
        Spotlights app=new Spotlights(out,rows.subList(1,rows.size()),
                args.length>2 && args[2].equals("en"), args.length>3 && args[3].equals("clean"));
        var config=Versus.configuration(app,true,true);
        config.setWindowedMode(1600,900);
        new Lwjgl3Application(app,config);
    }
}

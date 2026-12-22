package bell;

import bell.game.Run;
import bell.game.Trace;
import bell.render.SceneRenderer;
import bell.ui.Canvas;
import bell.whiteout.TwinSight;
import bell.whiteout.Whiteout;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static bell.Session.*;

/** Silent, invisible framebuffer tests. No input capture or player profile.
 * Pass a fresh directory as the only argument to save selected screenshots. */
public final class TwinHudChecks extends ApplicationAdapter {
    private static final int[][] SIZES = {
            {640,720}, {1280,360}, {512,768}, {960,540}, {960,270},
            {360,405}, {361,406}, {720,202}, {721,203}, {1440,345}
    };
    private final TwinHud hud = new TwinHud();
    private final Options options = new Options();
    private final Path folder;
    private Canvas canvas;
    private SceneRenderer scene;
    private int shots, renders, centres, bearings, details, insets;
    private boolean done;

    private TwinHudChecks(Path folder) { this.folder = folder; }

    public static void main(String[] args) throws IOException {
        verifyClock();
        Path folder = args.length == 0 ? null : Path.of(args[0]).toAbsolutePath();
        if (folder != null) {
            if (Files.exists(folder)) throw new IOException("Use a fresh screenshot directory.");
            Files.createDirectories(folder);
        }
        TwinHudChecks test = new TwinHudChecks(folder);
        var config = new Lwjgl3ApplicationConfiguration();
        config.setInitialVisible(false);
        config.setWindowedMode(720,405);
        config.disableAudio(true);
        config.useVsync(false);
        new Lwjgl3Application(test, config);
        if (!test.done) throw new AssertionError("Incomplete HUD test");
    }

    private static void verifyClock() {
        Session a = Catalog.start(SNOW, 0), b = Catalog.start(SNOW, 0);
        a.trace.splits.add(new Trace.Split(1, .25f, 0, 0));
        if (Double.isFinite(TwinHud.splitGap(a, b, 0, 0))) throw new AssertionError("Premature split");
        b.trace.splits.add(new Trace.Split(2, .25f, 0, 0));
        if (TwinHud.splitGap(a, b, .0006, .0004) != .001) throw new AssertionError("Round each clock");
        a.trace.splits.add(new Trace.Split(0, .25f, 0, 0));
        if (TwinHud.splitGap(b, a, 0, .15) != -.15) throw new AssertionError("Use common count");
        b.trace.splits.add(new Trace.Split(0, .5f, 0, 0));
        if (TwinHud.splitGap(a, b, .15, 0) != -.1) throw new AssertionError("Shared split delay");
        Tape route = GuideRuns.get(PORT, 0);
        Tape.Player end = route.player();
        end.seek(route.duration());
        Session finisher = end.session();
        double edge = (Math.round(route.duration()*1000) + 10.50001)/1000 - route.duration();
        double expected = (Math.round((edge + route.duration())*1000) - Math.round(route.duration()*1000))/1000.;
        if (TwinHud.splitGap(finisher, finisher, edge, 0) != expected)
            throw new AssertionError("Finish precision");
    }

    @Override public void create() {
        canvas = new Canvas();
        scene = new SceneRenderer();
        options.quality = 0;
    }

    private static void check(String stage) {
        int error = Gdx.gl.glGetError();
        if (error != GL20.GL_NO_ERROR) throw new AssertionError(stage + " OpenGL " + error);
    }

    private void save(FrameBuffer f, String name) {
        if (folder == null) return;
        Pixmap image = Pixmap.createFromFrameBuffer(0,0,f.getWidth(),f.getHeight());
        try {
            String file = name + "-" + f.getWidth() + "x" + f.getHeight() + ".png";
            PixmapIO.writePNG(Gdx.files.absolute(folder.resolve(file).toString()), image, 2, true);
            shots++;
        } finally {
            image.dispose();
        }
    }

    private void renderLane(FrameBuffer f, Session game, Session other, int side,
                            boolean zh, double delay, String tag, String shot) {
        scene.seek(game, options);
        scene.draw(game, options, null, 0, null, f);
        f.begin();
        try {
            canvas.begin();
            hud.draw(canvas, game, other, scene.camera, side, zh, game.time() + delay, delay,
                    side == 0 ? 0 : .275, tag);
            canvas.end();
            if (shot != null) save(f, shot);
            if (other != null) {
                canvas.begin();
                hud.map(canvas, game, other, side, zh);
                canvas.end();
                if (shot != null && game.index == 0) save(f, "map-" + shot);
            }
            renders++;
            check("lane " + game.key());
        } finally {
            f.end();
        }
    }

    // Render just the HUD against black so a bright tree, cloud or gate
    // cannot make a missing aiming mark pass a pixel check.
    private void hudOnly(Session game, FrameBuffer f) {
        scene.seek(game, options);
        hud.reset();
        scene.draw(game, options, null, 0, null, f);
        f.begin();
        Gdx.gl.glClearColor(0,0,0,1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        canvas.begin();
        hud.draw(canvas, game, null, scene.camera, 0, true, 0, 0, 0, "P1");
        canvas.end();
    }

    private void reticle(Session game, FrameBuffer f) {
        hudOnly(game, f);
        int w = f.getWidth(), h = f.getHeight();
        Pixmap centre = Pixmap.createFromFrameBuffer(w/2-12, h/2-12, 24, 24);
        try {
            int lit = 0;
            for (int x=-12; x<12; x++) for (int y=-12; y<12; y++) {
                int pixel = centre.getPixel(x+12, y+12);
                if ((pixel>>>16 & 255) < 215 || (pixel>>>8 & 255) < 195) continue;
                if (Math.abs(x)<=1 && Math.abs(y)<=1) lit |= 1;
                if (x>=2) lit |= 2;
                if (x<=-2) lit |= 4;
                if (y>=2) lit |= 8;
                if (y<=-2) lit |= 16;
            }
            if (lit != 31) throw new AssertionError("Reticle " + w + "x" + h + " world " + game.mode + " mask " + lit);
            centres++;
        } finally {
            centre.dispose();
            f.end();
        }
    }

    private void arrows(Session game, FrameBuffer f) {
        int w = f.getWidth(), h = f.getHeight();
        TwinSight scan = new TwinSight();
        scan.update((Whiteout)game.other, 71, (float)w/h);
        if (!scan.canShoot() || !scan.canThrow()) throw new AssertionError("Opening lock lost");
        int red = game.other.guideMarkers().get(0).rgb();
        float[][] views = {{0, -1.1f}, {0, 1.1f}, {1.52f, 0}, {-1.52f, 0},
                {0, -1.46f}, {0, 1.46f}};
        for (int fov : new int[]{38, 55, 71, 95, 98}) {
            options.fov = fov;
            for (int i=0; i<views.length; i++) {
                game.player.yaw = views[i][0];
                game.player.pitch = views[i][1];
                hudOnly(game, f);
                Pixmap image = Pixmap.createFromFrameBuffer(0, 0, w, h);
                try {
                    int bits = 0;
                    for (int x=0; x<w; x++) for (int y=0; y<h; y++) {
                        int pixel = image.getPixel(x, y) >>> 8;
                        if ((pixel & 0xfcfcfc) != (red & 0xfcfcfc)) continue;
                        // A second visible drone can still have its own red
                        // marker in the world. Count just the edge bands.
                        if (x > w*.32 && x < w*.68 && (y < h*.32 || y > h*.68)) bits |= y > h/2 ? 1 : 2;
                        if (y > h*.36 && y < h*.64 && (x < w*.08 || x > w*.92)) bits |= x < w/2 ? 4 : 8;
                    }
                    if (bits != (1 << (i % 4))) {
                        save(f, "arrow-fail-" + fov + "-" + i);
                        throw new AssertionError("Arrow " + w + "x" + h + " FOV " + fov
                                + " view " + i + " mask " + bits);
                    }
                    bearings++;
                } finally {
                    image.dispose();
                    f.end();
                }
            }
        }
        options.fov = 71;
    }

    // The hand renderer preserves its own projection in wide windows. A
    // rope attached at a fixed fraction of the screen starts in empty air.
    private void palm(FrameBuffer f) {
        Tape.Player guide = GuideRuns.get(BELL, 0).player();
        guide.seek(312.0 / Run.HZ);
        if (guide.session().player.pull <= 0) throw new AssertionError("Expected active tether");
        hudOnly(guide.session(), f);
        int w = f.getWidth(), h = f.getHeight();
        int x = Math.round(w*.5f - .325f*Math.min(w/1.55f, h));
        int y = Math.round(h*.301f);
        Pixmap palm = Pixmap.createFromFrameBuffer(x-4, y-4, 9, 9);
        try {
            int gold = 0;
            for (int i = 0; i < 9; i++) for (int j = 0; j < 9; j++) {
                int rgb = palm.getPixel(i,j) >>> 8;
                if ((rgb >>> 16) > 220 && (rgb >> 8 & 255) > 170 && (rgb & 255) < 80) gold++;
            }
            if (gold == 0) throw new AssertionError("Detached rope at " + w + "x" + h);
            details++;
        } finally {
            palm.dispose();
            f.end();
        }
    }

    private void slide(FrameBuffer f) {
        Tape.Player guide = GuideRuns.get(SNOW, 1).player();
        guide.seek(24.0 / Run.HZ);
        Whiteout world = (Whiteout)guide.session().other;
        if (!new TwinSight().slide(world) || !world.guideMarkers().get(0).bearingOnly())
            throw new AssertionError("Expected a low beam and a hidden drone");
        hudOnly(guide.session(), f);
        int w = f.getWidth(), h = f.getHeight();
        Pixmap image = Pixmap.createFromFrameBuffer(0, 0, w, h);
        try {
            int red = 0, gold = 0;
            for (int x=0; x<w; x++) for (int y=0; y<h/2; y++) {
                int rgb = image.getPixel(x, y) >>> 8;
                if ((rgb >>> 16) < 220 || (rgb & 255) > 78) continue;
                if (x > w*.3 && x < w*.7 && (rgb >> 8 & 255) < 100) red++;
                if (x > w*.75 && (rgb >> 8 & 255) > 170) gold++;
            }
            if (red < 3 || gold < 3) throw new AssertionError("Compass or slide hint covered at " + w + "x" + h);
            details++;
        } finally {
            image.dispose();
            f.end();
        }
    }

    private void playback(FrameBuffer f) {
        // The replay uses one control strip across the full window.
        // In stacked layout it covers twice the fraction of the lower view.
        Tape.Player tape = GuideRuns.get(SNOW,1).player();
        tape.seek(24.0 / Run.HZ);
        for (float fraction : new float[]{96f/900, 192f/900}) {
            hud.inset(fraction);
            hudOnly(tape.session(), f);
            int w = f.getWidth(), h = (int)(fraction*f.getHeight());
            Pixmap strip = Pixmap.createFromFrameBuffer(0,0,w,h);
            try {
                for (int x = 0; x < w; x++) for (int y = 0; y < h; y++)
                    if (strip.getPixel(x,y) >>> 8 != 0)
                        throw new AssertionError("HUD under timeline at " + w + "x" + f.getHeight());
                insets++;
            } finally {
                strip.dispose();
                f.end();
                hud.inset(0);
            }
        }
    }

    @Override public void render() {
        if (done) return;
        FrameBuffer[] targets = new FrameBuffer[SIZES.length];
        try {
            for (int j = 0; j < SIZES.length; j++) {
                int[] size = SIZES[j];
                FrameBuffer f = targets[j] = new FrameBuffer(Pixmap.Format.RGBA8888, size[0], size[1], false);
                canvas.resize(size[0], size[1]);
                for (int m = 0; m < Catalog.MODES; m++) reticle(Catalog.start(m,0), f);
                arrows(Catalog.start(SNOW,0), f);
                palm(f);
                slide(f);
                playback(f);
                if (folder != null) renderLane(f, Catalog.start(SNOW,0), null, 0, true, 0, "P1", "aim");
            }
            for (int m = 0; m < Catalog.MODES; m++) for (int i = 0; i < Catalog.COUNTS[m]; i++) {
                Tape route = GuideRuns.get(m,i);
                Tape.Player a = route.player(), b = route.player();
                double head = .57*route.duration();
                a.seek(head);
                b.seek(head + .275);
                for (FrameBuffer f : targets) {
                    canvas.resize(f.getWidth(), f.getHeight());
                    for (int side=0; side<2; side++) {
                        Session me = side == 0 ? a.session() : b.session();
                        Session rival = side == 0 ? b.session() : a.session();
                        String label = side == 0 ? "P1" : "GUIDE";
                        String name = i == 0 ? (side==0 ? "zh-" : "en-") + Catalog.KEYS[m] : null;
                        renderLane(f, me, rival, side, side==0, side==0 ? .275 : 0, label, name);
                    }
                }
                a.seek(route.duration());
                b.seek(route.duration());
                if (!a.valid() || !b.valid() || !a.finished() || !b.finished()
                        || a.session().state() != Run.State.CLEARED)
                    throw new AssertionError("Drawing altered playback " + route.key());
            }
            check("end");
            System.out.println("Verified " + centres + " reticles, " + bearings + " target directions, "
                    + details + " rope and slide cases, " + insets + " timeline insets, "
                    + renders + " views and " + Catalog.TOTAL
                    + " dual route clears. Saved " + shots + " screenshots.");
            done = true;
            Gdx.app.exit();
        } finally {
            for (FrameBuffer f : targets) if (f != null) f.dispose();
        }
    }

    @Override public void dispose() {
        scene.dispose();
        canvas.dispose();
    }
}

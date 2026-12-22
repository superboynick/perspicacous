package bell.ui;

import bell.Session;
import bell.breakline.Breakline;
import bell.breakline.HarborChart;
import bell.game.Maze;
import bell.game.Runner;
import bell.game.Shade;
import bell.game.Trace;
import bell.whiteout.ValleyChart;
import bell.whiteout.Whiteout;

import static bell.ui.Canvas.*;
import static java.lang.Math.*;

/** North-up telemetry. A lane may be only 202 pixels tall, so the two
 * location symbols have a minimum size independent of the terrain scale. */
public final class TwinSightMap {
    private final Canvas c;
    private Session source;
    private CourseChart chart;

    public TwinSightMap(Canvas canvas) { c = canvas; }

    public void draw(Session game, Session rival, int ink,
                     float left, float top, float width, float height, boolean detail) {
        if (game != source) {
            source = game;
            if (game.bell != null) chart = new Streets(c, game);
            else if (game.other instanceof Whiteout w) chart = new ValleyChart(c, w);
            else chart = new HarborChart(c, (Breakline)game.other);
        }
        // A race opponent may start moving later. Show their progress so far
        // instead of seeking a saved ghost to the local player's clock.
        Trace route = rival != null && rival.key() == game.key() ? rival.trace : null;
        chart.paint(game, null, left, top, width, height, true, detail, route, ink);
        float r = detail ? c.atLeastPixels(12, 6) : c.atLeastPixels(7, 2.7f);
        if (detail && game.other != null && !game.other.guideMarkers().isEmpty()) {
            var goal = game.other.guideMarkers().get(0);
            float x = chart.sx(goal.x()), y = chart.sy(goal.z());
            c.circle(x, y, r, .52f*r, BLACK, .96f);
            c.circle(x, y, r, .26f*r, goal.rgb(), 1);
        }
        if (route != null) {
            float x = chart.sx(rival.player.x), y = chart.sy(rival.player.z);
            c.diamond(x, y, r*1.23f, BLACK, 1);
            c.diamond(x, y, r, ink, 1);
        }
        Runner p = game.player;
        arrow(p, 1.27f*r, BLACK);
        arrow(p, r, WHITE);
    }

    private void arrow(Runner p, float r, int ink) {
        float x = chart.sx(p.x), y = chart.sy(p.z);
        float a = r*(float)sin(p.yaw), b = r*(float)-cos(p.yaw);
        c.tri(x + 1.28f*a, y + 1.28f*b, x + .76f*b - .73f*a, y - .76f*a - .73f*b,
                x - .76f*b - .73f*a, y + .76f*a - .73f*b, ink, 1);
    }

    /** Draw traversable cells as a continuous ink shape even in the minimap. */
    private static final class Streets extends CourseChart {
        Streets(Canvas c, Session game) {
            super(c);
            include(0,0);
            include(game.width(), game.depth());
        }

        @Override protected void terrain(Session game) {
            Maze map = game.bell.maze;
            float tile = k*Maze.CELL;
            for (int row = 0; row < map.depth; row++) for (int col = 0; col < map.width; col++) {
                char kind = map.at(col, row);
                if (kind == '#') continue;
                int ink = switch (kind) {
                    case '%', '=', 'v' -> 0x995c3b;
                    case '^', 'g', 'c' -> 0x796bb4;
                    default -> 0x475164;
                };
                c.rect(sx(col*Maze.CELL), sy(row*Maze.CELL), tile + .4f, tile + .4f, ink);
            }
        }

        @Override protected void markers(Session game) {
            Maze map = game.bell.maze;
            float r = c.atLeastPixels(k*Maze.CELL*.58f, detail ? 4 : 1.6f);
            for (int i = 0; i < map.seals.size(); i++) if (!game.bell.taken[i]) {
                Maze.Point goal = map.seals.get(i);
                diamond(goal.x(), goal.z(), r, MINT);
            }
            for (Shade hunter : game.bell.shades)
                if (hunter.alive()) diamond(hunter.x, hunter.z, .68f*r, RED);
            ring(map.exit.x(), map.exit.z(), 1.24f*r, GOLD);
        }
    }
}

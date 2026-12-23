package bell.game;

import java.util.Arrays;

import static bell.game.Maze.*;
import static java.lang.Math.*;

/**
 * A single breadth-first search from the runner serves both the pursuers
 * and the optional next-turn hint. The queue holds flattened grid indices.
 */
public final class Navigation {
    private final int[] parent, dist, queue;
    private final int width, depth,area;
    private final boolean reverse;
    private final Maze maze;
    private int origin = -1, revision = -1;

    public Navigation(Maze maze) { this(maze,false); }
    Navigation(Maze maze,boolean reverse) {
        this.maze = maze;
        this.reverse=reverse;
        width = maze.width;
        depth = maze.depth;
        area=width*depth;
        parent = new int[maze.terrain==null?area:area*2];
        dist = new int[parent.length];
        queue = new int[parent.length];
    }

    private void push(int next, int previous, int tail) {
        queue[tail] = next;
        parent[next] = previous;
        dist[next] = dist[previous] + 1;
    }

    public void update(float x, float z) { update(x,maze.deck(tile(x),tile(z)),z); }

    public void update(float x,float y,float z) {
        int start=index(x,y,z);
        if (origin == start && revision == maze.revision) return;
        origin = start;
        revision = maze.revision;
        Arrays.fill(parent, -1);
        Arrays.fill(dist, Integer.MAX_VALUE);
        parent[start] = start;
        dist[start] = 0;
        queue[0] = start;
        int tail = 1;
        for (int head = 0; head < tail; head++) {
            int p = queue[head];
            if(maze.terrain!=null) {
                tail=flood(p,tail);
                continue;
            }
            for (int side = 0; side < 4; side++) {
                int n = p + (side == 0 ? -width : side == 1 ? 1 : side == 2 ? width : -1);
                if (n < 0 || n >= width * depth || parent[n] != -1) continue;
                char c = maze.at(n % width, n / width);
                if (walkable(c) || (!walkable(maze.at(p % width, p / width)) && c != '#' && c != '%'))
                    push(n, p, tail++);
            }
        }
    }

    // The first layer contains landings, stairs and the upper face of a
    // bridge. Only a bridge can also have a lower node at the same (x,z).
    private int flood(int p,int tail) {
        int x=p%width, z=row(p);
        for(int side=0;side<4;side++) {
            int nx=x+(side==1?1:side==3?-1:0),nz=z+(side==0?-1:side==2?1:0);
            if(!walkable(maze.at(nx,nz)))continue;
            int count=maze.terrain.bridge(nx,nz)?2:1;
            for(int layer=0;layer<count;layer++){
                int n=nx+nz*width+layer*area;
                if(parent[n]>=0)continue;
                float edgeX=(center(x)+center(nx))*.5f,edgeZ=(center(z)+center(nz))*.5f;
                int from=reverse?n:p, to=reverse?p:n;
                float high=height(from,edgeX,edgeZ),low=height(to,edgeX,edgeZ);
                if(low>high+Terrain.STEP_UP || (to>=area && high>Terrain.UNDER-1.82f))continue;
                if(from>=area && low>0)continue;
                push(n,p,tail++);
            }
        }
        return tail;
    }

    private float height(int i,float x,float z) {
        return i>=area?0:maze.terrain.topAt(i%width,row(i),x,z);
    }

    public int row(int cell){return (cell%area)/width;}
    public int index(float x, float z) { return tile(z) * width + tile(x); }
    public int index(float x,float y,float z) {
        int i=index(x,z);
        return maze.terrain!=null && y<Terrain.DECK-.003f && maze.terrain.bridge(tile(x),tile(z)) ? i+area:i;
    }
    public int next(int cell) { return cell < 0 || cell >= parent.length ? -1 : parent[cell]; }
    public int steps(Point p) { return dist[p.row() * width + p.col()]; }

    public Point nearest(Run run) {
        if (run.open()) return maze.exit;
        int best = Integer.MAX_VALUE;
        Point result = null;
        for (int i = 0; i < maze.seals.size(); i++) {
            if (run.taken[i]) continue;
            Point p = maze.seals.get(i);
            if (result == null || steps(p) < best) {
                best = steps(p);
                result = p;
            }
        }
        return result;
    }

    /** Height of the HUD marker above a landing or the edge of a raised walkway. */
    public float hintY(int cell) {
        if(maze.terrain!=null)return height(cell,center(cell%width),center(row(cell)))+.71f;
        char start = maze.at(origin % width, origin / width);
        float floor = top(maze.at(cell % width, cell / width));
        if (start == '^' && floor > 0) return floor + 1.2f;
        return max(top(start), floor) + .58f;
    }

    /** x,z locate a tile centre relative to the runner. Check the segment's
     * intersections with the tile on the X, Z and perpendicular axes, then
     * include grazes where a tile corner catches the runner's shoulder.
     * The start and end points themselves are already clear. */
    private static boolean crosses(float x, float z, float dx, float dz, float radius) {
        float half = CELL * .5f;
        if (abs(x - dx * .5f) <= half + abs(dx) * .5f
                && abs(z - dz * .5f) <= half + abs(dz) * .5f
                && abs(x * dz - z * dx) <= half * (abs(dx) + abs(dz))) return true;
        if (radius == 0) return false;
        float length2 = dx * dx + dz * dz;
        for (int corner = 0; corner < 4; corner++) {
            float cx = x + ((corner & 1) == 0 ? half : -half);
            float cz = z + ((corner & 2) == 0 ? half : -half);
            float along = cx * dx + cz * dz;
            float cross = cx * dz - cz * dx;
            if (along > 0 && along < length2 && cross * cross < length2 * radius * radius)
                return true;
        }
        return false;
    }

    /** A seal can be visible above a wall too high for a ground-level hook.
     * Find the first lip on the path, including grazes with the shoulder. */
    float lowWallDistance(Runner p, Aim.Target seal) {
        float x = seal.x(), z = seal.z(), r = Runner.RADIUS;
        float dx = x - p.x, dz = z - p.z, half = CELL * .5f + r, first = 1;
        int right = tile(max(x, p.x) + r), bottom = tile(max(z, p.z) + r);
        for (int row = tile(min(z, p.z) - r); row <= bottom; row++) {
            for (int col = tile(min(x, p.x) - r); col <= right; col++) {
                if (maze.at(col, row) != 'v') continue;
                float cx = center(col) - p.x, cz = center(row) - p.z;
                if (!crosses(cx, cz, dx, dz, r)) continue;
                float tx = dx == 0 ? 0 : (abs(cx) - half) / abs(dx);
                float tz = dz == 0 ? 0 : (abs(cz) - half) / abs(dz);
                // Motion slides along a flat face if the seal lies past its end.
                // A shoulder striking a corner can catch on both axes.
                if (tx > tz) {
                    if (abs(cz) - abs(dz) * tx <= CELL * .5f && maze.at(col, tile(z)) != 'v') continue;
                } else if (abs(cx) - abs(dx) * tz <= CELL * .5f && maze.at(tile(x), row) != 'v') continue;
                first = min(first, max(0, max(tx, tz)));
            }
        }
        // Seal pulls dip toward the ground. A straight line to ground level
        // is a conservative lower bound on the height of the runner's feet.
        if (first == 1 || p.y * (1 - first) + .003f >= top('v')) return Float.POSITIVE_INFINITY;
        return first * p.dist(x, z);
    }

    /** Sight alone can lead straight into a waist-high fence. Use the same
     * radius and step threshold as the movement code. */
    private boolean clearPath(int cell, Runner p) {
        float x = center(cell % width), z = center(cell / width), r = Runner.RADIUS;
        boolean under = maze.lowRoof(p.x, p.z, r);
        boolean onPad = maze.at(p.x, p.z) == '^';
        boolean lifting = onPad && (!p.onPad || !p.grounded);
        float stepHeight = lifting ? max(PLATFORM, p.y) : p.y;
        int right = tile(max(x, p.x) + r), bottom = tile(max(z, p.z) + r);
        for (int row = tile(min(z, p.z) - r); row <= bottom; row++) {
            for (int col = tile(min(x, p.x) - r); col <= right; col++) {
                char c = maze.at(col, row);
                boolean pad = c == '^' && !onPad && p.grounded && p.y < .01f;
                if (!pad && top(c) <= stepHeight + .003f && (under || c != 'c')) continue;
                if (crosses(center(col) - p.x, center(row) - p.z, x - p.x, z - p.z, pad ? 0 : r))
                    return false;
            }
        }
        return true;
    }

    /** Choose the furthest traversable waypoint on the next four cells of
     * the route. On a platform the ledge itself can hide the ground below. */
    public int hint(Point p, Runner runner) {
        int n = p.row() * width + p.col();
        if(maze.terrain!=null) {
            if(dist[n]==Integer.MAX_VALUE)return -1;
            while(dist[n]>3)n=next(n);
            while(n>=0 && n!=origin) {
                int prev=next(n);
                if(prev==origin)return n;
                if((n%width==origin%width || row(n)==row(origin))
                    && maze.visible(runner.x,runner.eyeY(),runner.z,center(n%width),hintY(n),center(row(n))))return n;
                n=prev;
            }
            return n;
        }
        while (n >= 0 && dist[n] > 4) n = next(n);
        int fallback = -1;
        while (n >= 0 && n != origin) {
            if (clearPath(n, runner)) {
                if (maze.visible(runner.x, runner.eyeY(), runner.z,
                        center(n % width), hintY(n), center(n / width))) return n;
                fallback = n;
            }
            n = next(n);
        }
        if (fallback >= 0) return fallback;
        // A launch pad fires only once per entry. Move back onto the road
        // if a missed jump has left us at the foot of a raised platform.
        if (runner.grounded && runner.onPad) {
            int best = Integer.MAX_VALUE;
            for (int side = 0; side < 4; side++) {
                int step = origin + (side == 0 ? -width : side == 1 ? 1 : side == 2 ? width : -1);
                int delta = abs(step % width - p.col()) + abs(step / width - p.row());
                if (delta < best && walkable(maze.at(step % width, step / width)) && clearPath(step, runner)) {
                    best = delta;
                    n = step;
                }
            }
        }
        return n;
    }
}

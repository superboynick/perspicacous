package bell.game;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/**
 * A row is a strip running west to east. Unit length is one metre, +Z is south.
 * Heights turn a simple editable character grid into a 3D collision world.
 */
public final class Maze {
    public static final int CELL = 4;
    public static final float WALL = 5.4f, CEILING = 1.16f, PLATFORM = 2.6f;
    public final int width, depth;
    /** Original map text stays constant when a runner breaks a gate. */
    public final String layout;
    private final char[][] cells;
    public final Point start, exit;
    public final List<Point> seals = new ArrayList<>(), rings = new ArrayList<>();
    public final List<Point> hunters = new ArrayList<>(), watchers = new ArrayList<>();
    public final List<Point> tokens = new ArrayList<>(), gates = new ArrayList<>(), pads = new ArrayList<>();
    /** A numeral in a prison map marks a portcullis and its seal cost. */
    public record Lock(Point cell,int cost) {}
    public final List<Lock> locks = new ArrayList<>();
    public final boolean underground;
    public final Terrain terrain;
    public final List<Point> knives=new ArrayList<>(), pistols=new ArrayList<>();
    public int revision;

    public record Point(int col, int row) {
        public float x() { return center(col); }
        public float z() { return center(row); }
        public float dist2(float x, float z) { return sq(x() - x) + sq(z() - z); }
    }

    public Maze(String source) { this(source, false); }

    Maze(String source, boolean underground) {
        this.underground=underground;
        String[] grids=underground?source.stripTrailing().split("\\R---\\R",-1):new String[]{source};
        if(grids.length>2)throw new IllegalArgumentException("Extra grid");
        layout = grids[0];
        String[] rows = layout.stripTrailing().split("\\R");
        terrain=grids.length==1?null:new Terrain(rows,grids[1].split("\\R"));
        depth = rows.length;
        width = rows[0].length();
        if (width < 3 || depth < 3) throw new IllegalArgumentException("Empty maze");
        cells = new char[depth][width];
        Point spawn = null, end = null;
        for (int z = 0; z < depth; z++) {
            if (rows[z].length() != width) throw new IllegalArgumentException("Uneven row " + z);
            for (int x = 0; x < width; x++) {
                char c = rows[z].charAt(x);
                if ((x == 0 || x == width - 1 || z == 0 || z == depth - 1) && c != '#')
                    throw new IllegalArgumentException("Open boundary at " + x + ", " + z);
                if (underground && c >= '1' && c <= '9') {
                    locks.add(new Lock(new Point(x,z),c-'0'));
                    c='#';
                }
                if(underground && (c=='K' || c=='P')) {
                    (c=='K'?knives:pistols).add(new Point(x,z));
                    c='.';
                }
                cells[z][x] = c;
                Point point = new Point(x, z);
                switch (c) {
                    case '@' -> {
                        if (spawn != null) throw new IllegalArgumentException("Two starts");
                        spawn = point;
                    }
                    case 'E' -> {
                        if (end != null) throw new IllegalArgumentException("Two exits");
                        end = point;
                    }
                    case 'S' -> seals.add(point);
                    case 'g' -> rings.add(point);
                    case 'W' -> watchers.add(point);
                    case 'H' -> hunters.add(point);
                    case '+' -> tokens.add(point);
                    case '%' -> gates.add(point);
                    case '^' -> pads.add(point);
                    case '#', 'v', 'c', '=', '.' -> { }
                    default -> throw new IllegalArgumentException("Unknown tile " + c);
                }
            }
        }
        if (spawn == null || end == null || seals.isEmpty()) throw new IllegalArgumentException("Missing objective");
        for(Lock lock:locks) if(lock.cost()>seals.size())
            throw new IllegalArgumentException("Impossible seal gate "+lock.cell());
        start = spawn;
        exit = end;
    }

    public static int tile(float v) { return (int) floor(v / CELL); }
    public static float center(int i) { return CELL * (i + 0.5f); }
    public static float sq(float n) { return n * n; }

    public char at(int x, int z) {
        return x >= 0 && x < width && z >= 0 && z < depth ? cells[z][x] : '#';
    }

    public char at(float x, float z) { return at(tile(x), tile(z)); }

    void open(Lock lock) {
        int x=lock.cell.col, z=lock.cell.row;
        if(cells[z][x]!='#')return;
        cells[z][x]='.';
        revision++;
    }

    private float height(char cell) {
        return underground && cell=='#' ? 12 : top(cell);
    }

    public boolean breakGate(int x, int z) {
        if (at(x, z) != '%') return false;
        cells[z][x] = '.';
        revision++;
        return true;
    }

    public static float top(char cell) {
        return switch (cell) {
            case '#' -> WALL;
            case 'v' -> 1.05f;
            case '=' -> PLATFORM;
            case '%' -> 2.8f;
            default -> 0;
        };
    }

    public static boolean walkable(char cell) {
        return cell != '#' && cell != '%' && cell != '=' && cell != 'c' && cell != 'v' && cell != '^';
    }

    // A rounded footprint lets a runner skim corners without catching a shoulder.
    public static boolean overlaps(float x, float z, float r, int col, int row) {
        float dx = max(0, abs(x - center(col)) - CELL * 0.5f);
        float dz = max(0, abs(z - center(row)) - CELL * 0.5f);
        return dx * dx + dz * dz < r * r;
    }

    public float deck(Point cell) {return deck(cell.col,cell.row);}
    public float deck(int col,int row) {
        return terrain==null?0:terrain.topAt(col,row,center(col),center(row));
    }

    public float floorAt(float x, float z, float r) {
        return floorAt(x,z,r,Float.POSITIVE_INFINITY);
    }

    public float floorAt(float x,float z,float r,float feet) {
        if(r==0)return height(at(x,z))+(terrain==null?0:terrain.support(tile(x),tile(z),x,z,feet));
        float highest = 0;
        for (int row = tile(z - r); row <= tile(z + r); row++)
            for (int col = tile(x - r); col <= tile(x + r); col++)
                if (overlaps(x, z, r, col, row))
                    highest = max(highest,height(at(col,row))+
                            (terrain==null?0:terrain.support(col,row,x,z,r,feet)));
        return highest;
    }

    public boolean lowRoof(float x, float z, float r) {
        for (int row = tile(z - r); row <= tile(z + r); row++)
            for (int col = tile(x - r); col <= tile(x + r); col++)
                if (at(col, row) == 'c' && overlaps(x, z, r, col, row)) return true;
        return false;
    }

    /**
     * Traverse cells in the order the ray enters them (2D DDA). Test the actual
     * vertical interval in each cell. This also handles aiming over a low wall.
     * Direction is a unit vector. The returned distance is capped at limit.
     */
    public float cast(float x, float y, float z, float dx, float dy, float dz, float limit) {
        int col = tile(x), row = tile(z);
        int sx = dx > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        float stepX = abs(dx) < 1e-7f ? Float.POSITIVE_INFINITY : CELL / abs(dx);
        float stepZ = abs(dz) < 1e-7f ? Float.POSITIVE_INFINITY : CELL / abs(dz);
        float edgeX = (col + (sx > 0 ? 1 : 0)) * CELL;
        float edgeZ = (row + (sz > 0 ? 1 : 0)) * CELL;
        float tx = Float.isInfinite(stepX) ? stepX : (edgeX - x) / dx;
        float tz = Float.isInfinite(stepZ) ? stepZ : (edgeZ - z) / dz;
        float enter = 0;
        while (enter < limit) {
            float leave = min(limit, min(tx, tz));
            char c = at(col, row);
            if(terrain!=null){
                if(c=='#')return enter;
                float hit=terrain.ray(col,row,x,y,z,dx,dy,dz,enter,leave,c);
                if(hit<=leave)return hit;
            }else{
                float h = height(c);
                float here = y + enter * dy;
                if (here <= h || (c == 'c' && here >= CEILING)) return enter;
                if (dy < 0 && y + leave * dy <= h) return (h - y) / dy;
                if (c == 'c' && dy > 0 && y + leave * dy >= CEILING) return (CEILING - y) / dy;
            }
            if (col < 0 || row < 0 || col >= width || row >= depth) return enter;
            enter = leave;
            if (tx <= tz) { col += sx; tx += stepX; }
            else { row += sz; tz += stepZ; }
        }
        return limit;
    }

    public boolean visible(float x0, float y0, float z0, float x, float y, float z) {
        float dx = x - x0, dy = y - y0, dz = z - z0;
        float d = (float) sqrt(dx * dx + dy * dy + dz * dz);
        return d < .02f || cast(x0, y0, z0, dx / d, dy / d, dz / d, d) >= d - .012f;
    }
}

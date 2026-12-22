package bell.breakline;

import bell.game.Runner;
import bell.render.Palette;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/** A course is a sequence of timing gates linked by roads, catwalks and air.
 * The same oriented surfaces drive the geometry and the ground queries. */
final class Course {
    static final float HUB = 7.1f, RAIL_TIP = 3.7f;
    enum Kind { ROAD, GAP, RAIL, WALL, LIFT, LOW }
    record Point(float x, float y, float z) {}

    /** Local coordinates are along the run and to the right of the run. */
    static class Span {
        final Point a, b;
        final float length, dx, dz, angle, slope;

        Span(Point a, Point b) {
            this.a = a;
            this.b = b;
            length = (float)hypot(b.x - a.x, b.z - a.z);
            dx = (b.x - a.x) / length;
            dz = (b.z - a.z) / length;
            angle = (float)atan2(dx, -dz);
            slope = (b.y - a.y) / length;
        }

        float along(float x, float z) { return (x - a.x) * dx + (z - a.z) * dz; }
        float side(float x, float z) { return (z - a.z) * dx - (x - a.x) * dz; }
        float x(float u, float v) { return a.x + dx * u - dz * v; }
        float z(float u, float v) { return a.z + dz * u + dx * v; }
        float y(float u) { return a.y + slope * max(0, min(length, u)); }
        Point point(float u, float v, float h) { return new Point(x(u, v), h, z(u, v)); }
        float yawDegrees() { return (float)-toDegrees(angle); }
    }

    static final class Deck extends Span {
        final float width;
        final boolean bypass;

        Deck(Point a, Point b, float width, boolean bypass) {
            super(a, b);
            this.width = width;
            this.bypass = bypass;
        }

        float surface(float x, float z, float margin) {
            float u = along(x, z);
            return u >= -margin && u <= length + margin && abs(side(x, z)) <= width * .5f + margin
                    ? y(u) : Float.NEGATIVE_INFINITY;
        }
    }

    static final class Leg extends Span {
        final Kind kind;
        final int side;             // optional detour side, relative to the player
        final float entry, exit;    // obstacle interval
        final float startDistance;
        Point detourA, detourB;
        Span gate;
        float turn, reach;

        Leg(Point a, Point b, Kind kind, int side, float startDistance) {
            super(a, b);
            this.kind = kind;
            this.side = side;
            this.startDistance = startDistance;
            float half = switch (kind) {
                case RAIL, WALL -> length * .5f - 4.3f;
                case LIFT -> 5.9f;
                case LOW -> 1.45f;
                case GAP -> 2.9f;
                default -> 0;
            };
            entry = length * .5f - half;
            exit = length * .5f + half;
        }

        /** The rail has a short approach ramp at each end, including on climbs. */
        float railHeight(float u) {
            float f=max(0,min(1,(u-HUB)/(length-2*HUB)));
            float end=max(0,min(1,(min(u,length-u)-RAIL_TIP)/(HUB-RAIL_TIP)));
            return a.y+(b.y-a.y)*f+.08f+.46f*end;
        }

        /** Cant an arch into the corner so its posts leave both lines open.
         * The trigger uses the same frame as the steelwork and the lights. */
        void alignGate(Leg next) {
            turn = next == null ? 0 : (float)IEEEremainder(next.angle - angle, 2 * PI);
            boolean elbow = abs(turn) > 1.4f;
            boolean slant = !elbow && detourB == null && abs(turn) > .34f;
            float back = elbow ? 1.42f : slant ? .75f : 0;
            float tilt = elbow ? (float)toRadians(detourB==null ? 10 : 14) : slant ? min(abs(turn)*.81f,.56f) : 0;
            float yaw = angle + copySign(tilt, turn);
            Point center = point(length - back, 0, b.y);
            Point forward = new Point(center.x + (float)sin(yaw), b.y, center.z - (float)cos(yaw));
            gate = new Span(center, forward);
            reach = elbow ? .21f : detourB!=null ? .34f : 1.5f - back;
        }
    }

    /** Rounded vertical obstacles let a glancing runner keep tangential speed. */
    private record Barrier(Span axis, float from, float to, float side, float radius, float low, float high) {
        void slide(Runner p) {
            if (p.y>high || p.y+p.height()<low) return;
            float u=axis.along(p.x,p.z);
            float du=u-max(from,min(to,u)), dv=axis.side(p.x,p.z)-side;
            float limit=radius+Runner.RADIUS;
            float square=du*du+dv*dv;
            if (square>=limit*limit) return;
            float d=(float)sqrt(square);
            float along=d>1e-5f ? du/d : 0;
            float across=d>1e-5f ? dv/d : -signum(side);
            float nx=axis.dx*along-axis.dz*across, nz=axis.dz*along+axis.dx*across;
            p.x+=nx*(limit-d);
            p.z+=nz*(limit-d);
            float into=min(0,p.vx*nx+p.vz*nz);
            p.vx-=nx*into;
            p.vz-=nz*into;
        }
    }

    final int index;
    final String name, nameZh, story, storyZh;
    final Palette colors;
    final int target;
    final List<Point> hubs = new ArrayList<>();
    final List<Leg> legs = new ArrayList<>();
    final List<Deck> decks = new ArrayList<>();
    private final List<Barrier> barriers = new ArrayList<>();
    float total, width, depth;

    private Course(int index, String name, String nameZh, String story, String storyZh, int target,
                   int sky, int horizon, int sun, int mist, int water, int shade) {
        this.index = index;
        this.name = name;
        this.nameZh = nameZh;
        this.story = story;
        this.storyZh = storyZh;
        this.target = target;
        colors = new Palette(sky, horizon, sun, mist, shade, water, 0xfff4da, 0x1f3753,
                0xf5411b, 0x204b75, 0x167199, 0xffcf19, 0x92eafa, 0x929fa7);
    }

    private Course start(int x, int y, int z) {
        hubs.add(new Point(x, y, z));
        return this;
    }

    private Course road(int x, int y, int z) { return link(Kind.ROAD, x, y, z, 0); }
    private Course low(int x, int y, int z) { return link(Kind.LOW, x, y, z, 0); }
    private Course lift(int x, int y, int z) { return link(Kind.LIFT, x, y, z, 0); }
    private Course gap(int x, int y, int z, int side) { return link(Kind.GAP, x, y, z, side); }
    private Course rail(int x, int y, int z, int side) { return link(Kind.RAIL, x, y, z, side); }
    private Course wall(int x, int y, int z, int side) { return link(Kind.WALL, x, y, z, side); }

    private Course link(Kind kind, int x, int y, int z, int side) {
        Point a = hubs.get(hubs.size() - 1), b = new Point(x, y, z);
        Leg leg = new Leg(a, b, kind, side, total);
        hubs.add(b);
        legs.add(leg);
        total += leg.length;
        float width = index == 0 ? 10.4f : 9;
        switch (kind) {
            case ROAD, LOW -> {
                connect(leg, width, false, HUB, HUB);
            }
            case GAP, LIFT -> {
                decks.add(new Deck(leg.point(4.6f, 0, a.y), leg.point(leg.entry, 0, a.y), width, false));
                decks.add(new Deck(leg.point(leg.exit, 0, b.y),
                        leg.point(leg.length - 4.6f, 0, b.y), width + .8f, false));
            }
            case RAIL, WALL -> {
                // The outer dogleg is continuous. The faster route crosses open
                // water on the wall or the magnetic line between the two hubs.
                float swing = side * (kind == Kind.WALL ? 12.8f : 15.5f);
                leg.detourA = leg.point(leg.length * .31f, swing, leg.y(leg.length * .31f));
                leg.detourB = leg.point(leg.length * .69f, swing, leg.y(leg.length * .69f));
                connect(new Span(a,leg.detourA),6.8f,true,HUB,4.6f);
                connect(new Span(leg.detourA,leg.detourB),6.8f,true,4.6f,4.6f);
                connect(new Span(leg.detourB,b),6.8f,true,4.6f,HUB);
            }
        }
        return this;
    }

    private void connect(Span span,float width,boolean bypass,float radiusA,float radiusB) {
        float overlap=bypass ? 1.4f : 4.6f;
        Point begin=span.point(overlap,0,span.a.y);
        Point end=span.point(span.length-overlap,0,span.b.y);
        // At an incline, keep the deck flat until it clears each round landing.
        // Overlapping the hub with a sloped face would leave a step on one side.
        if (span.a.y!=span.b.y) {
            Point slopeStart=span.point(radiusA,0,span.a.y);
            Point slopeEnd=span.point(span.length-radiusB,0,span.b.y);
            decks.add(new Deck(begin,slopeStart,width,bypass));
            decks.add(new Deck(slopeEnd,end,width,bypass));
            begin=slopeStart;
            end=slopeEnd;
        }
        decks.add(new Deck(begin,end,width,bypass));
    }

    private void bounds() {
        for (Point point : hubs) include(point);
        for (int i = 0; i < legs.size(); i++) {
            Leg leg=legs.get(i);
            leg.alignGate(i + 1 == legs.size() ? null : legs.get(i + 1));
            for (int s=-1;s<=1;s+=2) {
                barriers.add(new Barrier(leg.gate,0,0,s*5.82f,.61f,leg.b.y,leg.b.y+5.2f));
                if (leg.kind==Kind.LOW)
                    barriers.add(new Barrier(leg,leg.entry,leg.exit,s*4.55f,.43f,leg.a.y,leg.a.y+4.1f));
            }
            if (leg.kind==Kind.WALL)
                barriers.add(new Barrier(leg,leg.entry+1.2f,leg.exit-1.2f,
                        -leg.side*2.36f,.78f,leg.a.y-3,leg.a.y+5.3f));
        }
        for (Leg leg : legs) if (leg.detourA != null) {
            include(leg.detourA);
            include(leg.detourB);
        }
    }

    void slideAlongBarriers(Runner p) {
        for(int i=0;i<barriers.size();i++) barriers.get(i).slide(p);
    }

    private void include(Point point) {
        width = max(width, point.x + 26);
        depth = max(depth, point.z + 26);
    }

    /** Pick the highest surface below the feet. An overpass can share X/Z
     * coordinates with another segment without capturing a runner beneath it. */
    float floor(float x, float z, float ceiling, float margin) {
        float top = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < hubs.size(); i++) {
            Point p = hubs.get(i);
            if (p.y <= ceiling && p.y > top && inside(p, x, z, HUB + margin)) top = p.y;
        }
        for (int i = 0; i < decks.size(); i++) {
            float h = decks.get(i).surface(x, z, margin);
            if (h <= ceiling && h > top) top = h;
        }
        for (int i = 0; i < legs.size(); i++) {
            Leg leg = legs.get(i);
            if (leg.detourA == null) continue;
            if (leg.detourA.y <= ceiling && inside(leg.detourA, x, z, 4.6f + margin))
                top = max(top, leg.detourA.y);
            if (leg.detourB.y <= ceiling && inside(leg.detourB, x, z, 4.6f + margin))
                top = max(top, leg.detourB.y);
        }
        return top;
    }

    private static boolean inside(Point p, float x, float z, float radius) {
        float dx = x - p.x, dz = z - p.z;
        return dx * dx + dz * dz <= radius * radius;
    }

    // Every point is placed by hand, X/Y/Z in metres. The final argument on
    // rail and wall segments selects which bank carries the longer dry route.
    static Course build(int index) {
        Course c = switch (index) {
            case 0 -> new Course(0, "Salt Run", "晨风栈道",
                    "Follow the gold gates. Beat the red drone for S.", "穿过金门，跑赢红色领航机可获 S 级。",
                    13, 0x2597ee, 0xfff3c4, 0xffde49, 0x9bd6ee, 0x0c65c9, 0x405697)
                    .start(68,11,209).road(68,11,185).gap(68,11,151,1)
                    .road(94,14,123).low(94,14,91).rail(68,14,67,1).road(68,11,32);
            case 1 -> new Course(1, "Switchyard", "磁轨码头",
                    "Catch a blue rail. Jump off before the bend.", "踏上蓝色磁轨，在弯道前跳离。",
                    21, 0x126dc0, 0xffeeb5, 0xffba37, 0xa3d6e6, 0x0854ba, 0x484581)
                    .start(54,17,189).road(54,12,161).rail(54,16,123,1)
                    .gap(87,16,103,-1).road(125,19,103).rail(125,19,66,-1)
                    .road(92,14,42).gap(52,14,42,1).rail(27,17,70,-1).low(27,17,110);
            case 2 -> new Course(2, "Sea Wall", "折潮堤",
                    "Run along the yellow wall or take the outer walk.", "贴着黄墙跑，也可选外围栈桥。",
                    22, 0x42b4f4, 0xffebbb, 0xff6524, 0xbadcd5, 0x1455cd, 0x37558b)
                    .start(90,12,204).wall(90,12,173,1).road(90,12,141)
                    .road(65,11,119).wall(33,11,119,-1).low(33,11,84)
                    .gap(60,11,60,-1).wall(94,11,60,1).wall(124,11,83,-1)
                    .lift(151,16,109).road(151,16,145);
            case 3 -> new Course(3, "Hammerhead", "浮吊回转",
                    "Ride the launch fans up through the cargo cranes.", "借上升气流跃过集装箱吊臂。",
                    24, 0xf48053, 0xffed9e, 0xfff066, 0xffc48c, 0x164da1, 0x514480)
                    .start(50,8,191).lift(50,14,155).road(50,15,123)
                    .low(75,15,96).lift(111,22,96).wall(137,22,70,1)
                    .road(137,18,32).gap(98,18,32,-1).lift(63,25,32)
                    .rail(34,25,62,1).road(34,16,101);
            case 4 -> new Course(4, "Over & Under", "双层列车",
                    "Race beneath the viaduct. Return on the upper deck.", "从桥下出发，沿上层高架折返。",
                    31, 0x5752b9, 0xffbf92, 0xffda41, 0xb79eca, 0x163eaa, 0x393e7e)
                    .start(90,10,224).gap(90,10,189,1).gap(90,10,155,-1)
                    .rail(90,10,119,1).lift(90,16,81).road(64,20,54)
                    .wall(26,20,54,-1).lift(26,27,90).low(26,27,127)
                    .rail(62,27,127,-1).road(104,27,127).road(143,22,127)
                    .wall(143,22,90,-1).gap(143,22,52,1);
            case 5 -> new Course(5, "Eye of the Gale", "风眼尽头",
                    "Circle the harbor and climb above the rotor line.", "绕过海港，冲上风机之巅。",
                    35, 0x1477e9, 0xffefad, 0xff7637, 0x80cbea, 0x1146c2, 0x3a477e)
                    .start(47,22,237).road(47,13,200).gap(47,13,165,-1)
                    .lift(47,20,129).wall(74,20,103,-1).rail(112,25,103,-1)
                    .low(146,25,103).gap(174,25,132,1).road(174,19,169)
                    .wall(140,19,192,-1).rail(99,19,192,-1).lift(99,26,154)
                    .lift(99,33,116).road(99,33,76).gap(99,33,38,1).road(99,27,16);
            default -> throw new IllegalArgumentException("Unknown Breakline course " + index);
        };
        c.bounds();
        return c;
    }
}

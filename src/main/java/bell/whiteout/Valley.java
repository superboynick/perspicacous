package bell.whiteout;

import bell.render.Palette;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.*;

/**
 * One continuous ski basin. Distances are in metres and angles in the course
 * descriptions are in degrees. The same oriented footprints drive scenery,
 * line of sight, vaults and collision.
 */
final class Valley {
    enum Kind { RIDGE, SHED, PINE, SPRING, LOG, SLIT, CASE, DECK, RADAR, PYLON, POST, ARCH }

    static final class Solid {
        final Kind kind;
        final float x, z, floor, bottom, top, halfX, halfZ, yaw, cos, sin;
        final boolean round;
        final int seed;

        Solid(Kind kind, float x, float z, float floor, float w, float d, float h, float yaw, int seed) {
            this.kind = kind;
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.bottom = kind==Kind.SLIT ? floor+1.36f : kind==Kind.ARCH ? floor+4.5f : Float.NEGATIVE_INFINITY;
            this.top = floor + h;
            this.halfX = w * .5f;
            this.halfZ = d * .5f;
            this.yaw = yaw;
            this.cos = (float) cos(toRadians(yaw));
            this.sin = (float) sin(toRadians(yaw));
            this.round = kind == Kind.PINE || kind == Kind.SPRING;
            this.seed = seed;
        }

        float localX(float px, float pz) { return (px - x) * cos - (pz - z) * sin; }
        float localZ(float px, float pz) { return (px - x) * sin + (pz - z) * cos; }

        float gap(float px, float pz) {
            if (round) return (float) hypot(px - x, pz - z) - halfX;
            float ax = abs(localX(px,pz)) - halfX, az = abs(localZ(px,pz)) - halfZ;
            return max(ax,az) <= 0 ? max(ax,az) : (float)hypot(max(0,ax),max(0,az));
        }

        /** First hit on a finite segment as a fraction of its length. */
        float intersect(float ox,float oy,float oz,float dx,float dy,float dz) {
            float a=0, b=1;
            if (oy > top && oy+dy > top) return 1;
            if (dy > 0) b = min(b, (top-oy)/dy);
            if (dy < 0) a = max(a, (top-oy)/dy);
            if (kind==Kind.SLIT || kind==Kind.ARCH) {
                if (oy<bottom && oy+dy<bottom) return 1;
                if (dy>0) a=max(a,(bottom-oy)/dy);
                if (dy<0) b=min(b,(bottom-oy)/dy);
            }
            if (a>b) return 1;
            if (round) {
                float vx=ox-x, vz=oz-z;
                float len=dx*dx+dz*dz, dot=vx*dx+vz*dz, offset=vx*vx+vz*vz-halfX*halfX;
                if (len<1e-8f) return offset<=0 ? a : 1;
                float h=dot*dot-len*offset;
                if (h<0) return 1;
                float r=(float)sqrt(h);
                a=max(a,(-dot-r)/len);
                b=min(b,(-dot+r)/len);
            } else {
                float lx=localX(ox,oz), lz=localZ(ox,oz);
                float vx=dx*cos-dz*sin, vz=dx*sin+dz*cos;
                if (abs(vx)<1e-7f) {
                    if (abs(lx)>halfX) return 1;
                } else {
                    float start=(-halfX-lx)/vx, end=(halfX-lx)/vx;
                    a=max(a,min(start,end));
                    b=min(b,max(start,end));
                }
                if (a>b) return 1;
                if (abs(vz)<1e-7f) {
                    if (abs(lz)>halfZ) return 1;
                } else {
                    float start=(-halfZ-lz)/vz, end=(halfZ-lz)/vz;
                    a=max(a,min(start,end));
                    b=min(b,max(start,end));
                }
            }
            return a<=b ? a : 1;
        }
    }

    record Nest(float x, float z, int type, float hover) {}
    record Cable(float x1, float z1, float x2, float z2) {}

    final int index;
    final String title, titleZh, story, storyZh;
    final int target;
    final float width, depth, startX, startZ, endX, endZ, ascent;
    final Palette palette;
    final List<Solid> solids = new ArrayList<>();
    final List<Nest> nests = new ArrayList<>();
    final List<Cable> cables = new ArrayList<>();
    final List<Solid> springs = new ArrayList<>();
    final Solid arch;

    private Valley(int index, String title, String titleZh, String story, String storyZh,
                   int target, float w,float d, float x,float z, float outX,float outZ,float ascent,
                   int sky,int horizon,int sun,int fog,int shade,int snow,int cliff,int pine) {
        this.index = index;
        this.title = title;
        this.titleZh = titleZh;
        this.story = story;
        this.storyZh = storyZh;
        this.target = target;
        width=w; depth=d; startX=x; startZ=z; endX=outX; endZ=outZ;
        this.ascent=ascent;
        arch=new Solid(Kind.ARCH,endX,endZ,ground(endX,endZ),7.95f,1.12f,5.7f,0,0);
        palette = new Palette(sky, horizon, sun, fog, shade, snow, 0xf4ede0, 0x925335, 0xfc531b,
                0x132d46, pine, 0xff6426, snow, cliff);
    }

    /** Snow drifts slope with the run. The mesh samples the same function. */
    float ground(float x,float z) {
        return 1.05f + (depth-z)*ascent/depth + (float)(.34*sin(z*.144+index)
                + .23*cos(x*.146+z*.031) + .11*sin(x*.13-z*.19));
    }

    static final float ICE_HALF_WIDTH=5.8f;
    boolean hasIce() { return index==1 || index==5; }
    float riverX(float z) { return width*.5f + 10f*(float)sin(z*.070 + index*1.8); }
    boolean ice(float x,float z) {
        return hasIce() && abs(x-riverX(z))<ICE_HALF_WIDTH;
    }

    float support(float x,float y,float z,float radius) {
        float ground=ground(x,z);
        for (Solid s : solids) {
            if (s.top > ground && y >= s.top-.05f && s.gap(x,z)<radius) ground=s.top;
        }
        return ground;
    }

    /** Returns 1 if the end is visible, otherwise the first obstructed fraction. */
    float ray(float x,float y,float z,float toX,float toY,float toZ) {
        float dx=toX-x,dy=toY-y,dz=toZ-z, t=1;
        for (Solid s : solids) {
            t=min(t,s.intersect(x,y,z,dx,dy,dz));
        }
        int steps=(int)(max(abs(dx),abs(dz))*.55f)+1;
        for (int i=1;i<=steps;i++) {
            float f=(float)i/steps;
            if (f>=t) break;
            if (ground(x+dx*f,z+dz*f)>=y+dy*f) return f;
        }
        return t;
    }

    boolean visible(float x,float y,float z,float toX,float toY,float toZ) {
        return ray(x,y,z,toX,toY,toZ)>.997f;
    }

    private void shape(Kind k,float x,float z,float w,float d,float h,float yaw) {
        Solid s=new Solid(k,x,z,ground(x,z),w,d,h,yaw,index*113+solids.size()*83+13);
        solids.add(s);
        if (k==Kind.SPRING) springs.add(s);
    }

    private void rock(float x,float z,float w,float d,float h,float yaw) {
        shape(Kind.RIDGE,x,z,w,d,h,yaw);
    }
    private void hut(float x,float z,float w,float d,float h,float yaw) {
        shape(Kind.SHED,x,z,w,d,h,yaw);
    }
    private void deck(float x,float z,float w,float d,float yaw) {
        shape(Kind.DECK,x,z,w,d,2.35f,yaw);
    }
    private void log(float x,float z,float w,float yaw) {
        shape(Kind.LOG,x,z,w,1f,.92f,yaw);
    }
    private void slit(float x,float z,float w,float yaw) {
        shape(Kind.SLIT,x,z,w,2.05f,3.92f,yaw);
        float dx=(float)cos(toRadians(yaw))*w*.48f, dz=(float)sin(toRadians(yaw))*w*.48f;
        shape(Kind.PYLON,x+dx,z-dz,.42f,.42f,4.75f,yaw);
        shape(Kind.PYLON,x-dx,z+dz,.42f,.42f,4.75f,yaw);
    }
    private void cases(float x,float z,float yaw) {
        shape(Kind.CASE,x,z,3.1f,1.5f,1.08f,yaw);
    }
    private void dish(float x,float z,float yaw) {
        shape(Kind.RADAR,x,z,6,6,4.6f,yaw);
    }
    private void spring(float x,float z) {
        shape(Kind.SPRING,x,z,1.1f,1.1f,15,0);
    }
    private void pines(float... pairs) {
        for (int i=0;i<pairs.length;i+=2)
            shape(Kind.PINE,pairs[i],pairs[i+1],.77f,.77f,12+(i%7),0);
    }
    private void tram(float x1,float z1,float x2,float z2) {
        cables.add(new Cable(x1,z1,x2,z2));
        shape(Kind.PYLON,x1,z1,1.3f,1.3f,14,0);
        shape(Kind.PYLON,x2,z2,1.3f,1.3f,14,0);
    }
    private void scout(float x,float z) { nests.add(new Nest(x,z,1,1.8f)); }
    private void ram(float x,float z) { nests.add(new Nest(x,z,2,1.45f)); }
    private void heavy(float x,float z) { nests.add(new Nest(x,z,3,2.55f)); }

    // The decorative meshes for these supports are part of their buildings.
    // Add their footprints after the course so foliage seeds stay stable.
    private void supports() {
        for (int i=solids.size()-1;i>=0;i--) {
            Solid s=solids.get(i);
            if (s.kind==Kind.RADAR) {
                solids.add(new Solid(Kind.POST,s.x,s.z,s.floor,2.86f,2.86f,10.43f,s.yaw,0));
            } else if (s.kind==Kind.SHED) {
                float a=-s.halfX*.7f, b=s.halfZ*.62f;
                solids.add(new Solid(Kind.POST,s.x+a*s.cos+b*s.sin,s.z-a*s.sin+b*s.cos,
                        s.floor,.17f,.17f,s.top-s.floor+3.6f,s.yaw,0));
            }
        }
        for (int side=-1;side<=1;side+=2)
            solids.add(new Solid(Kind.POST,endX+side*3.35f,endZ,arch.floor,.63f,.86f,5.4f,0,0));
        solids.add(arch);
    }

    static Valley map(int index) {
        Valley map=switch (index) {
            case 0 -> lift();
            case 1 -> river();
            case 2 -> relay();
            case 3 -> timber();
            case 4 -> crossing();
            case 5 -> summit();
            default -> throw new IllegalArgumentException("Unknown snow course " + index);
        };
        map.supports();
        return map;
    }

    // The two forks rejoin in sight of the extraction gate. A jump off the
    // left trunk opens a shot over the roof instead of backtracking.
    private static Valley lift() {
        Valley v=new Valley(0,"Lift Pass","缆车口","The rescue fleet has gone rogue.","救援机群失控了。",
                12,78,88,39,81,39,8,2.1f,0x0388db,0xffefc7,0xffd94d,0x99d4e9,0x15438a,
                0xf6fcff,0x355878,0x0c5955);
        v.tram(22,67,57,30);
        v.hut(26,72,11,8,4.3f,14);
        v.rock(55,69,12,16,5.4f,-22);
        v.rock(39,47,17,17,4.6f,13);
        v.rock(8,44,11,29,6.1f,-9);
        v.hut(69,46,10,21,4.5f,-12);
        v.deck(49,44,4,10,12);
        v.rock(15,23,19,10,4.5f,26);
        v.rock(62,16,16,13,7.7f,-14);
        v.hut(37,27,11,7,3.5f,-9);
        v.dish(9,11,12);
        v.log(39,69,8,-7);
        v.log(22,47,9,15);
        v.cases(53,57,15);
        v.cases(35,18,-8);
        v.spring(34,64); v.spring(28,45); v.spring(54,48); v.spring(42,34);
        v.pines(45,77,32,77,11,65,19,57,66,73,70,62,60,55,18,38,32,32,47,15,
                25,10,54,24,69,34,27,23,6,61,15,76,68,9,16,8);
        v.scout(39,61); v.scout(23,50); v.ram(24,30); v.scout(57,40); v.scout(46,19);
        return v;
    }

    // A frozen S bend. Crossing the blue channel preserves slide momentum.
    private static Valley river() {
        Valley v=new Valley(1,"Cut Bank","蓝冰河谷","Follow the ice up to the floodgate.","沿着冰面赶往水闸。",
                18,86,110,16,101,73,9,4.5f,0x198dd6,0xc6f8fc,0xffc934,0x67cbd7,0x1a499c,
                0xe6feff,0x294e72,0x077779);
        v.rock(32,99,10,17,7,16); v.hut(7,79,9,18,5.5f,16);
        v.rock(29,73,20,12,3.8f,-22); v.rock(63,95,25,10,4.8f,19);
        v.rock(76,72,16,26,8,-12); v.hut(55,66,11,12,4,-18);
        v.rock(15,50,20,15,7.5f,-16); v.deck(28,52,5,10,-15);
        v.rock(68,41,27,15,4.1f,24); v.rock(32,26,12,21,6.8f,12);
        v.hut(55,12,10,16,6,22); v.dish(9,9,14);
        v.slit(18.4f,86,10,3); v.log(40,79,9,-33); v.log(49,38,8,-10);
        v.cases(43,54,28); v.cases(71,24,-8); v.cases(14,65,50);
        v.spring(25,87); v.spring(34,62); v.spring(63,62); v.spring(48,46); v.spring(41,32);
        v.tram(30,89,63,27);
        v.pines(7,94,21,93,28,84,50,101,79,89,51,80,13,63,29,59,36,42,58,54,82,56,77,28,
                33,11,22,34,11,25,48,17,78,12,60,21,8,38,24,62);
        v.scout(16,93); v.scout(16,79); v.scout(15,69); v.ram(42,88); v.scout(63,74); v.heavy(33,54);
        v.scout(16,35); v.ram(49,27); v.scout(73,22);
        return v;
    }

    // Four spokes around a radar mound allow either direction around the dish.
    private static Valley relay() {
        Valley v=new Valley(2,"Three Peaks","三峰中继","The radar is guiding them home.","山顶雷达正在为机群引路。",
                20,108,96,54,88,55,47,2.7f,0x5846be,0xffbd89,0xff6435,0xf8b1bd,0x49327f,
                0xffefe9,0x504575,0x173f64);
        v.dish(54,35,24); v.dish(14,12,-12); v.dish(94,12,12);
        v.rock(51,64,24,9,5,15); v.rock(40,42,10,23,3.7f,-10);
        v.rock(68,44,10,26,4.7f,14); v.rock(53,17,28,11,8.5f,-4);
        v.hut(86,65,14,14,5.4f,-19); v.rock(17,63,16,23,6.5f,16);
        v.rock(89,35,20,10,6.2f,12); v.hut(19,32,15,12,4,-23);
        v.deck(42,56,8,5,-11); v.deck(74,54,7,8,14);
        v.hut(11,85,17,7,3.6f,9); v.rock(94,85,18,8,5,-14);
        v.cases(34,71,33); v.log(28,49,8,-8); v.log(80,49,7,25); v.log(54,78,9,-1);
        v.spring(45,76); v.spring(73,72); v.spring(31,51); v.spring(68,28); v.spring(58,53);
        v.tram(26,78,82,21);
        v.pines(64,86,36,84,23,77,9,49,27,60,37,18,75,18,33,35,59,31,77,44,99,60,
                83,74,77,63,100,77,18,20,9,24,49,27,72,85,88,48);
        v.scout(55,74); v.ram(30,67); v.heavy(16,47);
        // This pair shares a clear line around the corner. An ARC recovered
        // from the heavy can reach the second scout from the western approach.
        v.scout(35,24); v.scout(29,19);
        v.scout(55,26); v.ram(82,24); v.heavy(92,53); v.scout(70,66);
        return v;
    }

    // The timber camp tacks across the slope. Stacked trunks act as low vaults.
    private static Valley timber() {
        Valley v=new Valley(3,"Deadfall","落木坡","The log train left without its pilot.","伐木列车无人驾驶。",
                26,92,132,71,124,16,10,9,0x029fba,0xf0f3da,0xffed8a,0x8ecad9,0x18426c,
                0xe4f4ee,0x294756,0x145346);
        v.rock(48,119,18,14,7.5f,18); v.rock(82,97,12,25,7.5f,11);
        v.hut(58,91,18,15,4.9f,-9); v.rock(25,103,19,12,4.6f,26);
        v.deck(39,103,8,9,13); v.rock(12,77,15,23,7,11);
        v.rock(39,70,26,13,5,-21); v.hut(71,59,18,11,4.4f,14);
        v.deck(51,62,8,10,0); v.rock(20,45,19,13,6.1f,25);
        v.rock(49,36,17,19,5.8f,-8); v.hut(12,25,14,11,4,-14);
        v.rock(74,16,22,13,7,11); v.dish(46,10,12);
        v.slit(71,111,12,-4); v.log(43,92,10,37); v.log(28,85,12,2); v.log(65,76,11,-14);
        v.log(28,57,11,27); v.log(62,47,12,-32); v.log(28,31,13,15);
        v.cases(54,103,25); v.cases(21,18,10); v.cases(71,34,-50);
        v.spring(62,109); v.spring(45,88); v.spring(21,70); v.spring(58,72);
        v.spring(45,50); v.spring(37,35); v.spring(63,25);
        v.tram(72,97,23,34);
        v.pines(83,113,37,110,14,117,12,91,24,96,33,77,76,75,59,82,74,66,23,63,10,58,
                49,55,35,48,58,41,82,32,38,27,36,12,28,8,69,88,47,81,78,45,34,115);
        v.scout(70,102); v.scout(71,87); v.ram(39,90); v.heavy(19,91);
        v.scout(24,55); v.scout(33,52); v.scout(61,79);
        v.ram(80,47); v.heavy(62,32); v.ram(33,42); v.scout(24,17);
        return v;
    }

    // An outer circuit and two traversable central diagonals under the lifts.
    private static Valley crossing() {
        Valley v=new Valley(4,"Twin Lines","交错索道","Two live cables. One way off the ridge.","双缆交错，只有一个出口。",
                29,128,108,17,100,109,9,5.4f,0x152f89,0xd986ab,0xff505b,0x7d8fc3,0x232c61,
                0xdee1ff,0x363764,0x162956);
        v.tram(18,79,106,27); v.tram(27,23,107,86);
        v.hut(38,96,13,17,5,11); v.rock(14,63,18,17,7,9);
        v.rock(45,67,12,26,5,23); v.deck(33,68,8,10,22); v.hut(67,84,18,10,4.5f,-15);
        v.rock(91,73,14,30,5.8f,-24); v.rock(115,63,13,18,7.8f,17);
        v.rock(69,48,15,13,3.8f,-29); v.hut(36,38,20,10,4.3f,-18);
        v.rock(16,17,16,17,8,15); v.rock(63,16,20,14,7,-9);
        v.hut(93,32,12,19,5.1f,16); v.rock(117,33,13,17,5,-22);
        v.dish(94,96,-20);
        v.log(18,85,10,18); v.log(75,66,11,-37); v.log(31,50,8,-24);
        v.log(108,49,8,8); v.cases(61,57,-10); v.cases(83,17,14);
        v.spring(26,77); v.spring(55,70); v.spring(86,54); v.spring(52,43);
        v.spring(77,31); v.spring(29,27); v.spring(104,38);
        v.pines(9,89,36,83,51,95,76,96,102,91,119,83,105,67,77,80,28,61,52,53,
                68,36,41,26,21,44,12,33,38,12,56,28,77,13,100,18,119,16,80,45,90,47);
        v.scout(18,81); v.heavy(58,90); v.ram(110,77); v.scout(115,82);
        v.scout(73,62); v.ram(21,46); v.scout(36,16); v.heavy(59,33);
        v.scout(79,18); v.ram(109,46); v.scout(103,51); v.heavy(102,15);
        return v;
    }

    // Three chambers separated by broken walls. Both banks are viable.
    private static Valley summit() {
        Valley v=new Valley(5,"Zero Signal","极点失联","No command signal. Take back the sky.","切断最后的信号，夺回天空。",
                34,126,142,63,134,63,9,8.6f,0x1961b8,0xffae7c,0xff7b35,0xcab6de,0x17397b,
                0xfff6eb,0x364d76,0x103b5d);
        v.tram(22,109,109,29); v.tram(107,119,20,38);
        v.rock(37,127,20,16,8,22); v.rock(90,126,23,16,7,-11);
        v.hut(14,113,14,16,5,13); v.rock(64,105,27,12,4.7f,4);
        v.deck(48,109,8,9,-6); v.rock(110,97,17,22,8,-15);
        v.rock(31,89,14,22,6,9); v.hut(52,74,14,22,4.7f,-23);
        v.rock(85,80,18,18,5.1f,24); v.rock(12,65,15,24,8,9);
        v.rock(113,57,16,16,7,-14); v.deck(81,62,12,12,26);
        v.rock(39,46,24,13,5.7f,-12); v.hut(69,41,14,13,5,29);
        v.rock(99,36,12,20,5.1f,-9); v.rock(28,17,16,15,8,-25);
        v.rock(94,12,21,10,7,16);
        v.dish(63,23,-18); v.dish(16,21,30); v.dish(112,17,-20);
        v.log(63,122,12,0); v.log(28,103,11,24); v.log(87,102,12,-23);
        v.log(61,91,12,15); v.log(40,65,8,-10); v.log(100,58,12,-27);
        v.log(53,38,9,3); v.cases(30,70,-8); v.cases(86,27,-17);
        v.spring(54,117); v.spring(76,116); v.spring(23,95); v.spring(44,86);
        v.spring(72,76); v.spring(93,67); v.spring(30,53); v.spring(57,49); v.spring(80,41);
        v.pines(51,131,76,130,16,94,33,110,82,93,97,106,118,120,68,96,21,77,16,81,
                50,58,94,57,37,75,70,59,106,79,26,32,9,42,43,28,56,18,74,20,89,46,
                115,40,47,11,82,17,73,65,19,51);
        v.scout(63,116); v.ram(92,108); v.heavy(104,78); v.scout(69,92); v.scout(75,96);
        v.ram(34,112); v.heavy(17,84); v.scout(38,59); v.scout(31,62); v.ram(17,33);
        v.scout(53,32); v.heavy(89,55); v.ram(109,31); v.scout(108,40); v.heavy(74,14);
        return v;
    }
}

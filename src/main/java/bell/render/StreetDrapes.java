package bell.render;

import bell.game.Maze;
import bell.game.Stage;

import static bell.render.InkMesh.*;
import static bell.render.Palette.*;

/** Cloth prints on selected turns. Coordinates refer to wall cells, facing into the street. */
final class StreetDrapes {
    private static final int SOUTH=0, EAST=1, NORTH=2, WEST=3;
    record Wall(int col,int row,int side) {}
    private static final Wall[] GATE={
            new Wall(17,10,WEST),new Wall(24,10,WEST),new Wall(23,3,SOUTH),
            new Wall(9,10,EAST),new Wall(5,3,SOUTH),new Wall(9,0,SOUTH)};
    private static final Wall[] PINES={
            new Wall(7,12,SOUTH),new Wall(7,5,SOUTH),new Wall(0,5,EAST),new Wall(4,2,SOUTH),
            new Wall(8,1,WEST),new Wall(19,5,NORTH),new Wall(25,11,WEST),new Wall(24,21,NORTH),
            new Wall(16,14,EAST)};
    private static final Wall[] ECLIPSE={
            new Wall(8,20,EAST),new Wall(2,25,NORTH),new Wall(5,3,SOUTH),new Wall(18,8,WEST),
            new Wall(26,5,WEST),new Wall(35,14,NORTH),new Wall(35,25,NORTH),
            new Wall(28,15,SOUTH)};

    static Wall[] layout(Stage stage,Maze maze) {
        // Workshop courses can share a palette. Reject other sizes before reading any tiles.
        Wall[] walls=switch(stage) {
            case THRESHOLD -> maze.width==27 && maze.depth==21?GATE:null;
            case SNOW -> maze.width==29 && maze.depth==24?PINES:null;
            case ECLIPSE -> maze.width==39 && maze.depth==32?ECLIPSE:null;
            default -> null;
        };
        if(walls==null)return null;
        Maze plan=stage.maze();
        for(int z=0;z<maze.depth;z++)for(int x=0;x<maze.width;x++){
            char tile=maze.at(x,z), original=plan.at(x,z);
            if(tile!=original && !(original=='%' && tile=='.' && maze.revision>0))return null;
        }
        return walls;
    }

    static boolean contains(Wall[] walls,int x,int z,int side) {
        for(Wall w:walls)if(w.col==x && w.row==z && w.side==side)return true;
        return false;
    }

    static void draw(InkMesh m,float h,boolean west) {
        m.push();m.translate(0,h-.698f,.18f);
        m.mat(WOOD);
        m.box(0,0,.012f,west?2.95f:3.11f,.113f,.115f,INK);
        m.mat(CLOTH);
        m.glow(.23f);
        if(west) peaks(m); else sunset(m);
        m.glow(0);m.mat(PLAIN);m.pop();
    }

    // The 24-bit scene depth buffer can separate the print layers at street distances.
    // Keep them close enough that a runner brushing past sees a single piece of cloth.
    private static void layer(InkMesh m) { m.translate(0,0,.005f); }

    // Two pointed hems and a ridge split along the seam.
    private static void peaks(InkMesh m) {
        for(int s=-1;s<=1;s+=2) {
            m.push();m.scale(s,1,1);
            m.quad(.055f,0,0,1.23f,0,0,1.23f,-2.84f,0,.055f,-2.5f,0,INK);
            layer(m);
            m.quad(.1f,-.05f,0,1.172f,-.05f,0,1.172f,-2.76f,0,.1f,-2.45f,0,0x384eac);
            layer(m);
            m.tri(1.172f,-2.76f,0,1.03f,-.05f,0,1.172f,-.05f,0,0x222e74);
            layer(m);
            m.quad(.1f,-2.25f,0,1.172f,-2.56f,0,1.172f,-2.67f,0,.1f,-2.36f,0,0x97a5e3);
            m.pop();
        }
        m.translate(0,0,.015f);
        m.quad(-1.17f,-1.91f,0,-.38f,-.51f,0,-.1f,-.95f,0,-.1f,-1.91f,0,PAPER);
        m.quad(.1f,-1.91f,0,.1f,-1.27f,0,.53f,-.82f,0,1.17f,-1.91f,0,PAPER);
        layer(m);
        m.tri(-.38f,-.51f,0,-.1f,-.95f,0,-.1f,-1.91f,0,0x93a8db);
        m.tri(-.91f,-1.91f,0,-.42f,-1.24f,0,-.66f,-1.91f,0,0x384eac);
        m.tri(.53f,-.82f,0,1.17f,-1.91f,0,.68f,-1.91f,0,0x93a8db);
        m.tri(.1f,-1.91f,0,.44f,-1.49f,0,.32f,-1.91f,0,0x384eac);
    }

    // A low sun reflected in the water above a single pointed hem.
    private static void sunset(InkMesh m) {
        for(int s=-1;s<=1;s+=2){
            m.push();m.scale(s,1,1);
            m.quad(0,0,0,1.36f,0,0,1.36f,-1.85f,0,0,-2.59f,0,INK);
            layer(m);
            m.quad(0,-.05f,0,1.3f,-.05f,0,1.3f,-1.81f,0,0,-2.51f,0,0xdf6637);
            layer(m);
            m.tri(1.3f,-1.81f,0,1.1f,-.05f,0,1.3f,-.05f,0,0x9d3930);
            m.quad(0,-.35f,0,.29f,-.42f,0,.53f,-.6f,0,0,-1.02f,0,PAPER);
            m.quad(0,-1.02f,0,.53f,-.6f,0,.66f,-.81f,0,.7f,-1.02f,0,PAPER);
            layer(m);
            m.quad(0,-1.06f,0,1.3f,-1.06f,0,1.3f,-1.81f,0,0,-2.51f,0,0x692735);
            layer(m);
            m.quad(0,-1.17f,0,1.3f,-1.17f,0,1.3f,-1.26f,0,0,-1.34f,0,0xf88b48);
            m.tri(0,-1.45f,0,.64f,-1.45f,0,0,-1.65f,0,PAPER);
            m.quad(0,-2.22f,0,1.3f,-1.53f,0,1.3f,-1.67f,0,0,-2.36f,0,0xf88b48);
            m.pop();
        }
    }
}

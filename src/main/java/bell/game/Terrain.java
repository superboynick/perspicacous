package bell.game;

import static bell.game.Maze.*;
import static java.lang.Math.*;

/**
 * A second grid describes the walkable surfaces of the prison. X is a high
 * landing, B is a suspended bridge. Each ramp occupies two cells, the
 * lowercase half followed by the uppercase half in the direction of rise.
 */
public final class Terrain {
    public static final float DECK=3.4f, UNDER=DECK-.32f, RISE=DECK/2;
    public static final float STEP_UP=.22f;
    private final String[] heights;

    Terrain(String[] rows,String[] heights) {
        if(rows.length!=heights.length)throw new IllegalArgumentException("Height grid depth");
        this.heights=heights;
        for(int z=0;z<rows.length;z++) {
            if(rows[z].length()!=heights[z].length())throw new IllegalArgumentException("Height row "+z);
            for(int x=0;x<rows[z].length();x++) {
                char h=heights[z].charAt(x);
                if("#.XBnsweNSWE".indexOf(h)<0 || (rows[z].charAt(x)=='#')!=(h=='#'))
                    throw new IllegalArgumentException("Invalid elevation at "+x+","+z);
                if(h=='B' && rows[z].charAt(x)!='.')
                    throw new IllegalArgumentException("Keep both sides of the bridge clear");
            }
        }
    }

    public char at(int col,int row) {
        if(row<0 || row>=heights.length || col<0 || col>=heights[row].length())return '#';
        return heights[row].charAt(col);
    }
    public static boolean ramp(char h) {return "nsweNSWE".indexOf(h)>=0;}
    public boolean bridge(int col,int row){return at(col,row)=='B';}

    /** Height at a point in a particular cell, including the shared edges. */
    public float topAt(int col,int row,float x,float z) {
        char h=at(col,row);
        if(h=='X'||h=='B')return DECK;
        if(h=='.'||h=='#')return 0;
        float along=switch(h) {
            case 'n','N' -> row+1-z/CELL;
            case 's','S' -> z/CELL-row;
            case 'e','E' -> x/CELL-col;
            default -> col+1-x/CELL;
        };
        return RISE*(max(0,min(1,along))+(h<'a'?1:0));
    }

    float support(int col,int row,float x,float z,float feet) {
        if(bridge(col,row) && feet<DECK-.003f)return 0;
        return topAt(col,row,x,z);
    }

    /** The upper end of the circular footprint meets a ramp first. */
    float support(int col,int row,float x,float z,float radius,float feet) {
        switch(at(col,row)) {
            case 'n','N' -> z-=radius;
            case 's','S' -> z+=radius;
            case 'e','E' -> x+=radius;
            case 'w','W' -> x-=radius;
        }
        return support(col,row,x,z,feet);
    }

    float roof(float x,float z,float radius,float feet) {
        if(feet>=DECK-.003f)return Float.POSITIVE_INFINITY;
        for(int row=tile(z-radius);row<=tile(z+radius);row++)
            for(int col=tile(x-radius);col<=tile(x+radius);col++)
                if(bridge(col,row) && overlaps(x,z,radius,col,row))return UNDER;
        return Float.POSITIVE_INFINITY;
    }

    /** Intersect a DDA cell against the ramp plane or either face of a bridge.
     * Compare signed vertical clearance at entry and exit. Both the ray and
     * each surface are linear inside this cell, so no marching is necessary. */
    float ray(int col,int row,float x,float y,float z,float dx,float dy,float dz,
              float begin,float end,char cell) {
        float from=y+dy*begin,to=y+dy*end;
        if(bridge(col,row)) {
            if(from>=UNDER && from<=DECK)return begin;
            if(from<UNDER && to>=UNDER)return (UNDER-y)/dy;
            if(from>DECK && to<=DECK)return (DECK-y)/dy;
            if(from<=0)return begin;
            if(to<=0)return -y/dy;
            return Float.POSITIVE_INFINITY;
        }
        float first=topAt(col,row,x+dx*begin,z+dz*begin);
        float last=topAt(col,row,x+dx*end,z+dz*end);
        float low=from-first-top(cell),high=to-last-top(cell);
        if(low<=0)return begin;
        if(high<=0)return begin+(end-begin)*low/(low-high);
        if(cell=='c'){
            float clearance=CEILING+first-from,atEnd=CEILING+last-to;
            if(clearance<=0)return begin;
            if(atEnd<=0)return begin+(end-begin)*clearance/(clearance-atEnd);
        }
        return Float.POSITIVE_INFINITY;
    }
}

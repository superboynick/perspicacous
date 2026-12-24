package bell.game;

import java.util.Objects;

/**
 * One physical item per spawn. A hand-off moves this instance, including its
 * remaining rounds. IDs are local to a run and deterministic after a restart.
 */
public final class Weapon {
    public enum Kind { PISTOL, KNIFE }
    public enum Place { GROUND, GUARD, HAND, THROWN, FALLING }
    public static final int CAPACITY=6;
    public final Kind kind;
    public final int id;
    private Place place;
    private Shade guard;
    private int ammo;
    public float x,y,z,vx,vy,vz,age;
    public float facing,spin;
    public int landedAt=-100;
    int pickupAt;
    float gravity;

    Weapon(int id,Kind kind,float x,float y,float z,Shade guard) {
        this.id=id;
        this.kind=Objects.requireNonNull(kind);
        ammo=kind==Kind.PISTOL?CAPACITY:0;
        this.x=x; this.y=y; this.z=z;
        place=guard==null?Place.GROUND:Place.GUARD;
        this.guard=guard;
    }

    public int ammo(){return ammo;}
    void refill(int rounds){if(pistol())ammo=rounds;}
    public Place place(){return place;}
    public boolean pistol(){return kind==Kind.PISTOL;}
    public boolean available(){return place==Place.GROUND || place==Place.FALLING;}
    public boolean carriedBy(Shade actor){return place==Place.GUARD && guard==actor;}

    boolean fire() {
        if(!pistol() || ammo==0 || place!=Place.HAND && place!=Place.GUARD)return false;
        ammo--;
        return true;
    }

    void move(Place to){
        if(to==Place.GUARD)throw new IllegalArgumentException("No new guard during an attempt");
        if(to==Place.HAND && !available() || to==Place.THROWN && place!=Place.HAND)
            throw new IllegalStateException("Illegal item transfer "+place+" -> "+to);
        place=to;
        guard=null;
        age=0;
    }

    void rotate(float dt){
        float speed=place==Place.THROWN?(pistol()?810:1190):(pistol()?387:545);
        spin=(spin+dt*speed)%360;
    }

    void launch(Place to,float x,float y,float z,float vx,float vy,float vz,float gravity,int pickupAt) {
        // A bounce changes velocity, but cannot rotate the item instantly.
        if(place!=Place.THROWN && place!=Place.FALLING){
            int sign=to==Place.THROWN?-1:1;
            if(vx!=0 || vz!=0)facing=(float)Math.atan2(sign*vx,sign*vz);
            spin=0;
        }
        move(to);
        this.x=x;this.y=y;this.z=z;
        this.vx=vx;this.vy=vy;this.vz=vz;
        this.gravity=gravity;
        this.pickupAt=pickupAt;
    }
}

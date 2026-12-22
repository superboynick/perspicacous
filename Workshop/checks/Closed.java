package bell.workshop;
import java.nio.file.*;
import java.util.*;
import bell.game.*;

public class Closed {
    static void must(boolean value, String hint) { if (!value) throw new AssertionError(hint); }
    public static String edit(int slot, int seed) {
        // The exact public mutation recipe in Verification/checks/Mutations.java
        String tiles = "####.....%cvg+^=SHW";
        Draft d = new Draft(MazeMaker.create(slot, seed));
        Random rnd = new Random(40142L + seed * 1039 + slot);
        for (int i=0; i<12; i++) {
            int x = rnd.nextInt(d.width()-2)+1, z = rnd.nextInt(d.height()-2)+1;
            char tile = tiles.charAt(rnd.nextInt(tiles.length()));
            if (d.at(x,z)=='#' && tile!='.') continue;
            d.paint(x,z,tile);
        }
        return d.source();
    }
    // Union-find scan directly on the text map; no walkability helper from the game.
    static class Reach {
        final int stride;
        final int[] parent;
        final String s, solids;
        int root(int p) {
            int r = p;
            while (parent[r]!=r) r = parent[r];
            while (p!=r) { int n = parent[p]; parent[p] = r; p=n; }
            return r;
        }
        boolean blocks(int i) { return solids.indexOf(s.charAt(i))>=0; }
        boolean reached(int p) { return !blocks(p) && root(p)==root(s.indexOf('@')); }
        Reach(String s, String solids) {
            this.s=s;
            this.solids=solids+"\n";
            stride=s.indexOf('\n')+1;
            parent=new int[s.length()];
            for (int i=0;i<s.length();i++) {
                parent[i]=i;
                if (blocks(i)) continue;
                if (!blocks(i-1)) parent[i]=root(i-1);
                if (!blocks(i-stride)) parent[root(i)]=root(i-stride);
            }
        }
        List<Integer> missing() {
            List<Integer> misses = new ArrayList<>();
            for (int i=0;i<s.length();i++) if ("SE".indexOf(s.charAt(i))>=0 && !reached(i)) misses.add(i);
            return misses;
        }
        String pos(int i) { return s.charAt(i)+"("+i%stride+","+i/stride+")"; }
        String pos(List<Integer> list) { return list.stream().map(this::pos).toList().toString(); }
        void check(boolean broken) {
            List<Integer> m = missing();
            RoutePlan plan = RoutePlan.solve(s,broken);
            List<Integer> actual = plan.missing().stream().map(p->p.row()*stride+p.col()).sorted().toList();
            must(m.equals(actual) && (plan.steps()<0)==!m.isEmpty(),"Mismatch "+actual+" "+m+"\n"+s);
        }
    }
    static final String BLOCK = "#=vc^";
    static List<Integer> editsToReopen(String s, String block) {
        Reach reach = new Reach(s,block);
        List<Integer> repairs = new ArrayList<>();
        for (int i=0; i<s.length();i++) {
            if (i<reach.stride || i>=s.length()-reach.stride || i%reach.stride==0 || i%reach.stride>=reach.stride-2) continue;
            if (block.indexOf(s.charAt(i))<0) continue;
            if (new Reach(carve(s,i),block).missing().isEmpty()) repairs.add(i);
        }
        return repairs;
    }
    static String carve(String s, int i) {return s.substring(0,i)+"."+s.substring(i+1);}
    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectory(Path.of(args[0]));
        int closed = 0,left = 0,totalRepairs=0;
        StringBuilder table=new StringBuilder("slot,seed,col,row,previous,before_walk,after_walk,after_planks,ticks,damage\n");
        for(int slot=0;slot<6;slot++) for(int seed=0;seed<1024;seed++) {
            String s=edit(slot,seed);
            Reach intact = new Reach(s,BLOCK+"%");
            Reach open = new Reach(s,BLOCK);
            intact.check(false); open.check(true);
            if (!intact.missing().isEmpty()) left++;
            if (open.missing().isEmpty()) continue;
            String key=(slot+1)+"-"+seed;

            List<Integer> repairs=editsToReopen(s,BLOCK);
            System.out.println(key+" missing "+open.pos(open.missing())+" with planks broken. Only # blocked: "+open.pos(new Reach(s,"#").missing())+". One-cell alternatives "+open.pos(repairs));
            must(open.missing().size()==1,"Expected one missing seal");
            for(int i:repairs) {
                int col=i%open.stride,row=i/open.stride;
                Draft repaired=new Draft(s);
                must(repaired.paint(col,row,'.'),"Failed to erase "+open.pos(i));
                String next=repaired.source();
                must(next.equals(carve(s,i)) && repaired.undo() && repaired.source().equals(s) && repaired.redo() && repaired.source().equals(next),"Undo and redo "+open.pos(i));
                Reach withGates=new Reach(next,BLOCK+"%"), withoutGates=new Reach(next,BLOCK);
                withGates.check(false); withoutGates.check(true);
                AutoRoute automatic=AutoRoute.tryPlan(slot,next);
                must(automatic!=null,"Missing automatic replay "+open.pos(i));
                var tape=MapReplay.fromGuide(slot,next,automatic);
                must(tape!=null,"Invalid automatic replay "+open.pos(i));
                Run simulation=tape.seek(tape.ticks());
                must(simulation.state==Run.State.CLEARED && simulation.open() && simulation.ticks==tape.ticks(),"Guide could not finish "+open.pos(i));
                table.append(slot+1).append(',').append(seed).append(',').append(col).append(',').append(row).append(',').append(s.charAt(i)).append(",-1,")
                    .append(RoutePlan.solve(next,false).steps()).append(',').append(RoutePlan.solve(next,true).steps()).append(',').append(tape.ticks()).append(',').append(simulation.hitsTaken).append('\n');
                totalRepairs++;
            }
            must(AutoRoute.tryPlan(slot,s)==null,"Automatic route found?");
            Files.writeString(dir.resolve(key+".maze"),s,StandardOpenOption.CREATE_NEW);
            closed++;
        }
        System.out.println("6144 layouts, closed before breaking "+left+" and after "+closed);
        must(closed==4&&left==17&&totalRepairs==14,"Unexpected baseline");
        Files.writeString(dir.resolve("alternatives.csv"),table,StandardOpenOption.CREATE_NEW);
        System.out.println("All "+totalRepairs+" single-cell variants can replay to the finish.");
    }
}

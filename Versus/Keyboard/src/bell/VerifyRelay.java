package bell;

import bell.game.Run;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Portable entry point for the no-window checks. Uses the packaged game
 * resources on its classpath, and only writes into the supplied work folder. */
public final class VerifyRelay {
    private static void require(boolean ok,String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void extract(Path target) throws IOException {
        Files.createDirectory(target);
        for (String group:List.of("Rookie","Push")) {
            Files.createDirectories(target.resolve(group).resolve("Input"));
            for(int world=1;world<=3;world++) for(int level=1;level<=6;level++) {
                String id=world+"-"+level;
                for (String item:List.of(id+".ctape","Input/"+id+".tsv")) {
                    String resource="/versus/Relay/"+group+"/"+item;
                    try (var source=VerifyRelay.class.getResourceAsStream(resource)) {
                        if (source==null) throw new IOException("Missing "+resource+" in the VERSUS app");
                        Files.copy(source,target.resolve(group).resolve(item));
                    }
                }
            }
        }
    }

    private static void compare(Path expected,Path actual) throws IOException {
        List<String> a=Files.readAllLines(expected), b=Files.readAllLines(actual);
        require(a.size()==b.size(),"Row count changed in "+actual);
        for(int i=0;i<a.size();i++) if (!a.get(i).equals(b.get(i))) {
            throw new AssertionError(actual+" changed on row "+(i+1)+System.lineSeparator()
                    +"Expected "+a.get(i)+System.lineSeparator()+"Measured "+b.get(i));
        }
    }

    private static List<String[]> rows(Path file,String separator) throws IOException {
        List<String[]> out=new ArrayList<>();
        List<String> lines=Files.readAllLines(file);
        for (int i=1;i<lines.size();i++) out.add(lines.get(i).split(separator,-1));
        return out;
    }

    private static int value(String[] row,int index) {return Integer.parseInt(row[index]);}

    private static List<String> measure(Path reports) throws IOException {
        List<String> log=new ArrayList<>();
        List<String[]> bell=rows(reports.resolve("Bell.csv"),",");
        int quick=0;
        for(String[] r:bell) {
            require(value(r,3)==1 && value(r,4)==1 && value(r,5)==0,"Bell opening");
            if (value(r,6)==23) quick++;
            else require(value(r,6)==51,"Bell pickup timing");
        }
        require(bell.size()==882 && quick==714,"Last Bell count");
        log.add("LAST BELL   882/882 pairs took one seal without damage. "+quick+" at #23, "+
                (bell.size()-quick)+" at #51.");

        List<String[]> snow=rows(reports.resolve("Snow.csv"),",");
        int centre=0,good=0;
        for(String[] r:snow) {
            boolean correct=value(r,6)==2 && value(r,7)==2 && value(r,8)==2 && value(r,9)==2
                    && value(r,10)==0 && value(r,11)==41;
            if (correct) good++;
            if (value(r,3)>=260 && value(r,3)<=340) {
                require(correct,"Whiteout opening");
                centre++;
            }
        }
        require(snow.size()==5103 && centre==2835 && good==4405,"Whiteout count");
        log.add("WHITEOUT    "+centre+"/"+centre+" pairs in the 260-340 ms sample, "+good+"/"+snow.size()
                +" across all turns. Two hits and catches, no damage.");

        double[] rookie=new double[7];
        for(String[] r:rows(reports.resolve("Times.tsv"),"\t"))
            if (r[0].equals("Rookie") && r[1].startsWith("3-")) rookie[r[1].charAt(2)-'0']=value(r,2)/(double)Run.HZ;
        List<String[]> port=rows(reports.resolve("Port.csv"),",");
        Map<String,Double> timing=new HashMap<>();
        int release100=0;
        for(int j=0;j<port.size();j++) {
            String[] r=port.get(j);
            int course=value(r,0),gap=value(r,3);
            double time=Double.parseDouble(r[9]);
            require(value(r,4)==1+j%2 && value(r,6)==0 && value(r,7)==value(r,5)-1
                    && r[8].equals("CLEARED"),"Breakline lane "+j);
            if(gap==0 || gap==100) require(time<rookie[course],"Rookie time "+course);
            if(gap==0) {
                String key=course+"/"+r[1]+"/"+r[2];
                Double earlier=timing.putIfAbsent(key,time);
                if (earlier!=null) require(time==earlier,"Lane interference "+key);
            } else if(gap==100) release100++;
        }
        require(port.size()==2688 && timing.size()==336 && release100==336,"Breakline count");
        log.add("BREAKLINE   "+port.size()/2+" paired races, "+port.size()+" finishes, zero falls. Both held and"+
                " 100 ms release beat Rookie in all "+release100+" settings.");
        List<String[]> practice=rows(reports.resolve("Drills.tsv"),"\t");
        int total=0,selected=0,carried=0;
        for(String[] r:practice) {
            require(value(r,7)==value(r,8),"Practice duration");
            total+=value(r,9);
            if (r[10].equals("*")) selected++;
            if (r[11].equals("Y")) carried++;
        }
        log.add("PRACTICE    "+practice.size()+" segments, "+total+" paired races, "+selected+
                " lesson segments, "+carried+" jump holds. Both lanes matched every finish tick.");
        return log;
    }

    public static void main(String[] args) throws Exception {
        Path folder=Path.of(args[0]), work=Path.of(args[1]);
        Path relay=work.resolve("Relay"), results=work.resolve("Results");
        Path recordings=work.resolve("Recordings"), study=work.resolve("Study");
        extract(relay);
        TwinKeysChecks.main(new String[0]);
        ReplayKeys.main(new String[]{relay.toString(),"--full",recordings.toString()});
        WatchReview.main(new String[]{folder.resolve("Scenes.tsv").toString(),study.toString()});
        DrillKeys.main(new String[]{relay.toString(),study.resolve("Drills.tsv").toString()});
        FirstTurns.main(new String[]{results.toString()});
        for (String file:List.of("Times.tsv","Splits.tsv","Highlights.tsv","Actions.tsv","Drills.tsv")) {
            Path source=(file.equals("Times.tsv")||file.equals("Splits.tsv"))?recordings:study;
            Files.copy(source.resolve(file),results.resolve(file));
        }
        List<String> log=measure(results);
        for (String file:List.of("Bell.csv","Snow.csv","Port.csv","Times.tsv","Splits.tsv","Highlights.tsv","Actions.tsv","Drills.tsv"))
            compare(folder.resolve("Reference").resolve(file),results.resolve(file));
        log.add("All eight reports match the reference rows.");
        Files.write(work.resolve("Summary.txt"),log);
        log.forEach(System.out::println);
    }
}

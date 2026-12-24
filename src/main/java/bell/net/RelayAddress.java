package bell.net;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/** The owner profile stays on the host. An invite only grants one vacant seat. */
public final class RelayAddress {
    final List<URI> endpoints;
    final byte[] fingerprint;
    private final String address, key;
    public final String room;

    private RelayAddress(String text, boolean local) {
        if (text==null || text.length()>768) throw new IllegalArgumentException();
        String[] f=text.strip().split(" +");
        if(f.length!=4 || !f[0].equals("CUT1") || !f[2].matches("[A-Za-z0-9_-]{43}"))
            throw new IllegalArgumentException();
        fingerprint=Base64.getUrlDecoder().decode(f[2]);
        String[] hosts=f[1].split(",",-1);
        if(hosts.length>5)throw new IllegalArgumentException();
        endpoints=Arrays.stream(hosts).map(s->{
            if(!s.matches("[a-zA-Z0-9.\\[\\]:-]+"))throw new IllegalArgumentException();
            URI u=URI.create("wss://"+s+"/cutline/v1");
            if(u.getHost()==null || u.getPort()<1 || u.getPort()>65535)throw new IllegalArgumentException();
            return u;
        }).toList();
        address="CUT1 "+f[1]+" "+f[2]+" ";
        if(local && f[3].matches("NEW-[A-Za-z0-9_-]{32}")){
            key=f[3].substring(4);
            room="";
        }else{
            key="";
            room=RoomCode.format(f[3]);
        }
    }

    public static RelayAddress invite(String text){return new RelayAddress(text,false);}
    public static RelayAddress local(Path file){
        try{
            if(Files.isRegularFile(file) && Files.size(file)<=768)
                return new RelayAddress(Files.readString(file),true);
        }catch(Exception ignored){ }
        return null;
    }
    public static RelayAddress local(){
        String file=System.getProperty("cutline.relay");
        if(file!=null)return local(Path.of(file));
        RelayAddress a=local(Path.of(System.getProperty("user.home"),".cutline-relay"));
        return a==null?local(Path.of("cutline-relay.txt")):a;
    }
    public boolean host(){return !key.isEmpty();}
    public String share(String id){return address+RoomCode.pretty(id);}
    public String hello(String id,int course){
        if(!id.isEmpty())return "HELLO port1 JOIN "+RoomCode.format(id);
        if(!host() || course<0 || course>5)throw new IllegalArgumentException();
        return "HELLO port1 NEW "+key+" "+course;
    }
}

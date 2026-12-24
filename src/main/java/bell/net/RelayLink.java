package bell.net;

import javax.net.ssl.*;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.cert.*;
import java.time.Duration;
import java.util.concurrent.*;

/** A dedicated daemon pumps one bounded link. No blocking calls on the game thread. */
public final class RelayLink implements AutoCloseable {
    private static final long BASE=System.nanoTime();
    public static long now(){return (System.nanoTime()-BASE)/1000000L+1000;}
    public record Message(String line,long at){}
    private final ArrayBlockingQueue<Message> input=new ArrayBlockingQueue<>(160);
    private final ArrayBlockingQueue<String> output=new ArrayBlockingQueue<>(48);
    private volatile boolean closed, stopping;
    private volatile WebSocket live;
    private final CompletableFuture<WebSocket> winner=new CompletableFuture<>();
    private volatile long sent;

    public RelayLink(RelayAddress addr,String hello){
        Thread t=new Thread(()->run(addr,hello),"Breakline-WSS");
        t.setDaemon(true);
        t.start();
    }

    public long helloTime(){return sent;}
    public Message poll(){return input.poll();}
    public boolean closed(){return closed;}
    public void send(String line){
        if(closed || stopping)return;
        // A stalled uplink needs the newest pose, not a replay of the lost
        // seconds. Control frames, including the finish acknowledgement, stay ordered.
        if(output.size()>3 && line.startsWith("S "))output.removeIf(s->s.startsWith("S "));
        if(!output.offer(line))abort();
    }
    public void abort(){
        closed=true;
        winner.cancel(false);
        WebSocket s=live;
        if(s!=null)s.abort();
    }
    @Override public void close(){
        stopping=true;
        if(live==null || !output.offer("QUIT"))abort();
    }

    private static SSLContext tls(byte[] expected)throws Exception{
        SSLContext context=SSLContext.getInstance("TLS");
        // Only this relay is trusted, for this connection. JSSE still verifies the
        // endpoint name against the server certificate's subject alternative names.
        context.init(null,new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] chain,String type)throws CertificateException{
                throw new CertificateException();
            }
            public void checkServerTrusted(X509Certificate[] chain,String type)throws CertificateException{
                if(chain==null || chain.length!=1)throw new CertificateException();
                try{
                    X509Certificate leaf=chain[0];
                    leaf.checkValidity();
                    byte[] presented=MessageDigest.getInstance("SHA-256").digest(leaf.getEncoded());
                    if(!MessageDigest.isEqual(expected,presented))throw new CertificateException();
                    leaf.verify(leaf.getPublicKey());
                }catch(java.security.GeneralSecurityException e){throw new CertificateException(e);}
            }
        }},null);
        return context;
    }

    private void run(RelayAddress a,String hello){
        try{
            HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                    .sslContext(tls(a.fingerprint)).proxy(HttpClient.Builder.NO_PROXY).build();
            // Race LAN, IPv6 and private-network paths. Only the first authenticated
            // socket sends the greeting, so a dual-stack machine gets just one seat.
            java.util.concurrent.atomic.AtomicInteger remaining=new java.util.concurrent.atomic.AtomicInteger(a.endpoints.size());
            for(URI uri:a.endpoints){
                if(winner.isDone())break;
                try{
                    http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(3))
                        .buildAsync(uri,new Receiver()).whenComplete((s,e)->{
                            if(s!=null && !winner.complete(s))s.abort();
                            if(remaining.decrementAndGet()==0)winner.completeExceptionally(new ConnectException());
                        });
                }catch(RuntimeException invalidRoute){
                    if(remaining.decrementAndGet()==0)winner.completeExceptionally(invalidRoute);
                }
            }
            live=winner.orTimeout(5,TimeUnit.SECONDS).join();
            if(closed || stopping)return;
            sent=now();
            live.sendText(hello,true).get(2,TimeUnit.SECONDS);
            live.request(1);
            while(!closed){
                String line=output.poll(200,TimeUnit.MILLISECONDS);
                if(line==null)continue;
                live.sendText(line,true).get(2,TimeUnit.SECONDS);
                if(line.equals("QUIT")){
                    live.sendClose(WebSocket.NORMAL_CLOSURE,"").get(1,TimeUnit.SECONDS);
                    break;
                }
            }
        }catch(Exception ignored){
            // Surface a localized error through the room controller, never log a URL or token.
        }finally{abort();}
    }

    private final class Receiver implements WebSocket.Listener {
        private final StringBuilder frame=new StringBuilder();
        @Override public void onOpen(WebSocket s){ }
        @Override public CompletionStage<?> onText(WebSocket s,CharSequence chars,boolean last){
            if(live!=s){s.abort();return null;}
            if(frame.length()+chars.length()>384){abort();return null;}
            frame.append(chars);
            if(last){
                if(!input.offer(new Message(frame.toString(),now())))abort();
                frame.setLength(0);
            }
            s.request(1);
            return null;
        }
        @Override public CompletionStage<?> onBinary(WebSocket s,ByteBuffer b,boolean last){
            if(live==s)abort();
            return null;
        }
        @Override public void onError(WebSocket s,Throwable t){if(live==s)closed=true;}
        @Override public CompletionStage<?> onClose(WebSocket s,int code,String reason){
            if(live==s)closed=true;
            return null;
        }
    }
}

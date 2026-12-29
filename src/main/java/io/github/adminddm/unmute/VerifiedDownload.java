package io.github.adminddm.unmute;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.LongConsumer;

final class VerifiedDownload {
    record Asset(URI uri,long bytes,String sha256,List<URI> mirrors) {
        Asset(URI uri,long bytes,String sha256){this(uri,bytes,sha256,List.of());}
        Asset { mirrors=List.copyOf(mirrors); }
    }
    static String digest(Path path)throws IOException {
        MessageDigest hash;
        try{hash=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        try(InputStream in=Files.newInputStream(path)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)hash.update(b,0,n);}
        return HexFormat.of().formatHex(hash.digest());
    }
    static boolean matches(Path file,Asset a)throws IOException {
        return Files.isRegularFile(file)&&Files.size(file)==a.bytes&&digest(file).equals(a.sha256);
    }
    static void fetch(Asset a,Path file,LongConsumer progress)throws IOException,InterruptedException {
        if(matches(file,a)){progress.accept(a.bytes);return;}
        if(a.bytes<=0)throw new IOException("Invalid asset size");
        Path part=file.resolveSibling(file.getFileName()+".part");
        Files.createDirectories(file.getParent());
        if(Files.exists(part)&&Files.size(part)>=a.bytes){
            if(matches(part,a)){move(part,file);progress.accept(a.bytes);return;}
            Files.delete(part);
        }
        List<URI> sources=new ArrayList<>();sources.add(a.uri);sources.addAll(a.mirrors);
        IOException failure=null;
        for(URI source:sources){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            long offset=Files.exists(part)?Files.size(part):0;
            progress.accept(offset);
            try {
                transfer(a,source,part,offset,progress);
                long size=Files.size(part);
                if(size!=a.bytes)throw new EOFException("Incomplete download; progress saved");
                // No partial data is ever installed before all bytes pass the pinned hash.
                if(!matches(part,a)){Files.deleteIfExists(part);if(offset==0)throw new IOException("Download checksum mismatch");
                    // A previous partial may be damaged. One clean retry from the same source.
                    progress.accept(0);transfer(a,source,part,0,progress);
                    if(Files.size(part)!=a.bytes)throw new EOFException("Incomplete download; progress saved");
                    if(!matches(part,a)){Files.deleteIfExists(part);throw new IOException("Download checksum mismatch");}
                }
                move(part,file);progress.accept(a.bytes);return;
            }catch(IOException e){
                if(Files.exists(part)&&Files.size(part)>a.bytes)Files.delete(part);
                if(failure==null)failure=e;else failure.addSuppressed(e);
            }
        }
        throw failure==null?new IOException("No download source"):failure;
    }
    private static void transfer(Asset a,URI uri,Path part,long offset,LongConsumer progress)throws IOException,InterruptedException {
        for(int hop=0;;hop++){
            if(hop>5)throw new IOException("Too many download redirects");
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            boolean loopback="http".equals(uri.getScheme())&&"127.0.0.1".equals(uri.getHost());
            if(!"https".equals(uri.getScheme())&&!loopback)throw new IOException("Unsafe download protocol");
            HttpURLConnection connection=(HttpURLConnection)uri.toURL().openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent","Unmute/0.1.0-alpha.8");
            connection.setRequestProperty("Accept-Encoding","identity");
            if(offset>0)connection.setRequestProperty("Range","bytes="+offset+"-");
            try{
                int status=connection.getResponseCode();
                if(status==301||status==302||status==303||status==307||status==308){
                    String location=connection.getHeaderField("Location");
                    if(location==null)throw new IOException("Invalid download redirect");
                    URI next=uri.resolve(location);
                    if("https".equals(uri.getScheme())&&!"https".equals(next.getScheme()))throw new IOException("Unsafe download redirect");
                    uri=next;continue;
                }
                if(status!=200&&status!=206)throw new IOException("HTTP "+status+" downloading "+uri.getHost());
                long start=0;
                if(status==206){
                    String expected="bytes "+offset+"-"+(a.bytes-1)+"/"+a.bytes;
                    if(!expected.equals(connection.getHeaderField("Content-Range")))throw new IOException("Unexpected download range");
                    start=offset;
                }
                long declared=connection.getContentLengthLong();
                if(declared!=-1&&declared!=a.bytes-start)throw new IOException("Unexpected download size");
                // A server which ignores Range sends 200: restart instead of appending to partial data.
                long total=start;
                try(InputStream in=new BufferedInputStream(connection.getInputStream());OutputStream out=Files.newOutputStream(part,StandardOpenOption.CREATE,StandardOpenOption.WRITE,start==0?StandardOpenOption.TRUNCATE_EXISTING:StandardOpenOption.APPEND)){
                    progress.accept(total);
                    byte[] b=new byte[65536];int n;
                    while((n=in.read(b))!=-1){
                        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                        if(n>a.bytes-total)throw new IOException("Download exceeds expected size");
                        out.write(b,0,n);total+=n;progress.accept(total);
                    }
                }
                return;
            }finally{connection.disconnect();}
        }
    }
    static void move(Path from,Path to)throws IOException {
        try{Files.move(from,to,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(from,to,StandardCopyOption.REPLACE_EXISTING);}
    }
}

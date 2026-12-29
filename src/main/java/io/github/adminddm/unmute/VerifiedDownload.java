package io.github.adminddm.unmute;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.function.LongConsumer;

final class VerifiedDownload {
    record Asset(URI uri,long bytes,String sha256) {}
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
        Path part=file.resolveSibling(file.getFileName()+".part");
        Files.createDirectories(file.getParent());Files.deleteIfExists(part);
        try {
            URI uri=a.uri;
            for(int hop=0;;hop++){
                if(hop>5)throw new IOException("Too many download redirects");
                boolean loopback="http".equals(uri.getScheme())&&"127.0.0.1".equals(uri.getHost());
                if(!"https".equals(uri.getScheme())&&!loopback)throw new IOException("Unsafe download protocol");
                HttpURLConnection connection=(HttpURLConnection)uri.toURL().openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(30000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("User-Agent","Unmute/0.1.0-alpha.2");
                try{
                    int status=connection.getResponseCode();
                    if(status==301||status==302||status==303||status==307||status==308){
                        String location=connection.getHeaderField("Location");
                        if(location==null)throw new IOException("Invalid download redirect");
                        URI next=uri.resolve(location);
                        if("https".equals(uri.getScheme())&&!"https".equals(next.getScheme()))throw new IOException("Unsafe download redirect");
                        uri=next;
                        continue;
                    }
                    if(status!=200)throw new IOException("HTTP "+status+" downloading "+uri.getHost());
                    long declared=connection.getContentLengthLong();
                    if(declared!=-1&&declared!=a.bytes)throw new IOException("Unexpected download size");
                    try(InputStream in=connection.getInputStream();OutputStream out=Files.newOutputStream(part,StandardOpenOption.CREATE_NEW)){
                        byte[] b=new byte[65536];int n;long total=0;
                        while((n=in.read(b))!=-1){
                            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                            total+=n;if(total>a.bytes)throw new IOException("Download exceeds expected size");
                            out.write(b,0,n);progress.accept(total);
                        }
                    }
                    break;
                }finally{connection.disconnect();}
            }
            if(!matches(part,a))throw new IOException("Download checksum or size mismatch");
            move(part,file);
        }finally{Files.deleteIfExists(part);}
    }
    static void move(Path from,Path to)throws IOException {
        try{Files.move(from,to,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(from,to,StandardCopyOption.REPLACE_EXISTING);}
    }
}

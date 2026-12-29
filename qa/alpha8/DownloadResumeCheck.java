package io.github.adminddm.unmute;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import com.sun.net.httpserver.*;
public final class DownloadResumeCheck {
 static final byte[] DATA=new byte[262144]; static final int CUT=65536;
 static {new Random(82).nextBytes(DATA);}
 static final AtomicInteger requests=new AtomicInteger(); static final List<String> ranges=Collections.synchronizedList(new ArrayList<>());
 static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void respond(HttpExchange e,String mode)throws IOException{
  requests.incrementAndGet();String r=e.getRequestHeaders().getFirst("Range");ranges.add(r==null?"none":r);
  try{
   if(mode.equals("error")){e.sendResponseHeaders(503,-1);return;}
   int start=r==null||mode.equals("ignore")?0:Integer.parseInt(r.substring(6,r.length()-1));
   int status=start>0?206:200;
   if(status==206)e.getResponseHeaders().set("Content-Range","bytes "+(mode.equals("badrange")?start+1:start)+"-"+(DATA.length-1)+"/"+DATA.length);
   e.sendResponseHeaders(status,DATA.length-start);
   int len=mode.equals("drop")?Math.min(CUT,DATA.length-start):DATA.length-start;
   e.getResponseBody().write(DATA,start,len);
  }finally {e.close();}
 }
 public static void main(String[] args)throws Exception{
  HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  for(String m:List.of("ok","error","ignore","badrange","drop"))server.createContext("/"+m,e->respond(e,m));server.start();
  URI base=URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/");Path root=Files.createTempDirectory("unmute-resume-");
  try{
   String hash=sha(DATA);Path dest=root.resolve("pack.zip"),part=root.resolve("pack.zip.part");
   var good=new VerifiedDownload.Asset(base.resolve("ok"),DATA.length,hash);
   VerifiedDownload.fetch(good,dest,n->{});require(VerifiedDownload.matches(dest,good),"fresh");System.out.println("PASS fresh download");
   Files.delete(dest);Files.write(part,Arrays.copyOf(DATA,CUT));ranges.clear();VerifiedDownload.fetch(good,dest,n->{});require(ranges.equals(List.of("bytes="+CUT+"-"))&&VerifiedDownload.matches(dest,good),"partial resume");System.out.println("PASS resume existing partial via HTTP 206");
   Files.delete(dest);try{VerifiedDownload.fetch(new VerifiedDownload.Asset(base.resolve("drop"),DATA.length,hash),dest,n->{});throw new AssertionError("accepted drop");}catch(IOException expected){}require(Files.size(part)==CUT&&!Files.exists(dest),"retain partial after failure");ranges.clear();VerifiedDownload.fetch(good,dest,n->{});require(ranges.equals(List.of("bytes="+CUT+"-")),"interrupted retry did not resume");System.out.println("PASS interrupted transfer retains bytes and resumes");
   Files.delete(dest);Files.write(part,Arrays.copyOf(DATA,CUT));ranges.clear();try{VerifiedDownload.fetch(new VerifiedDownload.Asset(base.resolve("badrange"),DATA.length,hash),dest,n->{});throw new AssertionError("accepted invalid range");}catch(IOException expected){}require(Files.size(part)==CUT,"bad range lost partial");System.out.println("PASS invalid Content-Range rejected");
   ranges.clear();VerifiedDownload.fetch(new VerifiedDownload.Asset(base.resolve("ignore"),DATA.length,hash),dest,n->{});require(VerifiedDownload.matches(dest,good)&&ranges.equals(List.of("bytes="+CUT+"-")),"ignored range did not restart");System.out.println("PASS HTTP 200 on resume replaces partial safely");
   Files.delete(dest);Files.write(part,Arrays.copyOf(DATA,CUT));ranges.clear();VerifiedDownload.fetch(new VerifiedDownload.Asset(base.resolve("error"),DATA.length,hash,List.of(base.resolve("ok"))),dest,n->{});require(ranges.equals(List.of("bytes="+CUT+"-","bytes="+CUT+"-"))&&VerifiedDownload.matches(dest,good),"mirror fallback");System.out.println("PASS mirror error falls back while preserving progress");
   Files.delete(dest);byte[] wrong=Arrays.copyOf(DATA,CUT);wrong[2]^=1;Files.write(part,wrong);ranges.clear();VerifiedDownload.fetch(good,dest,n->{});require(ranges.equals(List.of("bytes="+CUT+"-","none"))&&VerifiedDownload.matches(dest,good),"corrupt partial");System.out.println("PASS corrupt partial rejected and clean retry");
   Files.delete(dest);try{VerifiedDownload.fetch(new VerifiedDownload.Asset(base.resolve("ok"),DATA.length,"0".repeat(64)),dest,n->{});throw new AssertionError("accepted bad hash");}catch(IOException expected){}require(!Files.exists(part)&&!Files.exists(dest),"bad hash persisted");System.out.println("PASS incorrect SHA-256 never installed");
   Files.write(part,DATA);int count=requests.get();VerifiedDownload.fetch(good,dest,n->{});require(requests.get()==count&&VerifiedDownload.matches(dest,good)&&!Files.exists(part),"full partial");System.out.println("PASS complete verified partial recovered without network");
   VerifiedDownload.fetch(good,dest,n->{});require(requests.get()==count,"offline cached archive");System.out.println("PASS verified cached archive reused without network");
  }finally{server.stop(0);try(var stream=Files.walk(root)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}

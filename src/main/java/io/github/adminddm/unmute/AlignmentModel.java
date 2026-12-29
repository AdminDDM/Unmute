package io.github.adminddm.unmute;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;

/**
 * Adds one existing graph tensor (/Ceil_output_0, token durations) as an output
 * of the pinned Dialogs-RU v1 ONNX model. No weights or nodes are changed.
 * The derived file is temporary; the original verified voice pack is unchanged.
 */
final class AlignmentModel {
 private static final long ORIGINAL_SIZE=142492902L,GRAPH_SIZE=142492875L;
 private static final String ORIGINAL_SHA="42bac3a32fa4bd9fa5444b5b0fa96682b8a1dd0f04ec2bdab6ab11b074fa7922";
 private static final String PATCHED_SHA="153c9ba58be16bcafbdf09acb4977c8bc8fec658e2287837ad11be2e83976ead";
 // Protobuf GraphProto.output (#12), ValueInfoProto<float[1,1,tokens]>.
 private static final byte[] EXTRA=HexFormat.of().parseHex("622a0a0e2f4365696c5f6f75747075745f3012180a16080112120a0208010a0208010a081206746f6b656e73");
 static Path derive(Path original)throws IOException{
  if(Files.size(original)!=ORIGINAL_SIZE||!digest(original).equals(ORIGINAL_SHA))
   throw new IOException("Unexpected Dialogs-RU v1 ONNX model");
  Path temp=Files.createTempFile(original.getParent().getParent(),"dialogs-alignment-",".onnx");
  try(InputStream in=new BufferedInputStream(Files.newInputStream(original));OutputStream out=new BufferedOutputStream(Files.newOutputStream(temp))){
   byte[] header=in.readNBytes(19);
   if(header.length!=19||header[18]!=0x3a||readVar(in)!=GRAPH_SIZE)throw new IOException("Unexpected graph header");
   out.write(header);writeVar(out,GRAPH_SIZE+EXTRA.length);
   long left=GRAPH_SIZE;byte[] b=new byte[1<<16];
   while(left>0){int n=in.read(b,0,(int)Math.min(left,b.length));if(n<0)throw new EOFException("Incomplete ONNX graph");out.write(b,0,n);left-=n;}
   out.write(EXTRA);in.transferTo(out);
  }catch(IOException e){Files.deleteIfExists(temp);throw e;}
  if(Files.size(temp)!=ORIGINAL_SIZE+EXTRA.length||!digest(temp).equals(PATCHED_SHA)){Files.deleteIfExists(temp);throw new IOException("Unexpected derived alignment model");}
  return temp;
 }
 static void dispose(Path temp){try{Files.deleteIfExists(temp);}catch(IOException e){temp.toFile().deleteOnExit();}}
 private static long readVar(InputStream in)throws IOException{long n=0;for(int s=0;s<64;s+=7){int b=in.read();if(b<0)throw new EOFException();n|=(long)(b&127)<<s;if((b&128)==0)return n;}throw new IOException("Invalid protobuf varint");}
 private static void writeVar(OutputStream out,long n)throws IOException{while(n>=128){out.write((int)n&127|128);n>>>=7;}out.write((int)n);}
 private static String digest(Path p)throws IOException{
  MessageDigest hash;try{hash=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
  try(InputStream in=Files.newInputStream(p)){byte[] b=new byte[1<<16];int n;while((n=in.read(b))!=-1)hash.update(b,0,n);}return HexFormat.of().formatHex(hash.digest());
 }
}

package io.github.adminddm.unmute;
public final class ModelButtonCheck {
 public static void main(String[] args) {
  int normal=ModelButton.tint(true,false,1),hover=ModelButton.tint(true,true,1),disabled=ModelButton.tint(false,false,1);
  if(normal!=0xffff8f8f||hover!=0xffffa5a5||disabled!=0xffaaaaaa)throw new AssertionError("Wrong palette");
  if((ModelButton.tint(true,false,.5f)>>>24)!=128||ModelButton.tint(true,false,0)>>>24!=0)throw new AssertionError("Alpha");
  if((normal&255)>=(hover&255)||((normal>>16)&255)!=(hover>>16&255))throw new AssertionError("Hover");
  System.out.println("PASS tinted sprite states, opacity and hover contrast");
 }
}

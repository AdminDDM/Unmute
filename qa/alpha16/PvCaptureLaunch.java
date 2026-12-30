import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class PvCaptureLaunch{
 public static void main(String[] args)throws Exception{
  ClassLoader loader=new Knot(EnvType.CLIENT).init(args);
  Class<?> test=Class.forName("io.github.adminddm.unmute.PvCaptureCheck",true,loader);
  test.getMethod("run").invoke(null);
 }
}

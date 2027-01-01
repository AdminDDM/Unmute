import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
public final class SvcRouteLaunch{
 public static void main(String[] args)throws Exception{
  ClassLoader loader=new Knot(EnvType.CLIENT).init(args);
  Class.forName("io.github.adminddm.unmute.SvcRouteCheck",true,loader).getMethod("run").invoke(null);
 }
}

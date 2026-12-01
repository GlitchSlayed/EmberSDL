import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipFile;
import net.neoforged.neoforgespi.locating.*;
import dev.sdlbackport.bootstrap.CompanionLocator;
class CompanionSmoke {
 public static void main(String[] args) {
  AtomicInteger count=new AtomicInteger();
  var pipeline=(IDiscoveryPipeline)Proxy.newProxyInstance(CompanionSmoke.class.getClassLoader(),new Class[]{IDiscoveryPipeline.class},(proxy,method,arguments)->{
   if(!method.getName().equals("addPath"))throw new AssertionError(method);
   Path path=(Path)arguments[0];
   try(var jar=new ZipFile(path.toFile())) {
    String metadata=new String(jar.getInputStream(jar.getEntry("META-INF/neoforge.mods.toml")).readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
    if(!metadata.contains("authors=\"GlitchSlayed\"")||!metadata.contains("modId=\"sdlbackport\""))throw new AssertionError(metadata);
    if(jar.getEntry("dev/sdlbackport/SdlBackport.class")==null)throw new AssertionError("Missing mod entrypoint");
    if(jar.getEntry("dev/sdlbackport/bootstrap/SdlBootstrap.class")!=null)throw new AssertionError("Bootstrap leaked into game layer");
   }
   count.incrementAndGet();return Optional.empty();
  });
  new CompanionLocator().findCandidates(null,pipeline);
  if(count.get()!=1)throw new AssertionError();
  System.out.println("PASS companion extraction, discovery registration, authorship and layer separation");
 }
}

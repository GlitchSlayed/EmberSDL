"""In-memory API doubles for control-flow tests. Never used by Gradle or shipped.
These test behavior of our adapters, not binary compatibility with external APIs.
"""
from pathlib import Path
import shutil
import subprocess


def source(root, name, declaration):
    package, _, simple = name.rpartition('.')
    path = root / (name.replace('.', '/') + '.java')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text((f'package {package};\n' if package else '') + declaration + '\n')
    return path


def lwjgl(root):
    source(root, 'org.lwjgl.system.CallbackI', 'public interface CallbackI { default long address(){ return 42; } }')
    source(root, 'org.lwjgl.system.MemoryUtil', '''public class MemoryUtil {
        public static long memAddress(java.nio.ByteBuffer b) { return 1L; }
    }''')
    source(root, 'org.lwjgl.system.JNI', '''public class JNI {
        public static int[] values = new int[3];
        public static int calls, owners;
        public static void invokeV(int opt, int value, long fn) {
            if (fn == 2) { values[opt] = value; calls++; }
        }
        public static void invokeV(int value, long fn) {}
        public static int invokeI(long fn) { return 1; }
        public static int invokeI(int field, long fn) { return field == 1 ? -1 : 1; }
        public static void invokePPV(long w, int kind, long ptr, long fn) { owners++; }
        public static int invokePI(long ptr, int count, long fn) { return -1; }
        public static int invokePI(long ptr, long fn) { return 0; }
    }''')
    glfw = ['''public class GLFW {
        public static class Library {
            public long getFunctionAddress(String name) {
                if (name.equals("glfwSDLSetPresentation")) return 2;
                return 1;
            }
        }
        public static int interval = 99, events;
        public static String glfwGetVersionString() { return "SDL3 backport fixture"; }
        public static Library getLibrary() { return new Library(); }
        public static void glfwSwapInterval(int value) { interval = value; }
        public static void glfwPollEvents() { events++; }
    ''']
    for stem, arguments in [('Key', 'int k,int scan,int act,int mods'), ('CursorPos','double x,double y'),
                            ('MouseButton','int b,int act,int mods'), ('Scroll','double x,double y')]:
        name = 'GLFW' + stem + 'Callback'
        source(root, 'org.lwjgl.glfw.' + name + 'I',
               f'public interface {name}I extends org.lwjgl.system.CallbackI {{ void invoke(long w,{arguments}); }}')
        source(root, 'org.lwjgl.glfw.' + name, f'''public class {name} implements {name}I {{
            public void invoke(long w,{arguments}) {{}}
            public static {name} create({name}I cb) {{ return new {name}(); }}
        }}''')
        glfw.append(f'public static {name} glfwSet{stem}Callback(long w, {name}I cb) {{ return null; }}')
    source(root, 'org.lwjgl.glfw.GLFW', '\n'.join(glfw) + '}')


def mixin(root):
    prefix = 'org.spongepowered.asm.mixin.'
    for name, annotation in {
        'Mixin':'String[] targets(); boolean remap();',
        'Pseudo':'',
        'injection.At':'String value(); String target(); boolean remap();',
        'injection.Redirect':'String[] method(); At at(); int require();'
    }.items():
        source(root, prefix + name, 'public @interface ' + name.split('.')[-1] + ' { ' + annotation + ' }')
    source(root, 'org.objectweb.asm.tree.ClassNode', 'public class ClassNode {}')
    source(root, prefix + 'extensibility.IMixinInfo', 'public interface IMixinInfo {}')
    source(root, prefix + 'extensibility.IMixinConfigPlugin', '''import java.util.*;
        import org.objectweb.asm.tree.ClassNode;
        public interface IMixinConfigPlugin {
            void onLoad(String p); boolean shouldApplyMixin(String t,String m);
            String getRefMapperConfig(); void acceptTargets(Set<String> a,Set<String>b); List<String> getMixins();
            void preApply(String s,ClassNode n,String c,IMixinInfo i);
            void postApply(String s,ClassNode n,String c,IMixinInfo i);
        }''')


def fabric(root):
    source(root, 'net.fabricmc.api.EnvType', 'public enum EnvType { CLIENT, SERVER }')
    source(root, 'net.fabricmc.api.ClientModInitializer', 'public interface ClientModInitializer { void onInitializeClient(); }')
    source(root, 'net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint',
           'public interface PreLaunchEntrypoint { void onPreLaunch(); }')
    source(root, 'net.fabricmc.loader.api.FabricLoader', '''import net.fabricmc.api.EnvType;
        public class FabricLoader {
            public static EnvType dist = EnvType.SERVER;
            public static FabricLoader getInstance(){return new FabricLoader();}
            public EnvType getEnvironmentType(){return dist;}
            public java.nio.file.Path getConfigDir(){return java.nio.file.Paths.get("config");}
            public boolean isModLoaded(String id){return Boolean.getBoolean(id);}
        }''')
    return '''
        net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint boot = new dev.sdlbackport.fabric.EmberPreLaunch();
        boot.onPreLaunch(); check(System.getProperty(KEY)==null);
        net.fabricmc.loader.api.FabricLoader.dist=net.fabricmc.api.EnvType.CLIENT;
        boot.onPreLaunch(); check(System.getProperty(KEY)!=null);
        new dev.sdlbackport.fabric.PortClient().onInitializeClient();
    '''


def old_forge(root):
    package = 'cpw.mods.modlauncher.api.'
    source(root, package + 'IEnvironment', '''import java.nio.file.Path;
        import java.util.Optional;
        import java.util.function.Supplier;
        public interface IEnvironment {
            class Key<T> {}
            class Keys {
                public static final Supplier<Key<String>> LAUNCHTARGET = Key::new;
                public static final Supplier<Key<Path>> GAMEDIR = Key::new;
            }
            <T> Optional<T> getProperty(Key<T> key);
        }''')
    source(root, package + 'ITransformer', 'public interface ITransformer<T> {}')
    source(root, package + 'ITransformationService', '''import java.util.*;
        public interface ITransformationService {
            interface OptionResult {}
            String name(); void onLoad(IEnvironment env,Set<String> names);
            void argumentValues(OptionResult opts); void initialize(IEnvironment env);
            void beginScanning(IEnvironment env); List<ITransformer> transformers();
        }''')
    return '''
        for (final String target : new String[]{"fmlserver", "fmldata", "fmlclient"}) {
            cpw.mods.modlauncher.api.ITransformationService service =
                ServiceLoader.load(cpw.mods.modlauncher.api.ITransformationService.class).iterator().next();
            cpw.mods.modlauncher.api.IEnvironment env = new cpw.mods.modlauncher.api.IEnvironment(){
                int count;
                @SuppressWarnings("unchecked") public <T> Optional<T> getProperty(Key<T> key) {
                    return Optional.of((T)(count++ == 0 ? target : Paths.get("")));
                }
            };
            service.onLoad(env, Collections.emptySet());
            check(System.getProperty(KEY)==null);
            service.argumentValues(null);
            check((System.getProperty(KEY)!=null)==target.equals("fmlclient"));
            service.initialize(env);
            service.beginScanning(env);
            check(service.transformers().isEmpty());
        }
    '''


def fml(root, neo):
    prefix = 'net.neoforged.' if neo else 'net.minecraftforge.'
    source(root, prefix + 'fml.loading.FMLPaths', '''public enum FMLPaths {
        CONFIGDIR; public java.nio.file.Path get() { return java.nio.file.Paths.get("config"); }
    }''')
    source(root, prefix + 'api.distmarker.Dist','public enum Dist { CLIENT, DEDICATED_SERVER }')
    source(root, prefix + 'fml.common.Mod', 'import ' + prefix + '''api.distmarker.Dist;
        public @interface Mod { String value(); Dist[] dist() default {}; }''')
    source(root, prefix + 'fml.loading.FMLLoader', 'import ' + prefix + '''api.distmarker.Dist;
        public final class FMLLoader {
            public static Dist dist = Dist.DEDICATED_SERVER;
            public static String[] args = new String[0];
            public static FMLLoader getCurrent(){return new FMLLoader();}
            public static FMLLoader getLoadingModList(){return new FMLLoader();}
            public Object getModFileById(String name){return Boolean.getBoolean(name) ? name : null;}
            public Dist getDist(){return dist;}
            public FMLLoader getProgramArgs(){return this;}
            public String[] getArguments(){return args;}
        }''')
    if not neo:
        source(root, prefix + 'forgespi.locating.IModLocator', '''public interface IModLocator {
            String name(); void initArguments(java.util.Map<String, ?> args);
            java.util.stream.Stream<java.nio.file.Path> scanCandidates();
        }''')
        source(root, prefix + 'fml.loading.moddiscovery.AbstractJarFileModLocator',
               'public abstract class AbstractJarFileModLocator implements net.minecraftforge.forgespi.locating.IModLocator {}')
        return '''
            net.minecraftforge.forgespi.locating.IModLocator loc =
                ServiceLoader.load(net.minecraftforge.forgespi.locating.IModLocator.class).iterator().next();
            loc.initArguments(Collections.singletonMap("launchTarget","forgeserver"));
            check(System.getProperty(KEY)==null && !loc.scanCandidates().findAny().isPresent());
            loc.initArguments(Collections.singletonMap("launchTarget","forgeclient"));
            check(System.getProperty(KEY)!=null);
            check(Files.size(loc.scanCandidates().findFirst().get())==7);
            new dev.sdlbackport.SdlBackport();
        '''
    p = prefix + 'neoforgespi.'
    source(root, p + 'earlywindow.GraphicsBootstrapper',
           'public interface GraphicsBootstrapper {String name(); void bootstrap(String[] args);}')
    source(root, p + 'ILaunchContext', 'public interface ILaunchContext {}')
    source(root, p + 'locating.IModFileCandidateLocator', '''public interface IModFileCandidateLocator {
        void findCandidates(net.neoforged.neoforgespi.ILaunchContext c, IDiscoveryPipeline p);
    }''')
    source(root, p + 'locating.ModFileDiscoveryAttributes', 'public enum ModFileDiscoveryAttributes { DEFAULT }')
    source(root, p + 'locating.IncompatibleFileReporting', 'public enum IncompatibleFileReporting { ERROR }')
    source(root, p + 'locating.IDiscoveryPipeline', '''public interface IDiscoveryPipeline {
        void addPath(java.nio.file.Path p, ModFileDiscoveryAttributes a, IncompatibleFileReporting r);
    }''')
    return '''
        net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper boot =
            ServiceLoader.load(net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper.class).iterator().next();
        boot.bootstrap(new String[0]); check(System.getProperty(KEY)==null);
        net.neoforged.fml.loading.FMLLoader.dist=net.neoforged.api.distmarker.Dist.CLIENT;
        boot.bootstrap(new String[]{"--output","data"}); check(System.getProperty(KEY)==null);
        boot.bootstrap(new String[]{"--launchTarget=forgeclientdata"}); check(System.getProperty(KEY)==null);
        boot.bootstrap(new String[0]); check(System.getProperty(KEY)!=null);
        final Path[] found = new Path[1];
        ServiceLoader.load(net.neoforged.neoforgespi.locating.IModFileCandidateLocator.class)
            .iterator().next().findCandidates(null, (candidate,attributes,reporting) -> found[0]=candidate);
        check(Files.size(found[0])==7);
        new dev.sdlbackport.SdlBackport();
    '''


def check(root, temp, targets, compile_java, payloads, java):
    for target in targets.values():
        if target.kind == 'full':
            continue
        work = temp / target.name
        fixtures = work / 'doubles'
        output = work / 'classes'
        output.mkdir(parents=True)
        lwjgl(fixtures)
        shared = root / 'common/src/main/java'
        sources = list(shared.rglob('*.java'))
        entry = root / ('ports/' + target.entry)
        sources.extend((entry / 'java').rglob('*.java'))
        if target.kind == 'service':
            sources = [p for p in sources if p.name not in ('BatchedInput.java', 'InputCompatibility.java')]
            exercise = old_forge(fixtures)
        else:
            mixin(fixtures)
            sources.extend((root / 'common/src/mixin/java').rglob('*.java'))
            sources.extend((root / 'ports/client/java').rglob('*.java'))
            if target.loader == 'fabric':
                sources.extend(p for p in (root / 'loaders/fabric/src/main/java').rglob('*.java')
                               if p.name in ('EmberPreLaunch.java', 'LoaderCompat.java'))
                exercise = fabric(fixtures)
            else:
                exercise = fml(fixtures, target.loader == 'neoforge')
            exercise += '''
                BatchedInput.key(123L,(w,k,scan,act,mods)->{});
                check(JNI.owners==1);
                BatchedInput.key(123L,null);
                System.setProperty("ixeris","true");
                EmberMixinPlugin policy = new EmberMixinPlugin();
                policy.onLoad("dev.sdlbackport.mixin");
                check(!policy.shouldApplyMixin("t","m.EventPollMixin"));
                check(!policy.shouldApplyMixin("t","m.InputBatchMixin"));
                System.setProperty("emberSDL.batchInput","true");
                BatchedInput.poll(); check(GLFW.events==1);
                BatchedInput.key(124L,(w,k,scan,act,mods)->{}); check(JNI.owners==1);
            '''
        source(fixtures, 'Probe', '''import java.nio.file.*;
            import java.util.*;
            import org.lwjgl.system.JNI;
            import org.lwjgl.glfw.GLFW;
            import dev.sdlbackport.*;
            public class Probe {
                static final String KEY="org.lwjgl.glfw.libname";
                static void check(boolean b){if(!b) throw new AssertionError();}
                public static void main(String[] args) throws Exception {
                    System.clearProperty(KEY);
                    Files.createDirectories(Paths.get("config"));
                    Path file=Paths.get("config","ember-sdl.properties");
                    Files.write(file, Arrays.asList("swapMode=immediate","queueWaitMs=8","presentationStats=true"));
            ''' + exercise + '''
                    check(JNI.calls==3 && Arrays.equals(JNI.values,new int[]{2,8,1}));
                    check(GLFW.interval==99);
                    check(EmberSettings.presentationStatus().contains("fallback"));
                    EmberSettings.initialize(Paths.get("config"), ()->false);
                    check(EmberSettings.save() && GLFW.interval==0);
                    System.out.println("PASS loader-policy doubles: " + args[0]);
                }
            }''')
        compile_java(output, [*sources, *fixtures.rglob('*.java')], target.java)
        verify_in_memory(root, output, entry, target)
        payloads(output)
        services = entry / 'resources/META-INF/services'
        if services.exists():
            shutil.copytree(services, output / 'META-INF/services')
        if target.nested:
            companion = output / 'META-INF/sdlbackport/companion.jar'
            companion.parent.mkdir(parents=True)
            companion.write_bytes(b'fixture')
        subprocess.run([java, f'-Djava.io.tmpdir={work}', '-cp', str(output), 'Probe', target.name],
                       cwd=work, check=True)


def verify_in_memory(root, output, entry, target):
    """Check the packaging validator against adapter bytecode; not a Gradle build."""
    import importlib.util
    import io
    import zipfile
    spec = importlib.util.spec_from_file_location('verifier', root / 'tools/verify-artifacts.py')
    verifier = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(verifier)
    outer, game = {}, {}
    for file in (output / 'dev/sdlbackport').rglob('*.class'):
        if file.name.endswith('Probe.class'):
            continue
        name = file.relative_to(output).as_posix()
        destination = outer if name.startswith(verifier.BOOT) else game
        destination[name] = file.read_bytes()
    for file in (entry / 'resources').rglob('*'):
        if not file.is_file():
            continue
        name = file.relative_to(entry / 'resources').as_posix()
        if name.startswith(verifier.SERVICE):
            outer[name] = file.read_bytes()
        else:
            data = file.read_text()
            for field, value in [('minecraft', target.minecraft), ('loader_version', target.loader_version),
                                 ('java_release', str(target.java)), ('mod_version', 'fixture')]:
                data = data.replace('${' + field + '}', value)
            game[name] = data.encode()
    if target.kind != 'service':
        src = root / 'ports/client/resources/ember-sdl.mixins.json'
        level = {8: 'JAVA_8', 17: 'JAVA_17', 25: 'JAVA_21'}[target.java]
        game[src.name] = src.read_text().replace('${mixin_level}', level).encode()
        icon = 'assets/sdlbackport/textures/gui/logo.png'
        game[icon] = (root / 'common/src/main/resources' / icon).read_bytes()

    def packed(files):
        buffer = io.BytesIO()
        with zipfile.ZipFile(buffer, 'w') as jar:
            for name, data in files.items():
                jar.writestr(name, data)
        buffer.seek(0)
        return buffer

    manifest = 'META-INF/MANIFEST.MF'
    outer[manifest] = ('EmberSDL-Target: ' + target.name).encode()
    if target.nested:
        if target.loader == 'forge':
            game[manifest] = b'MixinConfigs: ember-sdl.mixins.json'
        outer[verifier.COMPANION] = packed(game).getvalue()
    else:
        outer.update(game)
    verifier.verify(target, packed(outer))
    del outer[verifier.BOOT + 'NativeBootstrap.class']
    try:
        verifier.verify(target, packed(outer))
    except AssertionError:
        pass
    else:
        raise AssertionError('Missing service class should have been rejected')
    print('PASS in-memory layout fixture (not a Gradle-built JAR):', target.name)

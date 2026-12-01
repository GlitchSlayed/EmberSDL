package dev.sdlbackport;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import net.caffeinemc.mods.sodium.api.config.structure.*;

public final class SodiumConfigTest {
    static final List<Node> options=new ArrayList<>();
    static int pages;
    static final class Node implements InvocationHandler {
        final Map<String,Object[]> calls=new HashMap<>();
        Object proxy(Class<?> type){return Proxy.newProxyInstance(type.getClassLoader(),new Class[]{type},this);}
        public Object invoke(Object proxy,Method method,Object[] args){
            String name=method.getName();
            if(name.equals("createBooleanOption")||name.equals("createEnumOption")){
                Node n=new Node();options.add(n);return n.proxy(method.getReturnType());
            }
            if(name.equals("createOptionPage")||name.equals("createExternalPage"))pages++;
            calls.put(name,args);
            if(method.getReturnType().isInstance(proxy))return proxy;
            if(method.getReturnType().isInterface())return new Node().proxy(method.getReturnType());
            return null;
        }
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    @SuppressWarnings("unchecked") public static void main(String[] args) throws Exception {
        EmberSettings.monitor=2;EmberSettings.adaptive=false;EmberSettings.queueLimit=false;
        new EmberSodiumConfig().register((ConfigBuilder)new Node().proxy(ConfigBuilder.class),true,false);
        check(pages==2&&options.size()==4);
        Object storage=options.get(0).calls.get("setStorageHandler")[0];
        for(Node n:options){check(n.calls.get("setStorageHandler")[0]==storage);check(n.calls.containsKey("setTooltip"));check(n.calls.containsKey("setDefaultValue"));}
        check(options.get(0).calls.containsKey("setElementNameProvider"));
        check(options.get(2).calls.get("setEnabled")[0].equals(false));
        check(((Supplier<?>)options.get(0).calls.get("setBinding")[1]).get()==EmberSodiumConfig.Display.PRIMARY);
        ((Consumer<Boolean>)options.get(1).calls.get("setBinding")[0]).accept(true);
        ((Consumer<Boolean>)options.get(2).calls.get("setBinding")[0]).accept(true);
        check(!EmberSettings.adaptive&&!EmberSettings.queueLimit); // setters stage, don't apply native changes
        check(options.get(1).calls.get("setDefaultValue")[0].equals(false));
        check(options.get(2).calls.get("setDefaultValue")[0].equals(false));
        options.clear(); pages=0;
        EmberSettings.batchedInput=true;
        InputCompatibility.detectIxeris(true);
        var compatibilityConfig=new EmberSodiumConfig();
        compatibilityConfig.register((ConfigBuilder)new Node().proxy(ConfigBuilder.class),true,true);
        check(options.get(3).calls.get("setEnabled")[0].equals(false));
        check(((Supplier<?>)options.get(3).calls.get("setBinding")[1]).get().equals(false));
        check(EmberSettings.batchedInput);
        ((Consumer<Boolean>)options.get(3).calls.get("setBinding")[0]).accept(false);
        var stagedBatch=EmberSodiumConfig.class.getDeclaredField("batch");stagedBatch.setAccessible(true);
        check(stagedBatch.get(compatibilityConfig)==null);
        check(options.get(0).calls.get("setEnabled")[0].equals(true));
        System.out.println("PASS Sodium public API registration, bindings, defaults, capability gating and shared storage");
    }
}

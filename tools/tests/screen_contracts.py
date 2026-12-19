"""Headless widget doubles. Exercises edit transactions, not Minecraft rendering."""
import subprocess
from adapter_contracts import source, lwjgl


def check(root, temp, compile_java, java):
    work = temp / 'widgets'
    fixtures = work / 'doubles'
    lwjgl(fixtures)
    glfw = fixtures / 'org/lwjgl/glfw/GLFW.java'
    glfw.write_text(glfw.read_text().replace('public class GLFW {', '''public class GLFW {
        public static void glfwGetFramebufferSize(long window, int[] w, int[] h){w[0]=1920;h[0]=1080;}
    '''))
    source(fixtures, 'net.minecraft.network.chat.Component', '''public final class Component {
        public String text;
        public static Component literal(String text){ Component result=new Component(); result.text=text; return result; }
    }''')
    source(fixtures, 'net.minecraft.client.gui.GuiGraphics', '''public class GuiGraphics {
        public void drawCenteredString(Object f,String text,int x,int y,int color){}
    }''')
    component = 'import net.minecraft.network.chat.Component;\n'
    source(fixtures, 'net.minecraft.client.gui.components.Tooltip', component + '''public class Tooltip {
        public static Tooltip create(Component text){return new Tooltip();}
    }''')
    source(fixtures, 'net.minecraft.client.gui.components.Button', component + '''public class Button {
        public interface OnPress{void onPress(Button b);}
        public boolean active;
        public int x,y,w,h;
        public Component label;
        public OnPress action;
        public static Button builder(Component label,OnPress action){
            Button b=new Button();b.label=label;b.action=action;return b;
        }
        public Button bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        public Button build(){return this;}
        public void setMessage(Component c){label=c;}
        public void setTooltip(Tooltip t){}
        public void press(){if(!active)throw new AssertionError(label.text);action.onPress(this);}
    }''')
    source(fixtures, 'net.minecraft.client.gui.screens.Screen', component + '''
        import net.minecraft.client.gui.GuiGraphics;
        import net.minecraft.client.gui.components.Button;
        import java.util.*;
        public class Screen {
            public static class Game {
                public void setScreen(Screen screen){}
                public static class Window { public long getWindow(){return 1;} }
                public Window getWindow(){return new Window();}
            }
            protected Game minecraft=new Game();
            protected int width=320,height=240;
            protected Object font;
            private final List<Button> buttons=new ArrayList<>();
            public Screen(Component title){}
            protected void init(){}
            protected void rebuildWidgets(){buttons.clear();init();}
            protected Button addRenderableWidget(Button b){
                if(b.x<0||b.y<0||b.x+b.w>width||b.y+b.h>height)throw new AssertionError(b.label.text);
                for(Button other:buttons)if(b.x<other.x+other.w&&b.x+b.w>other.x&&b.y<other.y+other.h&&b.y+b.h>other.y)
                    throw new AssertionError("overlap: "+b.label.text);
                buttons.add(b);return b;
            }
            public Button find(String prefix){
                return buttons.stream().filter(b->b.label.text.startsWith(prefix)).findFirst().orElseThrow();
            }
            public void render(GuiGraphics g,int x,int y,float d){}
            protected void renderBackground(GuiGraphics g){}
            protected void renderBackground(GuiGraphics g,int x,int y,float d){}
            public void onClose(){}
        }''')
    source(fixtures, 'dev.sdlbackport.ScreenProbe', '''import java.nio.file.*;
        public class ScreenProbe {
            static void expect(boolean ok){if(!ok)throw new AssertionError();}
            static EmberScreen open(){ EmberScreen s=new EmberScreen(null);s.init();return s; }
            public static void main(String[] args) throws Exception {
                Path config=Paths.get("settings");
                EmberSettings.initialize(config,()->true);
                EmberScreen s=open();
                expect(!s.find("Fence").active && s.find("Adaptive").active);
                s.find("Swap").press();
                expect(!s.find("Adaptive").active);
                s.find("GPU limit").press(); expect(s.find("Fence").active);
                s.find("Fence").press(); s.find("Timing").press(); s.find("Cancel").press();
                expect(EmberSettings.swapMode==0 && !EmberSettings.queueLimit && !EmberSettings.presentationStats);
                expect(!Files.exists(config.resolve(EmberConfig.FILE)));
                s=open();s.find("Swap").press();s.find("Swap").press();
                s.find("GPU limit").press();s.find("Fence").press();s.find("Timing").press();
                s.find("Save").press();
                expect(EmberSettings.swapMode==2 && EmberSettings.queueLimit && EmberSettings.queueWaitMs==1);
                expect(EmberConfig.read(config).flag("presentationStats"));
                s=open();s.find("Reset presentation").press();s.find("Save").press();
                expect(!EmberSettings.queueLimit && EmberSettings.queueWaitMs==50 && EmberSettings.swapMode==0);
                s=open();s.find("Swap").press();
                Path file=config.resolve(EmberConfig.FILE);
                String bad="bad="+(char)92+"uZZZZ";
                Files.writeString(file,bad);
                s.find("Save").press();
                expect(!EmberSettings.error.isEmpty() && EmberSettings.swapMode==0 && Files.readString(file).equals(bad));
                InputCompatibility.detectIxeris(true);s=open();expect(!s.find("Batch").active);
                System.out.println("PASS headless screen fixture: 320x240 bounds, toggles, Save/Cancel, reset, bad file, Ixeris / "+args[0]);
            }
        }''')
    base = 'dev/sdlbackport/'
    for version, level in [('1.20.1', 17), ('1.21.1', 21)]:
        output = work / version
        shared = root / 'common/src/main/java' / base
        sources = [shared / filename for filename in ('EmberSettings.java', 'EmberConfig.java', 'InputCompatibility.java')]
        sources += [root / 'common/src/client/java' / base / 'EmberScreen.java',
                    root / 'versions' / version / 'src/main/java' / base / 'VersionScreen.java']
        compile_java(output, [*sources, *fixtures.rglob('*.java')], level)
        subprocess.run([java, '-cp', str(output), 'dev.sdlbackport.ScreenProbe', version], cwd=output, check=True)

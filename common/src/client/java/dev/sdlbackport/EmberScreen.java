package dev.sdlbackport;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class EmberScreen extends VersionScreen {
    private final Screen parent;
    private boolean adaptive;
    private boolean queueLimit;
    private boolean batchedInput;
    private int monitor;
    public EmberScreen(Screen parent){super(Component.literal("Ember SDL"));this.parent=parent;batchedInput=EmberSettings.batchedInput;adaptive=EmberSettings.adaptive;queueLimit=EmberSettings.queueLimit;monitor=EmberSettings.monitor;}
    @Override protected void init(){
        int x=width/2-150,y=Math.max(78,height/2-55);
        var display=addRenderableWidget(Button.builder(Component.literal("Fullscreen: "+EmberSettings.MONITORS[monitor]),b->{monitor=(monitor+1)%4;b.setMessage(Component.literal("Fullscreen: "+EmberSettings.MONITORS[monitor]));}).bounds(x,y,300,20).build());
        var vsync=addRenderableWidget(Button.builder(vsyncLabel(),b->{adaptive=!adaptive;b.setMessage(vsyncLabel());}).bounds(x,y+25,300,20).build());
        var queue=addRenderableWidget(Button.builder(queueLabel(),b->{queueLimit=!queueLimit;b.setMessage(queueLabel());}).bounds(x,y+50,300,20).build());
        var batch=addRenderableWidget(Button.builder(batchLabel(),b->{batchedInput=!batchedInput;b.setMessage(batchLabel());}).bounds(x,y+75,300,20).build());
        batch.active=EmberSettings.configurable()&&InputCompatibility.batchingAllowed();
        queue.active=EmberSettings.queueConfigurable();
        display.active=vsync.active=EmberSettings.configurable();
        addRenderableWidget(Button.builder(Component.literal("Save & Done"),b->{boolean oldBatch=EmberSettings.batchedInput;EmberSettings.batchedInput=batchedInput;boolean oldQueue=EmberSettings.queueLimit;EmberSettings.queueLimit=queueLimit;boolean oldAdaptive=EmberSettings.adaptive;int oldMonitor=EmberSettings.monitor;EmberSettings.adaptive=adaptive;EmberSettings.monitor=monitor;if(EmberSettings.save())onClose();else{EmberSettings.batchedInput=oldBatch;EmberSettings.queueLimit=oldQueue;EmberSettings.adaptive=oldAdaptive;EmberSettings.monitor=oldMonitor;}}).bounds(x,height-30,145,20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"),b->onClose()).bounds(x+155,height-30,145,20).build());
    }
    private Component batchLabel(){if(!InputCompatibility.batchingAllowed())return Component.literal("Ember batching: Off (Ixeris)");return Component.literal("Batched input: "+(batchedInput?"On (experimental)":"Off"));}
    private Component queueLabel(){return Component.literal("GPU queue limit: "+(queueLimit?"1 frame (experimental)":"Off"));}
    private Component vsyncLabel(){return Component.literal("Adaptive VSync: "+(adaptive?"On (fallback enabled)":"Off"));}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        drawBackground(g,mx,my,delta);
        super.render(g,mx,my,delta);
        g.drawCenteredString(font,title,width/2,15,0xFFB45B);
        g.drawCenteredString(font,"By GlitchSlayed",width/2,30,0xAAAAAA);
        g.drawCenteredString(font,(EmberSettings.active()?"SDL active":"SDL inactive")+"  •  "+EmberSettings.driver(),width/2,48,EmberSettings.active()?0x88DD99:0xFF8888);
        int[] w={0},h={0};GLFW.glfwGetFramebufferSize(minecraft.getWindow().getWindow(),w,h);
        g.drawCenteredString(font,"Framebuffer: "+w[0]+" × "+h[0]+"  •  SDL 3.2.28",width/2,63,0xCCCCCC);
        int y=Math.max(78,height/2-55)+99;
        g.drawCenteredString(font,"Display choice applies on the next fullscreen entry.",width/2,y,0xAAAAAA);
        if(height>=300)g.drawCenteredString(font,"Follows game VSync. Adaptive mode can tear.",width/2,y+13,0xAAAAAA);
        if(height>=300)g.drawCenteredString(font,EmberSettings.queueLimit&&EmberSettings.queueStatus()<0?"GPU limiter unavailable; normal presentation.":"GPU limit may reduce FPS. Off by default.",width/2,y+26,0xAAAAAA);
        if(!EmberSettings.error.isEmpty())g.drawCenteredString(font,EmberSettings.error,width/2,height-47,0xFF8888);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
}

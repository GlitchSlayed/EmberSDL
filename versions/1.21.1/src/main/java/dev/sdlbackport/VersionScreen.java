package dev.sdlbackport;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
abstract class VersionScreen extends Screen {
    protected VersionScreen(Component title) { super(title); }
    protected void drawBackground(GuiGraphics g, int x, int y, float delta) {
        renderBackground(g,x,y,delta);
    }
}

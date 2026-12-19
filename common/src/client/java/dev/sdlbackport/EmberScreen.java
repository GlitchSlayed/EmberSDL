package dev.sdlbackport;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Live settings on the four mapped clients. Edits stay local until Save succeeds. */
public final class EmberScreen extends VersionScreen {
    private static final int[] BUDGETS = {1, 2, 4, 8, 12, 16, 24, 33, 50};
    private static final class Edit {
        int monitor = EmberSettings.monitor, mode = EmberSettings.swapMode, wait = EmberSettings.queueWaitMs;
        boolean adaptive = EmberSettings.adaptive, queue = EmberSettings.queueLimit, batch = EmberSettings.batchedInput;
        boolean stats = EmberSettings.presentationStats, wayland = EmberSettings.waylandDoubleBuffer;
        boolean x11 = EmberSettings.x11BypassCompositor;

        void apply() {
            EmberSettings.monitor = monitor;
            EmberSettings.swapMode = mode;
            EmberSettings.queueWaitMs = wait;
            EmberSettings.adaptive = adaptive;
            EmberSettings.queueLimit = queue;
            EmberSettings.batchedInput = batch;
            EmberSettings.presentationStats = stats;
            EmberSettings.waylandDoubleBuffer = wayland;
            EmberSettings.x11BypassCompositor = x11;
        }
    }

    private final Screen parent;
    private final Edit edit = new Edit();
    private String backend, status, detail;
    private boolean active, extended;
    private Button adaptive, budget;

    public EmberScreen(Screen parent) {
        super(Component.literal("Ember SDL"));
        this.parent = parent;
    }

    private Button button(int x, int y, int w, String label, boolean enabled, String help, Consumer<Button> action) {
        Button button = addRenderableWidget(Button.builder(Component.literal(label), action::accept)
                .bounds(x, y, w, 20).build());
        button.active = enabled;
        button.setTooltip(Tooltip.create(Component.literal(help)));
        return button;
    }

    private static String onOff(boolean on) { return on ? "On" : "Off"; }
    private String modeLabel() { return "Swap: " + EmberSettings.MODES[edit.mode]; }
    private String displayLabel() { return "Fullscreen: " + EmberSettings.MONITORS[edit.monitor]; }
    private String budgetLabel() { return "Fence timeout: " + edit.wait + " ms"; }
    private String batchLabel() { return InputCompatibility.batchingAllowed()
            ? "Batch: " + onOff(edit.batch) : "Batch: Off (Ixeris)"; }

    private void updateEnabled() {
        adaptive.active = active && edit.mode == 0;
        budget.active = extended && edit.queue && EmberSettings.queueConfigurable();
    }

    @Override protected void init() {
        int x = width / 2 - 150, right = x + 153, y = Math.max(43, height / 2 - 73);
        active = EmberSettings.configurable();
        extended = EmberSettings.presentationConfigurable();
        String driver = EmberSettings.driver();
        backend = active ? "SDL 3.2.28 / " + driver : "SDL inactive";
        if (active) {
            int[] pixelsX = new int[1], pixelsY = new int[1];
            org.lwjgl.glfw.GLFW.glfwGetFramebufferSize(minecraft.getWindow().getWindow(), pixelsX, pixelsY);
            backend += " / " + pixelsX[0] + "x" + pixelsY[0];
        }
        status = EmberSettings.presentationStatus();
        detail = "Changes marked * require a restart. FPS cap stays in-game.";
        if (active && driver.equals("Wayland")) detail = "Wayland submit first: " + onOff(EmberSettings.presentationValue(6) == 1) + " now. * Restart to change.";
        if (active && driver.equals("X11")) detail = "X11 bypass request: " + onOff(EmberSettings.presentationValue(7) == 1) + " now. * Restart to change.";

        if (active && EmberSettings.queueLimit && EmberSettings.queueStatus() < 0)
            detail = "GPU limit unavailable; using normal presentation.";

        button(x, y, 300, displayLabel(), active, "Takes effect on the next fullscreen entry.", b -> {
            edit.monitor = (edit.monitor + 1) % EmberSettings.MONITORS.length;
            b.setMessage(Component.literal(displayLabel()));
        });
        button(x, y + 23, 300, modeLabel(), extended,
                "Follow game respects VSync. Force sync requests interval 1. Immediate requests 0 and may tear. No mode changes the FPS cap.", b -> {
            edit.mode = (edit.mode + 1) % EmberSettings.MODES.length;
            b.setMessage(Component.literal(modeLabel()));
            updateEnabled();
        });
        adaptive = button(x, y + 46, 147, "Adaptive: " + onOff(edit.adaptive), active,
                "Only in Follow game mode with VSync on. Tries adaptive sync, then ordinary sync. This is not VRR.", b -> {
            edit.adaptive = !edit.adaptive;
            b.setMessage(Component.literal("Adaptive: " + onOff(edit.adaptive)));
        });
        button(right, y + 46, 147, "GPU limit: " + onOff(edit.queue), EmberSettings.queueConfigurable(),
                "Wait for rendering to finish after swap. May reduce render-ahead, but also FPS. Does not control display scanout.", b -> {
            edit.queue = !edit.queue;
            b.setMessage(Component.literal("GPU limit: " + onOff(edit.queue)));
            updateEnabled();
        });
        budget = button(x, y + 69, 147, budgetLabel(), extended,
                "Maximum number of 1 ms GPU wait attempts. A timeout disables limiting on that context until settings change.", b -> {
            int next = BUDGETS[0];
            for (int value : BUDGETS) if (value > edit.wait) { next = value; break; }
            edit.wait = next;
            b.setMessage(Component.literal(budgetLabel()));
        });
        button(right, y + 69, 147, "Timing log: " + onOff(edit.stats), extended,
                "Log CPU time spent swapping and waiting every 300 frames. These numbers are not input-to-display latency.", b -> {
            edit.stats = !edit.stats;
            b.setMessage(Component.literal("Timing log: " + onOff(edit.stats)));
        });
        button(x, y + 92, 147, "Wayland early*: " + onOff(edit.wayland), extended && driver.equals("Wayland"),
                "Request submission before the frame callback wait. Compositor and driver still control scanout.", b -> {
            edit.wayland = !edit.wayland;
            b.setMessage(Component.literal("Wayland early*: " + onOff(edit.wayland)));
        });
        button(right, y + 92, 147, "X11 bypass*: " + onOff(edit.x11), extended && driver.equals("X11"),
                "Request compositor bypass from the X11 window manager. It can decline.", b -> {
            edit.x11 = !edit.x11;
            b.setMessage(Component.literal("X11 bypass*: " + onOff(edit.x11)));
        });
        button(x, y + 115, 147, batchLabel(), active && InputCompatibility.batchingAllowed(),
                "Optional callback batching. Ixeris retains event ownership when present.", b -> {
            edit.batch = !edit.batch;
            b.setMessage(Component.literal(batchLabel()));
        });
        button(right, y + 115, 147, "Reset presentation", active,
                "Follow the game, no limiter or diagnostics, normal SDL hints. Input and display choices stay unchanged.", b -> {
            edit.mode = 0;
            edit.wait = 50;
            edit.stats = edit.adaptive = edit.queue = false;
            edit.wayland = edit.x11 = true;
            rebuildWidgets();
        });
        updateEnabled();

        button(x, height - 26, 147, "Save & Done", active, "Save all edits and apply live settings.", b -> {
            Edit previous = new Edit();
            edit.apply();
            if (EmberSettings.save()) onClose(); else previous.apply();
        });
        button(right, height - 26, 147, "Cancel", true, "Discard these edits.", b -> onClose());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        drawBackground(g, mx, my, delta);
        super.render(g, mx, my, delta);
        g.drawCenteredString(font, "Ember SDL  /  " + backend, width / 2, 10, active ? 0x88DD99 : 0xFF8888);
        g.drawCenteredString(font, status, width / 2, 25, 0xCCCCCC);
        if (height >= 228) g.drawCenteredString(font, detail, width / 2, height - 55, 0xAAAAAA);
        if (!EmberSettings.error.isEmpty()) g.drawCenteredString(font, EmberSettings.error, width / 2, height - 40, 0xFF8888);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
}

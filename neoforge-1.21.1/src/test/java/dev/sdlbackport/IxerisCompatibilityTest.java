package dev.sdlbackport;
public final class IxerisCompatibilityTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static final class Manager {
        long window;
        public void setup(long window) { if(window<0)throw new IllegalArgumentException("original");this.window=window; }
    }
    public static void main(String[] args) {
        EmberMixinPlugin plugin = new EmberMixinPlugin();
        check(plugin.shouldApplyMixin("", "dev.sdlbackport.mixin.InputBatchMixin"));
        check(!plugin.shouldApplyMixin("", "dev.sdlbackport.mixin.IxerisInputMixin"));
        EmberSettings.batchedInput = true;
        System.setProperty("emberSDL.batchInput", "true");
        InputCompatibility.detectIxeris(true);
        InputCompatibility.detectIxeris(false); // Later discovery cannot undo an early positive.
        check(!InputCompatibility.batchingAllowed());
        check(EmberSettings.batchedInput); // Saved preference is not overwritten.
        check(!plugin.shouldApplyMixin("", "dev.sdlbackport.mixin.InputBatchMixin"));
        check(!plugin.shouldApplyMixin("", "dev.sdlbackport.mixin.EventPollMixin"));
        check(plugin.shouldApplyMixin("", "dev.sdlbackport.mixin.IxerisInputMixin"));
        Manager manager = new Manager();
        InputCompatibility.setupIxerisInput(manager, 12L, true);
        check(manager.window == 0); // SDL must never create Ixeris's raw-input handler.
        InputCompatibility.setupIxerisInput(manager, 34L, false);
        check(manager.window == 34); // A GLFW override retains normal Ixeris setup.
        try { InputCompatibility.setupIxerisInput(manager, -1L, false); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { check(expected.getMessage().equals("original")); }
        System.out.println("PASS Ixeris mixin selection and override-resistant compatibility policy");
    }
}

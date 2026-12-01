package dev.sdlbackport;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Loaded only by Sodium via its public metadata entrypoint. No early registration. */
public final class EmberSodiumConfig implements ConfigEntryPoint {
    public enum Display { AUTO, CURRENT, PRIMARY, MINECRAFT }
    private Boolean adaptive, queue, batch;
    private Integer monitor;
    private final StorageEventHandler storage = this::save;

    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("sdlbackport",path);}
    private static Component text(String key){return Component.translatable("ember_sdl."+key);}

    @Override public void registerConfigLate(ConfigBuilder builder) {
        register(builder,EmberSettings.configurable(),EmberSettings.queueConfigurable());
    }

    void register(ConfigBuilder builder, boolean available, boolean queueAvailable) {
        builder.registerOwnModOptions()
            .setNonTintedIcon(id("textures/gui/logo.png"))
            .addPage(builder.createOptionPage().setName(text("page"))
                .addOptionGroup(builder.createOptionGroup()
                    .addOption(builder.createEnumOption(id("fullscreen_display"),Display.class)
                        .setName(text("fullscreen"))
                        .setTooltip(text("fullscreen.tooltip"))
                        .setElementNameProvider(value -> text("display."+value.name().toLowerCase(java.util.Locale.ROOT)))
                        .setDefaultValue(Display.AUTO)
                        .setEnabled(available)
                        .setBinding(value -> monitor=value.ordinal(), () -> Display.values()[EmberSettings.monitor])
                        .setStorageHandler(storage))
                    .addOption(builder.createBooleanOption(id("adaptive_vsync"))
                        .setName(text("adaptive"))
                        .setTooltip(text("adaptive.tooltip"))
                        .setDefaultValue(false)
                        .setEnabled(available)
                        .setBinding(value -> adaptive=value, () -> EmberSettings.adaptive)
                        .setStorageHandler(storage))
                    .addOption(builder.createBooleanOption(id("gpu_queue_limit"))
                        .setName(text("queue"))
                        .setTooltip(text("queue.tooltip"))
                        .setDefaultValue(false)
                        .setEnabled(queueAvailable)
                        .setBinding(value -> queue=value, () -> EmberSettings.queueLimit)
                        .setStorageHandler(storage))
                    .addOption(builder.createBooleanOption(id("batched_input"))
                        .setName(text("batch"))
                        .setTooltip(text(InputCompatibility.ixerisPresent()?"batch.ixeris":"batch.tooltip"))
                        .setDefaultValue(false)
                        .setEnabled(available && InputCompatibility.batchingAllowed())
                        .setBinding(value -> { if(InputCompatibility.batchingAllowed())batch=value; }, () -> InputCompatibility.batchingAllowed() && EmberSettings.batchedInput)
                        .setStorageHandler(storage))))
            .addPage(builder.createExternalPage().setName(text("status"))
                .setScreenConsumer(parent -> Minecraft.getInstance().setScreen(new EmberScreen(parent))));
    }

    private void save() {
        // Sodium calls setters only on Apply, then flushes the shared handler.
        // Merge only changed values so edits from the fallback screen stay intact.
        boolean oldAdaptive=EmberSettings.adaptive, oldQueue=EmberSettings.queueLimit;
        int oldMonitor=EmberSettings.monitor;boolean oldBatch=EmberSettings.batchedInput;
        if(batch!=null&&InputCompatibility.batchingAllowed())EmberSettings.batchedInput=batch;
        if(adaptive!=null)EmberSettings.adaptive=adaptive;
        if(queue!=null)EmberSettings.queueLimit=queue;
        if(monitor!=null)EmberSettings.monitor=monitor;
        adaptive=null;queue=null;monitor=null;batch=null;
        if(!EmberSettings.save()) {
            EmberSettings.batchedInput=oldBatch;EmberSettings.adaptive=oldAdaptive;EmberSettings.queueLimit=oldQueue;EmberSettings.monitor=oldMonitor;
            System.getLogger("Ember SDL").log(System.Logger.Level.ERROR,EmberSettings.error);
            // Surface the existing save-error message instead of silently losing edits.
            var mc=Minecraft.getInstance();
            mc.tell(() -> mc.setScreen(new EmberScreen(mc.screen)));
        }
    }
}

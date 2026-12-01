package dev.sdlbackport.mixin;

import dev.sdlbackport.EmberSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ixeris 4.x game-layer startup. Its core/config can load before ordinary mixins,
 * so intercept creation of its Windows raw-input handler here instead. */
@Pseudo
@Mixin(targets="me.decce.ixeris.RenderThreadStarter", remap=false)
public class IxerisInputMixin {
    @Redirect(method="tryCreateMinecraft", at=@At(value="INVOKE",
        target="Lme/decce/ixeris/core/input/InputManager;setup(J)V"), require=1)
    private void emberSDL$keepSdlInput(@Coerce Object manager, long window) {
        dev.sdlbackport.InputCompatibility.setupIxerisInput(manager, window, EmberSettings.active());
    }
}

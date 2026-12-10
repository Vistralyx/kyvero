package dev.kyvero.client.mixin;

import dev.kyvero.client.KyveroClient;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseInputMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void kyvero$mouse(long window, MouseButtonInfo button, int action, CallbackInfo callback) {
        if (KyveroClient.mouse(window, button, action)) callback.cancel();
    }
}

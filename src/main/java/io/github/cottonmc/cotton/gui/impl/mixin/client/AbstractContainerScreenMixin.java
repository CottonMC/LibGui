package io.github.cottonmc.cotton.gui.impl.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.cottonmc.cotton.gui.client.CottonInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@WrapWithCondition(
			method = "init",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;updateSlotWidgets()V"),
			allow = 1
	)
	private boolean skipSlotWidgets(AbstractContainerScreen<?> instance) {
		// For LibGui screens, this is executed later.
		return !(instance instanceof CottonInventoryScreen<?>);
	}

	@Inject(
			method = "extractContents",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
					shift = At.Shift.AFTER
			),
			allow = 1
	)
	private void onSuperRender(GuiGraphicsExtractor graphics, CallbackInfo info) {
		if ((Object) this instanceof CottonInventoryScreen<?> cottonInventoryScreen) {
			cottonInventoryScreen.paintDescription(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
		}
	}
}

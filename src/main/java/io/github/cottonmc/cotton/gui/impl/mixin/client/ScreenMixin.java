package io.github.cottonmc.cotton.gui.impl.mixin.client;

import net.minecraft.client.gui.screens.Screen;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.cottonmc.cotton.gui.impl.client.CottonScreenImpl;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(Screen.class)
abstract class ScreenMixin {
	@Definition(id = "activeNarratables", local = @Local(name = "activeNarratables", type = List.class))
	@Definition(id = "size", method = "Ljava/util/List;size()I")
	@Expression("activeNarratables.size()")
	@ModifyExpressionValue(method = "updateNarratedWidget", at = @At("MIXINEXTRAS:EXPRESSION"))
	private int updateNarratableCount(int size) {
		return size + CottonScreenImpl.LIBGUI_NARRATABLE_COUNT.orElse(0);
	}

	@ModifyExpressionValue(method = "updateNarratedWidget", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/gui/screens/Screen$NarratableSearchResult;index:I"))
	private int modifyIndexForNarration(int index) {
		return index + CottonScreenImpl.LIBGUI_NARRATABLE_COUNT.orElse(0);
	}

	@WrapOperation(method = "updateNarratedWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;shouldNarrateNavigation()Z"))
	private boolean filterOutNavigation(Screen instance, Operation<Boolean> original) {
		return original.call(instance) && CottonScreenImpl.SHOULD_NARRATE_NAVIGATION.orElse(true);
	}
}

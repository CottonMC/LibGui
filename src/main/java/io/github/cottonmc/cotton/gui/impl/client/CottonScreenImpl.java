package io.github.cottonmc.cotton.gui.impl.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import io.github.cottonmc.cotton.gui.GuiDescription;
import io.github.cottonmc.cotton.gui.widget.WWidget;
import org.jspecify.annotations.Nullable;

@Environment(EnvType.CLIENT)
public interface CottonScreenImpl {
	ScopedValue<Integer> LIBGUI_NARRATABLE_COUNT = ScopedValue.newInstance();
	ScopedValue<Boolean> SHOULD_NARRATE_NAVIGATION = ScopedValue.newInstance();

	GuiDescription getDescription();

	@Nullable WWidget getLastResponder();

	void setLastResponder(@Nullable WWidget lastResponder);
}

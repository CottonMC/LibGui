package io.github.cottonmc.cotton.gui.impl.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import io.github.cottonmc.cotton.gui.impl.mixin.client.ScreenAccessor;
import io.github.cottonmc.cotton.gui.widget.WPanel;
import io.github.cottonmc.cotton.gui.widget.WWidget;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Environment(EnvType.CLIENT)
public final class NarrationHelper {
	public static void addNarrations(Screen screen, WPanel rootPanel, NarrationElementOutput builder, Consumer<NarrationElementOutput> vanilla) {
		List<WWidget> narratableWidgets = getAllWidgets(rootPanel)
			.filter(WWidget::isNarratable)
			.collect(Collectors.toList());
		int vanillaChildCount = (int) ((ScreenAccessor) screen)
			.libgui$getNarratables()
			.stream()
			.flatMap(entry -> entry.getNarratables().stream())
			.filter(NarratableEntry::isActive)
			.count();
		int childCount = narratableWidgets.size();
		boolean addedAny = false;

		for (int i = 0; i < childCount; i++) {
			WWidget child = narratableWidgets.get(i);
			if (!child.isFocused() && !child.isHovered()) continue;

			// replicates Screen.addElementNarrations
			if (narratableWidgets.size() > 1) {
				builder.add(NarratedElementType.POSITION, Component.translatable(NarrationMessages.Vanilla.SCREEN_POSITION_KEY, i + 1, childCount + vanillaChildCount));

				if (child.isFocused()) {
					builder.add(NarratedElementType.USAGE, NarrationMessages.Vanilla.COMPONENT_LIST_USAGE);
				}
			}

			child.addNarrations(builder.nest());
			addedAny = true;
		}

		ScopedValue.where(CottonScreenImpl.LIBGUI_NARRATABLE_COUNT, childCount)
			.where(CottonScreenImpl.SHOULD_NARRATE_NAVIGATION, !addedAny)
			.run(() -> vanilla.accept(builder));
	}

	private static Stream<WWidget> getAllWidgets(WPanel panel) {
		return Stream.concat(Stream.of(panel), panel.streamChildren().flatMap(widget -> {
			if (widget instanceof WPanel nested) {
				return getAllWidgets(nested);
			}

			return Stream.of(widget);
		}));
	}
}

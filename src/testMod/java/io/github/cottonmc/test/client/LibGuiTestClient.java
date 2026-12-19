package io.github.cottonmc.test.client;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.WritableRegistry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import io.github.cottonmc.cotton.gui.client.CottonClientScreen;
import io.github.cottonmc.cotton.gui.client.CottonInventoryScreen;
import io.github.cottonmc.cotton.gui.client.LightweightGuiDescription;
import io.github.cottonmc.cotton.gui.client.WidgetHudElement;
import io.github.cottonmc.cotton.gui.impl.modmenu.ConfigGui;
import io.github.cottonmc.cotton.gui.widget.WLabel;
import io.github.cottonmc.test.LibGuiTest;
import io.github.cottonmc.test.ReallySimpleDescription;
import io.github.cottonmc.test.TestDescription;
import io.github.cottonmc.test.TestItemDescription;

import java.util.function.Function;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class LibGuiTestClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		LibGuiTestClient.<TestDescription, CottonInventoryScreen<TestDescription>>registerMenuScreen(
				LibGuiTest.GUI_SCREEN_HANDLER_TYPE,
				CottonInventoryScreen::new
		);

		LibGuiTestClient.<ReallySimpleDescription, CottonInventoryScreen<ReallySimpleDescription>>registerMenuScreen(
				LibGuiTest.REALLY_SIMPLE_SCREEN_HANDLER_TYPE,
				CottonInventoryScreen::new
		);

		LibGuiTestClient.<TestItemDescription, CottonInventoryScreen<TestItemDescription>>registerMenuScreen(
				LibGuiTest.ITEM_SCREEN_HANDLER_TYPE,
				CottonInventoryScreen::new
		);

		WidgetHudElement testHudElement = new WidgetHudElement(new WHudTest(), 10, -20, 10, 10);
		testHudElement.enableTicking();
		HudElementRegistry.addLast(LibGuiTest.id("test"), testHudElement);
		WidgetHudElement labelHudElement = new WidgetHudElement(new WLabel(Component.literal("Test label")), 10, -30, 10, 10);
		HudElementRegistry.addLast(LibGuiTest.id("test_label"), labelHudElement);

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, commandRegistryAccess) -> dispatcher.register(
				literal("libgui")
						.then(literal("config").executes(openScreen(client -> new ConfigGui(client.gui.screen()))))
						.then(literal("tab").executes(openScreen(client -> new TabTestGui())))
						.then(literal("scrolling").executes(openScreen(client -> new ScrollingTestGui())))
						.then(literal("scrollbar").executes(openScreen(client -> new ScrollBarTestGui())))
						.then(literal("insets").executes(openScreen(client -> new InsetsTestGui())))
						.then(literal("textfield").executes(openScreen(client -> new TextFieldTestGui())))
						.then(literal("paddings")
								.then(argument("horizontal", IntegerArgumentType.integer(0))
										.then(argument("vertical", IntegerArgumentType.integer(0))
												.executes(context -> {
													var hori = IntegerArgumentType.getInteger(context, "horizontal");
													var vert = IntegerArgumentType.getInteger(context, "vertical");
													return openScreen(client -> new PaddingTestGui(hori, vert)).run(context);
												}))))
						.then(literal("#182").executes(openScreen(client -> new Issue182TestGui())))
						.then(literal("#196").executes(openScreen(client -> new Issue196TestGui())))
						.then(literal("darkmode").executes(openScreen(client -> new DarkModeTestGui())))
						.then(literal("titlealignment").executes(openScreen(Component.literal("test title"), client -> new TitleAlignmentTestGui())))
						.then(literal("texture").executes(openScreen(client -> new TextureTestGui())))
						.then(literal("textalignment").executes(openScreen(client -> new TextAlignmentTestGui())))
						.then(literal("list").executes(openScreen(client -> new ListTestGui())))
						.then(literal("ghosticon").executes(openScreen(client -> new GhostIconTestGui())))
						.then(literal("item").executes(openScreen(client -> new ItemTestGui())))
		));
	}

	private static <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void registerMenuScreen(MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> factory) {
		var reg = (WritableRegistry<MenuScreens.ScreenConstructor<?, ?>>) BuiltInClientRegistries.MENU_SCREEN;
		MenuScreens.register(reg, type, factory);
	}

	private static Command<FabricClientCommandSource> openScreen(Function<Minecraft, LightweightGuiDescription> screenFactory) {
		return openScreen(CommonComponents.EMPTY, screenFactory);
	}

	private static Command<FabricClientCommandSource> openScreen(Component title, Function<Minecraft, LightweightGuiDescription> screenFactory) {
		return context -> {
			var client = context.getSource().getClient();
			client.schedule(() -> client.gui.setScreen(new CottonClientScreen(title, screenFactory.apply(client))));
			return Command.SINGLE_SUCCESS;
		};
	}
}

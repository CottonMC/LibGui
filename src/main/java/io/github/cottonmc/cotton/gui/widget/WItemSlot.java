package io.github.cottonmc.cotton.gui.widget;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import io.github.cottonmc.cotton.gui.GuiDescription;
import io.github.cottonmc.cotton.gui.ValidatedSlot;
import io.github.cottonmc.cotton.gui.client.BackgroundPainter;
import io.github.cottonmc.cotton.gui.impl.LibGuiCommon;
import io.github.cottonmc.cotton.gui.impl.VisualLogger;
import io.github.cottonmc.cotton.gui.impl.client.NarrationMessages;
import io.github.cottonmc.cotton.gui.widget.data.InputResult;
import io.github.cottonmc.cotton.gui.widget.data.Rect2i;
import io.github.cottonmc.cotton.gui.widget.focus.Focus;
import io.github.cottonmc.cotton.gui.widget.focus.FocusModel;
import io.github.cottonmc.cotton.gui.widget.icon.Icon;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.UnmodifiableView;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * A widget that displays an item that can be interacted with.
 *
 * <p>Item slot widgets can contain multiple visual slots themselves.
 * For example, a slot widget might be 5x3 with 15 visual slots in total.
 *
 * <p>Item slots are handled with so-called peers in the background.
 * They are instances of {@link ValidatedSlot} that handle the interactions
 * between the player and the widget.
 *
 * <h2>Filters</h2>
 * Item slots can have filters that check whether a player is allowed to insert or take out an item or not.
 * The filters can be set with {@link #setInputFilter(Predicate)} and {@link #setOutputFilter(Predicate)}. For example:
 *
 * <pre>
 * {@code
 * // Only sand can be placed on this slot
 * slot.setInputFilter(stack -> stack.isOf(Items.SAND));
 *
 * // Everything except glass can be taken out of this slot
 * slot.setOutputFilter(stack -> !stack.isOf(Items.GLASS));
 * }
 * </pre>
 *
 * <h2>Listeners</h2>
 * Slot change listeners are instances of {@link WItemSlot.ChangeListener} that can handle changes
 * to item stacks in slots. For example:
 *
 * <pre>
 * {@code
 * slot.addChangeListener((slot, inventory, index, stack) -> {
 *     if (stack.isEmpty() || stack.getCount() < stack.getMaxCount()) {
 *         System.out.println("I'm not full yet!");
 *     }
 * });
 * }
 * </pre>
 */
public class WItemSlot extends WWidget {
	/**
	 * The default texture of item slots and {@link BackgroundPainter#SLOT}.
	 *
	 * @since 6.2.0
	 */
	public static final Identifier SLOT_TEXTURE = LibGuiCommon.id("textures/widget/item_slot.png");

	private static final VisualLogger LOGGER = new VisualLogger(WItemSlot.class);
	private final List<ValidatedSlot> peers = new ArrayList<>();
	@Environment(EnvType.CLIENT)
	private @Nullable BackgroundPainter backgroundPainter;
	private @Nullable Icon icon = null;
	private boolean iconOnlyPaintedForEmptySlots = false;
	private final Container inventory;
	private final int startIndex;
	private final int slotsWide;
	private final int slotsHigh;
	private final boolean big;
	private final Slot.Section section;
	private boolean insertingAllowed = true;
	private boolean takingAllowed = true;
	private int focusedSlot = -1;
	private int hoveredSlot = -1;
	private Predicate<ItemStack> inputFilter = ValidatedSlot.DEFAULT_ITEM_FILTER;
	private Predicate<ItemStack> outputFilter = ValidatedSlot.DEFAULT_ITEM_FILTER;
	private final Set<ChangeListener> listeners = new HashSet<>();
	private final FocusModel<Integer> focusModel = new FocusModel<>() {
		@Override
		public boolean isFocused(Focus<Integer> focus) {
			return focusedSlot == focus.key();
		}

		@Override
		public void setFocused(Focus<Integer> focus) {
			focusedSlot = focus.key();
		}

		@Override
		public Stream<Focus<Integer>> foci() {
			Stream.Builder<Focus<Integer>> builder = Stream.builder();
			int index = 0;

			for (int y = 0; y < slotsHigh; y++) {
				for (int x = 0; x < slotsWide; x++) {
					int slotX = x * 18;
					int slotY = y * 18;
					int size = 18;

					if (big) {
						slotX -= 4;
						slotY -= 4;
						size = 26;
					}

					builder.add(new Focus<>(index, new Rect2i(slotX, slotY, size, size)));
					index++;
				}
			}

			return builder.build();
		}
	};

	@ApiStatus.ScheduledForRemoval(inVersion = "20.0.0")
	@Deprecated(forRemoval = true)
	public WItemSlot(Container inventory, int startIndex, int slotsWide, int slotsHigh, boolean big) {
		this(inventory, Slot.Section.INVENTORY, startIndex, slotsWide, slotsHigh, big);
	}

	/// Constructs a `WItemSlot`.
	///
	/// Prefer using a builder or a factory method instead of this constructor directly.
	protected WItemSlot(Container container, Slot.Section section, int startIndex, int slotsWide, int slotsHigh, boolean big) {
		this.inventory = container;
		this.section = section;
		this.startIndex = startIndex;
		this.slotsWide = slotsWide;
		this.slotsHigh = slotsHigh;
		this.big = big;
		hoveredProperty().addListener((property, from, to) -> {
			assert to != null;
			if (!to) hoveredSlot = -1;
		});
	}

	/// @deprecated Use [#ofSingle(Container, Slot.Section, int)] instead.
	@ApiStatus.ScheduledForRemoval(inVersion = "20.0.0")
	@Deprecated(forRemoval = true)
	public static WItemSlot of(Container inventory, int index) {
		return ofSingle(inventory, Slot.Section.CONTAINER, index);
	}

	/// @deprecated Use [#ofGrid(Container, Slot.Section, int, int, int)] or the builder instead.
	@ApiStatus.ScheduledForRemoval(inVersion = "20.0.0")
	@Deprecated(forRemoval = true)
	public static WItemSlot of(Container inventory, int startIndex, int slotsWide, int slotsHigh) {
		return builder(inventory, Slot.Section.CONTAINER)
			.startIndex(startIndex)
			.dimensions(slotsWide, slotsHigh)
			.build();
	}

	/// Creates an item slot widget representing a single slot
	/// with the [result section][Slot.Section#RESULT].
	public static WItemSlot outputOf(Container container, int index) {
		return builder(container, Slot.Section.RESULT).startIndex(index).big().build();
	}

	/// Creates a [WItemSlot.Builder].
	///
	/// @since 19.0.0
	public static Builder builder(Container container, Slot.Section section) {
		return new Builder(container, section);
	}

	/// Creates an item slot widget representing a single slot.
	///
	/// @since 19.0.0
	public static WItemSlot ofSingle(Container container, Slot.Section section, int index) {
		return builder(container, section).startIndex(index).build();
	}

	/// Creates an item slot widget representing a rectangular grid of slots.
	///
	/// @since 19.0.0
	public static WItemSlot ofGrid(Container container, Slot.Section section, int startIndex, int slotsWide, int slotsHigh) {
		return builder(container, section).startIndex(startIndex).dimensions(slotsWide, slotsHigh).build();
	}

	/**
	 * Creates a 9x3 slot widget from the "main" part of a player inventory.
	 *
	 * <p>The slot section is {@link Slot.Section#INVENTORY}.
	 *
	 * @param inventory the player inventory
	 * @return the created slot widget
	 * @see WPlayerInvPanel
	 */
	public static WItemSlot ofPlayerStorage(Container inventory) {
		return ofGrid(inventory, Slot.Section.INVENTORY, 9, 9, 3);
	}

	/// Creates a 9x1 slot widget representing the hotbar of a player inventory.
	///
	/// The slot section is [Slot.Section#HOTBAR].
	///
	/// @param inventory the player inventory
	/// @return the created slot widget
	/// @see WPlayerInvPanel
	/// @since 19.0.0
	public static WItemSlot ofPlayerHotbar(Container inventory) {
		return ofGrid(inventory, Slot.Section.HOTBAR, 0, 9, 1);
	}
	
	@Override
	public int getWidth() {
		return slotsWide * 18;
	}
	
	@Override
	public int getHeight() {
		return slotsHigh * 18;
	}

	@Override
	public boolean canFocus() {
		return true;
	}

	/**
	 * {@return the inventory backing this slot}
	 * @since 11.1.0
	 */
	public Container getInventory() {
		return inventory;
	}

	/**
	 * {@return the starting index of slots in the backing inventory}
	 * @since 11.1.0
	 */
	public int getStartIndex() {
		return startIndex;
	}

	/**
	 * {@return the width of this slot widget in individual slots}
	 * @since 11.1.0
	 */
	public int getSlotsWide() {
		return slotsWide;
	}

	/**
	 * {@return the height of this slot widget in individual slots}
	 * @since 11.1.0
	 */
	public int getSlotsHigh() {
		return slotsHigh;
	}

	/**
	 * {@return whether this slot is a big slot}
	 * Big slots are commonly used for crafting results and similar outputs.
	 */
	public boolean isBigSlot() {
		return big;
	}

	/// {@return the slot section of this item slot widget}
	/// @since 19.0.0
	public Slot.Section getSection() {
		return section;
	}

	/**
	 * {@return the icon if set, otherwise null}
	 *
	 * @since 4.1.0
	 */
	public @Nullable Icon getIcon() {
		return this.icon;
	}

	/**
	 * Sets the icon to this slot. Can be used for labeling slots for certain activities.
	 *
	 * @param icon the icon
	 * @return this slot widget
	 * @since 4.1.0
	 */
	public WItemSlot setIcon(@Nullable Icon icon) {
		this.icon = icon;

		if (icon != null && (slotsWide * slotsHigh) > 1) {
			LOGGER.warn("Setting icon {} for item slot {} with more than 1 slot ({})", icon, this, slotsWide * slotsHigh);
		}

		return this;
	}

	/**
	 * Checks whether icons should be rendered when the first slot of this widget
	 * contains an item.
	 *
	 * <p>This property is {@code true} by default.
	 *
	 * @return {@code true} if the icon should always be painted, {@code false} otherwise
	 * @since 9.1.0
	 */
	public boolean isIconOnlyPaintedForEmptySlots() {
		return iconOnlyPaintedForEmptySlots;
	}

	/**
	 * Sets whether icons should be rendered when the first slot of this widget
	 * contains an item.
	 *
	 * @param iconOnlyPaintedForEmptySlots {@code true} if the icon should always be painted, {@code false} otherwise
	 * @return this item slot
	 * @since 9.1.0
	 */
	public WItemSlot setIconOnlyPaintedForEmptySlots(boolean iconOnlyPaintedForEmptySlots) {
		this.iconOnlyPaintedForEmptySlots = iconOnlyPaintedForEmptySlots;
		return this;
	}

	/**
	 * Returns true if the contents of this {@code WItemSlot} can be modified by players.
	 *
	 * @return true if items can be inserted into or taken from this slot widget, false otherwise
	 * @since 1.8.0
	 */
	public boolean isModifiable() {
		return takingAllowed || insertingAllowed;
	}

	public WItemSlot setModifiable(boolean modifiable) {
		this.insertingAllowed = modifiable;
		this.takingAllowed = modifiable;
		for (ValidatedSlot peer : peers) {
			peer.setInsertingAllowed(modifiable);
			peer.setTakingAllowed(modifiable);
		}
		return this;
	}

	/**
	 * Returns whether items can be inserted into this slot.
	 *
	 * @return true if items can be inserted, false otherwise
	 * @since 1.10.0
	 */
	public boolean isInsertingAllowed() {
		return insertingAllowed;
	}

	/**
	 * Sets whether inserting items into this slot is allowed.
	 *
	 * @param insertingAllowed true if items can be inserted, false otherwise
	 * @return this slot widget
	 * @since 1.10.0
	 */
	public WItemSlot setInsertingAllowed(boolean insertingAllowed) {
		this.insertingAllowed = insertingAllowed;
		for (ValidatedSlot peer : peers) {
			peer.setInsertingAllowed(insertingAllowed);
		}
		return this;
	}

	/**
	 * Returns whether items can be taken from this slot.
	 *
	 * @return true if items can be taken, false otherwise
	 * @since 1.10.0
	 */
	public boolean isTakingAllowed() {
		return takingAllowed;
	}

	/**
	 * Sets whether taking items from this slot is allowed.
	 *
	 * @param takingAllowed true if items can be taken, false otherwise
	 * @return this slot widget
	 * @since 1.10.0
	 */
	public WItemSlot setTakingAllowed(boolean takingAllowed) {
		this.takingAllowed = takingAllowed;
		for (ValidatedSlot peer : peers) {
			peer.setTakingAllowed(takingAllowed);
		}
		return this;
	}

	/**
	 * Gets the currently focused slot index.
	 *
	 * @return the currently focused slot, or -1 if this widget isn't focused
	 * @since 2.0.0
	 */
	public int getFocusedSlot() {
		return focusedSlot;
	}

	@Override
	public void validate(GuiDescription host) {
		super.validate(host);
		peers.clear();
		int index = startIndex;
		
		for (int y = 0; y < slotsHigh; y++) {
			for (int x = 0; x < slotsWide; x++) {
				// The Slot object is offset +1 because it's the inner area of the slot.
				ValidatedSlot slot = createSlotPeer(inventory, index, this.getAbsoluteX() + (x * 18) + 1, this.getAbsoluteY() + (y * 18) + 1, getSection());
				slot.setInsertingAllowed(insertingAllowed);
				slot.setTakingAllowed(takingAllowed);
				slot.setInputFilter(inputFilter);
				slot.setOutputFilter(outputFilter);
				for (ChangeListener listener : listeners) {
					slot.addChangeListener(this, listener);
				}
				peers.add(slot);
				host.addSlotPeer(slot);
				index++;
			}
		}
	}

	@Environment(EnvType.CLIENT)
	@Override
	public InputResult onKeyPressed(KeyEvent input) {
		if (input.isSelection() && host instanceof AbstractContainerMenu handler && focusedSlot >= 0) {
			Minecraft client = Minecraft.getInstance();

			ValidatedSlot peer = peers.get(focusedSlot);
			client.gameMode.handleContainerInput(handler.containerId, peer.index, 0, ContainerInput.PICKUP, client.player);
			return InputResult.PROCESSED;
		}

		return InputResult.IGNORED;
	}

	/**
	 * Creates a slot peer for this slot widget.
	 *
	 * @param inventory the slot inventory
	 * @param index     the index in the inventory
	 * @param x         the X coordinate
	 * @param y         the Y coordinate
	 * @param section   the slot section
	 * @return the created slot instance
	 * @since 1.11.0
	 */
	protected ValidatedSlot createSlotPeer(Container inventory, int index, int x, int y, Slot.Section section) {
		return new ValidatedSlot(inventory, index, x, y, section);
	}

	/**
	 * {@return an unmodifiable list containing the current slot peers}
	 *
	 * @since 11.1.0
	 */
	public @UnmodifiableView List<? extends ValidatedSlot> getPeers() {
		return Collections.unmodifiableList(peers);
	}

	/**
	 * Gets the starting {@linkplain net.minecraft.world.inventory.Slot#index ID} for the slot peers.
	 *
	 * @return the starting ID for the slot peers, or -1 if this slot widget has no peers
	 * @since 11.1.0
	 */
	public int getPeerStartId() {
		return !peers.isEmpty() ? peers.getFirst().index : -1;
	}

	/**
	 * Gets this slot widget's background painter.
	 *
	 * @return the background painter
	 * @since 2.0.0
	 */
	@Environment(EnvType.CLIENT)
	public @Nullable BackgroundPainter getBackgroundPainter() {
		return backgroundPainter;
	}

	/**
	 * Sets this item slot's background painter.
	 *
	 * @param painter the new painter
	 */
	@Environment(EnvType.CLIENT)
	public void setBackgroundPainter(@Nullable BackgroundPainter painter) {
		this.backgroundPainter = painter;
	}

	/**
	 * Gets the item stack input filter of this slot.
	 *
	 * @return the item input filter
	 * @since 8.1.0
	 */
	public Predicate<ItemStack> getInputFilter() {
		return inputFilter;
	}

	/**
	 * Sets the item input filter of this item slot.
	 *
	 * @param inputFilter the new item input filter
	 * @return this item slot
	 * @since 8.1.0
	 */
	public WItemSlot setInputFilter(Predicate<ItemStack> inputFilter) {
		this.inputFilter = inputFilter;
		for (ValidatedSlot peer : peers) {
			peer.setInputFilter(inputFilter);
		}
		return this;
	}

	/**
	 * Gets the item stack output filter of this slot.
	 *
	 * @return the item output filter
	 * @since 8.1.0
	 */
	public Predicate<ItemStack> getOutputFilter() {
		return outputFilter;
	}

	/**
	 * Sets the item output filter of this item slot.
	 *
	 * @param outputFilter the new item output filter
	 * @return this item slot
	 * @since 8.1.0
	 */
	public WItemSlot setOutputFilter(Predicate<ItemStack> outputFilter) {
		this.outputFilter = outputFilter;
		for (ValidatedSlot peer : peers) {
			peer.setOutputFilter(outputFilter);
		}
		return this;
	}

	@Environment(EnvType.CLIENT)
	@Override
	public void paint(GuiGraphicsExtractor context, int x, int y, int mouseX, int mouseY) {
		if (backgroundPainter != null) {
			backgroundPainter.paintBackground(context, x, y, this);
		}

		if (icon != null && (!iconOnlyPaintedForEmptySlots || inventory.getItem(startIndex).isEmpty())) {
			icon.paint(context, x + 1, y + 1, 16);
		}
	}

	@Override
	public @Nullable FocusModel<?> getFocusModel() {
		return focusModel;
	}

	@Override
	public void onFocusLost() {
		focusedSlot = -1;
	}

	/**
	 * Adds a change listener to this slot.
	 * Does nothing if the listener is already registered.
	 *
	 * @param listener the added listener
	 * @throws NullPointerException if the listener is null
	 * @since 3.0.0
	 */
	public void addChangeListener(ChangeListener listener) {
		Objects.requireNonNull(listener, "listener");
		listeners.add(listener);

		for (ValidatedSlot peer : peers) {
			peer.addChangeListener(this, listener);
		}
	}

	@Override
	public void onShown() {
		for (ValidatedSlot peer : peers) {
			peer.setVisible(true);
		}
	}

	@Override
	public InputResult onMouseMove(int x, int y) {
		int slotX = x / 18;
		int slotY = y / 18;
		hoveredSlot = slotX + slotY * slotsWide;
		return InputResult.PROCESSED;
	}

	@Override
	public void onHidden() {
		super.onHidden();

		for (ValidatedSlot peer : peers) {
			peer.setVisible(false);
		}
	}

	@Environment(EnvType.CLIENT)
	@Override
	public void addPainters() {
		backgroundPainter = BackgroundPainter.SLOT;
	}

	@Environment(EnvType.CLIENT)
	@Override
	public void addNarrations(NarrationElementOutput builder) {
		List<Component> parts = new ArrayList<>();
		Component name = getNarrationName();
		if (name != null) parts.add(name);

		if (focusedSlot >= 0) {
			parts.add(Component.translatable(NarrationMessages.ITEM_SLOT_TITLE_KEY, focusedSlot + 1, slotsWide * slotsHigh));
		} else if (hoveredSlot >= 0) {
			parts.add(Component.translatable(NarrationMessages.ITEM_SLOT_TITLE_KEY, hoveredSlot + 1, slotsWide * slotsHigh));
		}

		builder.add(NarratedElementType.TITLE, parts.toArray(new Component[0]));
	}

	/**
	 * Returns a "narration name" for this slot.
	 * It's narrated before the slot index. One example of a narration name would be "hotbar" for the player's hotbar.
	 *
	 * @return the narration name, or null if there's none for this slot
	 * @since 4.2.0
	 */
	protected @Nullable Component getNarrationName() {
		return null;
	}

	/**
	 * A listener for changes in an item slot.
	 *
	 * @since 3.0.0
	 */
	@FunctionalInterface
	public interface ChangeListener {
		/**
		 * Handles a changed item stack in an item slot.
		 *
		 * @param slot      the item slot widget
		 * @param inventory the item inventory of the slot
		 * @param index     the index of the slot in the inventory
		 * @param stack     the changed item stack
		 */
		void onStackChanged(WItemSlot slot, Container inventory, int index, ItemStack stack);
	}

	/// A builder for `WItemSlot`s.
	///
	/// @since 19.0.0
	public static final class Builder {
		private final Container container;
		private int startIndex = 0;
		private int slotsWide = 1;
		private int slotsHigh = 1;
		private boolean big = false;
		private final Slot.Section section;

		private Builder(Container container, Slot.Section section) {
			Objects.requireNonNull(container, "container of WItemSlot");
			Objects.requireNonNull(section, "section of WItemSlot");
			this.container = container;
			this.section = section;
		}

		/// Sets the starting index of the slots in the container.
		public Builder startIndex(int startIndex) {
			this.startIndex = startIndex;
			return this;
		}

		/// Sets the dimensions of the item slot widget.
		public Builder dimensions(int slotsWide, int slotsHigh) {
			this.slotsWide = slotsWide;
			this.slotsHigh = slotsHigh;
			return this;
		}

		/// Makes this item slot use the big result slot dimensions.
		public Builder big() {
			this.big = true;
			return this;
		}

		/// Builds the item slot widget.
		public WItemSlot build() {
			if ((slotsWide > 1 || slotsHigh > 1) && big) {
				LOGGER.error("Big item slots used with non-1x1 WItemSlots, this will not render properly!");
			}

			if (slotsWide <= 0) throw new IllegalArgumentException("slotsWide <= 0");
			if (slotsHigh <= 0) throw new IllegalArgumentException("slotsHigh <= 0");

			return new WItemSlot(container, section, startIndex, slotsWide, slotsHigh, big);
		}
	}
}

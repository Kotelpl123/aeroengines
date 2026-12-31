package com.aeroengines.assembly;

import com.aeroengines.ModRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The slots of the table: its tool rack, its drawers and the player's things. The engine itself is worked on through {@link TableAction}s. */
public class AssemblyMenu extends AbstractContainerMenu {
    public static final int TOOLS = AssemblyTableBlockEntity.TOOLS, OWN = TOOLS + AssemblyTableBlockEntity.DRAWERS;

    /** Null on the client if the table is not there. */
    @Nullable
    public final AssemblyTableBlockEntity table;
    private final Player player;

    public AssemblyMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, AssemblyTableBlock.table(inventory.player.level(), data.readBlockPos()));
    }

    public AssemblyMenu(int id, Inventory inventory, @Nullable AssemblyTableBlockEntity table) {
        super(ModRegistry.ASSEMBLY_MENU.get(), id);
        this.table = table;
        this.player = inventory.player;
        // the client gets the contents from the server through the slots, and must not mix them up with a table of its own
        Container store = table == null || player.level().isClientSide ? new SimpleContainer(OWN) : table.store;
        for (int i = 0; i < OWN; i++) {
            addSlot(i < TOOLS ? new ToolSlot(store, i, 0, 0) : new Slot(store, i, 0, 0));
        }
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, 0, 0));
        }
    }

    /** Each hook of the rack takes one kind of tool. */
    public static final class ToolSlot extends Slot {
        ToolSlot(Container store, int index, int x, int y) {
            super(store, index, x, y);
        }

        public Tool tool() {
            return Tool.values()[getContainerSlot()];
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ToolItem.is(stack, tool());
        }
    }

    /** Client only: puts a slot somewhere on the screen. A slot cannot be moved, so there is a new one in its place. */
    public void place(int index, int x, int y) {
        Slot old = slots.get(index), now = old instanceof ToolSlot ? new ToolSlot(old.container, old.getContainerSlot(), x, y) : new Slot(old.container, old.getContainerSlot(), x, y);
        now.index = index;
        slots.set(index, now);
    }

    /** The mouse pointer as a hand. */
    public Hand hand() {
        return new Hand() {
            @Override
            public ItemStack get() {
                return getCarried();
            }

            @Override
            public void set(ItemStack stack) {
                setCarried(stack);
            }
        };
    }

    public Player player() {
        return player;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem(), before = stack.copy();
        boolean moved = index < OWN ? moveItemStackTo(stack, OWN, OWN + 36, true) : moveItemStackTo(stack, 0, OWN, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return table != null && !table.isRemoved() && AssemblyTableBlock.table(player.level(), table.getBlockPos()) == table
            && player.canInteractWithBlock(table.getBlockPos(), 4);
    }
}

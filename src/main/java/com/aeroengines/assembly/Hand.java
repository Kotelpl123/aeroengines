package com.aeroengines.assembly;

import net.minecraft.world.item.ItemStack;

/** What somebody at the table holds: in the game, the stack on the mouse pointer. */
public interface Hand {
    ItemStack get();

    void set(ItemStack stack);
}

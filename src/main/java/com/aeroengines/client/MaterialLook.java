package com.aeroengines.client;

import com.aeroengines.ModRegistry;
import com.aeroengines.sim.PartMaterial;
import com.aeroengines.item.PartItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/** How parts made of something else than usual are told apart: by their colour, and in the inventory by a small sign too. */
final class MaterialLook {
    static final float[] PLAIN = {1, 1, 1};

    private MaterialLook() {
    }

    /** What the colours of the model are multiplied by; the usual material looks as it was painted. */
    static float[] tint(PartMaterial made, PartMaterial usual) {
        if (made == usual) {
            return PLAIN;
        }
        return switch (made) {
            case STEEL -> PLAIN;
            case ALUMINIUM -> new float[]{1.30f, 1.33f, 1.38f};
            case TITANIUM -> new float[]{1.12f, 1.00f, 0.88f};
            case NICKEL -> new float[]{1.25f, 1.12f, 0.72f};
            case MAGNESIUM -> new float[]{1.12f, 1.28f, 1.10f};
            case CARBON -> new float[]{0.42f, 0.43f, 0.47f};
            case CERAMIC -> new float[]{1.45f, 1.36f, 1.18f};
            case COPPER -> new float[]{1.30f, 0.82f, 0.58f};
        };
    }

    /** The colour of the item's picture, which can only be made darker. */
    static int item(ItemStack stack) {
        PartMaterial made = stack.get(ModRegistry.MATERIAL.get());
        if (made == null) {
            return -1;
        }
        return switch (made) {
            case STEEL -> -1;
            case ALUMINIUM -> 0xFFE3EDFA;
            case TITANIUM -> 0xFFC9B69E;
            case NICKEL -> 0xFFDCC98A;
            case MAGNESIUM -> 0xFFCDE3C8;
            case CARBON -> 0xFF6B6D76;
            case CERAMIC -> 0xFFFFF1D2;
            case COPPER -> 0xFFE59A72;
        };
    }

    /** The sign of the material in the corner of the slot. */
    static final IItemDecorator SIGN = (GuiGraphics g, Font font, ItemStack stack, int x, int y) -> {
        PartMaterial made = stack.get(ModRegistry.MATERIAL.get());
        if (made == null || !(stack.getItem() instanceof PartItem)) {
            return false;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 200);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, made.symbol, 1, 1, 0xFFFFFFFF, true);
        g.pose().popPose();
        return true;
    };
}

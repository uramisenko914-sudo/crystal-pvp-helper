package com.crystalpvp.helper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class InventoryHelper {
    private static final int HOTBAR_SIZE = 9;

    private InventoryHelper() {
    }

    /**
     * Finds the first hotbar slot (0-8) containing the specified item, or -1 if not found.
     */
    public static int findHotbarSlot(LocalPlayer player, Item targetItem) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.is(targetItem)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Finds a safe hotbar slot to detonate a charged Respawn Anchor:
     * prefers Totem of Undying, falls back to any non-glowstone slot.
     */
    public static int findDetonateSlot(LocalPlayer player) {
        int totemSlot = findHotbarSlot(player, Items.TOTEM_OF_UNDYING);
        if (totemSlot != -1) {
            return totemSlot;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < HOTBAR_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(Items.GLOWSTONE)) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Switches the selected hotbar slot on the client and immediately notifies the server
     * so actions in the same tick use the newly selected item.
     */
    public static void selectHotbarSlot(Minecraft client, LocalPlayer player, int slot) {
        if (slot < 0 || slot >= HOTBAR_SIZE) {
            return;
        }
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedSlot() != slot) {
            inventory.setSelectedSlot(slot);
            if (client.getConnection() != null) {
                client.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
            }
        }
    }
}

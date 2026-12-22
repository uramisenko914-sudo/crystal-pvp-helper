package com.crystalpvp.helper;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

public class CrystalPvpHelperClient implements ClientModInitializer {
    public static final String MOD_ID = "crystalpvphelper";

    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main")
    );

    private static KeyMapping toggleCrystalKey;
    private static KeyMapping toggleAnchorKey;

    private CrystalPvpConfig config;
    private AutoCrystalModule autoCrystal;
    private AutoAnchorModule autoAnchor;

    @Override
    public void onInitializeClient() {
        this.config = CrystalPvpConfig.load();
        this.autoCrystal = new AutoCrystalModule(config);
        this.autoAnchor = new AutoAnchorModule(config);

        toggleCrystalKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.crystalpvphelper.toggle_crystal",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_G,
                KEY_CATEGORY
        ));

        toggleAnchorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.crystalpvphelper.toggle_anchor",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_H,
                KEY_CATEGORY
        ));

        // Track sword hits to trigger Crystal spam on nearby obsidian
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (level.isClientSide() && player.getItemInHand(hand).is(ItemTags.SWORDS)) {
                autoCrystal.onSwordAttack(entity);
            }
            return InteractionResult.PASS;
        });

        // Track obsidian placement (AutoCrystal) and respawn anchor placement (AutoAnchor)
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (!level.isClientSide()) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            BlockPos clickedPos = hitResult.getBlockPos();
            BlockState clickedState = level.getBlockState(clickedPos);
            BlockPos placedPos = clickedState.canBeReplaced()
                    ? clickedPos
                    : clickedPos.relative(hitResult.getDirection());

            if (held.is(Items.OBSIDIAN)) {
                autoCrystal.onObsidianPlaced(placedPos);
            } else if (held.is(Items.RESPAWN_ANCHOR)) {
                autoAnchor.onAnchorPlaced(placedPos);
            }
            return InteractionResult.PASS;
        });

        // Main client tick loop
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            handleKeybinds(client);
            autoCrystal.onClientTick(client);
            autoAnchor.onClientTick(client);
        });
    }

    private void handleKeybinds(Minecraft client) {
        if (client.player == null) {
            return;
        }
        while (toggleCrystalKey.consumeClick()) {
            config.autoCrystalEnabled = !config.autoCrystalEnabled;
            config.save();
            String status = config.autoCrystalEnabled ? "§aВКЛ" : "§cВЫКЛ";
            client.player.displayClientMessage(
                    Component.literal("§7[CrystalPvP] §fАвто-Кристалл: " + status),
                    true
            );
        }
        while (toggleAnchorKey.consumeClick()) {
            config.autoAnchorEnabled = !config.autoAnchorEnabled;
            config.save();
            String status = config.autoAnchorEnabled ? "§aВКЛ" : "§cВЫКЛ";
            client.player.displayClientMessage(
                    Component.literal("§7[CrystalPvP] §fАвто-Якорь: " + status),
                    true
            );
        }
    }
}

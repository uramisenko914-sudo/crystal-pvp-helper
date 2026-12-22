package com.crystalpvp.helper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AutoAnchorModule {
    private enum Stage {
        CHARGE_WITH_GLOWSTONE,
        DETONATE_WITH_TOTEM
    }

    private final CrystalPvpConfig config;

    private BlockPos pendingAnchorPos = null;
    private Stage stage = null;
    private int delayTicks = 0;
    private int ticksAlive = 0;

    public AutoAnchorModule(CrystalPvpConfig config) {
        this.config = config;
    }

    /**
     * Called right when the player places a Respawn Anchor.
     */
    public void onAnchorPlaced(BlockPos anchorPos) {
        if (!config.autoAnchorEnabled) {
            return;
        }
        this.pendingAnchorPos = anchorPos.immutable();
        this.stage = Stage.CHARGE_WITH_GLOWSTONE;
        this.delayTicks = 0;
        this.ticksAlive = 0;
    }

    public void onClientTick(Minecraft client) {
        if (!config.autoAnchorEnabled || pendingAnchorPos == null || stage == null) {
            return;
        }

        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        MultiPlayerGameMode gameMode = client.gameMode;
        if (player == null || level == null || gameMode == null) {
            reset();
            return;
        }

        ticksAlive++;
        if (ticksAlive > 20) {
            reset();
            return;
        }

        double maxRangeSq = config.anchorRange * config.anchorRange;
        if (player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pendingAnchorPos)) > maxRangeSq) {
            reset();
            return;
        }

        BlockState state = level.getBlockState(pendingAnchorPos);
        if (!state.is(Blocks.RESPAWN_ANCHOR)) {
            // Wait up to a few ticks for block placement to register, otherwise abort
            if (ticksAlive > 5) {
                reset();
            }
            return;
        }

        if (delayTicks > 0) {
            delayTicks--;
            return;
        }

        BlockHitResult hitResult = new BlockHitResult(
                Vec3.atCenterOf(pendingAnchorPos),
                Direction.UP,
                pendingAnchorPos,
                false
        );

        int charge = state.getValue(RespawnAnchorBlock.CHARGE);

        if (stage == Stage.CHARGE_WITH_GLOWSTONE) {
            if (charge == 0) {
                int glowstoneSlot = InventoryHelper.findHotbarSlot(player, Items.GLOWSTONE);
                if (glowstoneSlot == -1) {
                    reset();
                    return;
                }
                InventoryHelper.selectHotbarSlot(client, player, glowstoneSlot);
                gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
                player.swing(InteractionHand.MAIN_HAND);
            }

            stage = Stage.DETONATE_WITH_TOTEM;
            if (config.anchorDetonateDelayTicks > 0) {
                delayTicks = config.anchorDetonateDelayTicks;
                return;
            }
            // If delay == 0, fall through to detonate immediately in the same tick
        }

        if (stage == Stage.DETONATE_WITH_TOTEM) {
            int totemSlot = InventoryHelper.findDetonateSlot(player);
            if (totemSlot == -1) {
                reset();
                return;
            }
            // Switch to Totem of Undying (or fallback non-glowstone slot) and right-click anchor
            InventoryHelper.selectHotbarSlot(client, player, totemSlot);
            gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
            player.swing(InteractionHand.MAIN_HAND);
            reset();
        }
    }

    private void reset() {
        pendingAnchorPos = null;
        stage = null;
        delayTicks = 0;
        ticksAlive = 0;
    }
}

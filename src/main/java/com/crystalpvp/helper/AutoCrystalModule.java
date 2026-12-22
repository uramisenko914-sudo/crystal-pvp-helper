package com.crystalpvp.helper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public class AutoCrystalModule {
    private final CrystalPvpConfig config;

    private BlockPos trackedObsidianPos = null;
    private Vec3 lastTargetPos = null;
    private int burstTicksRemaining = 0;
    private int placeCooldown = 0;
    private int breakCooldown = 0;

    public AutoCrystalModule(CrystalPvpConfig config) {
        this.config = config;
    }

    /**
     * Called when the player places Obsidian.
     */
    public void onObsidianPlaced(BlockPos placedPos) {
        if (!config.autoCrystalEnabled) {
            return;
        }
        this.trackedObsidianPos = placedPos.immutable();
        this.burstTicksRemaining = config.crystalBurstTicks;
    }

    /**
     * Called when the player attacks an entity with a sword.
     */
    public void onSwordAttack(Entity target) {
        if (!config.autoCrystalEnabled) {
            return;
        }
        this.lastTargetPos = target.position();
        this.burstTicksRemaining = config.crystalBurstTicks;
    }

    public void onClientTick(Minecraft client) {
        if (!config.autoCrystalEnabled) {
            return;
        }
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        MultiPlayerGameMode gameMode = client.gameMode;
        if (player == null || level == null || gameMode == null || client.screen != null) {
            return;
        }

        if (placeCooldown > 0) {
            placeCooldown--;
        }
        if (breakCooldown > 0) {
            breakCooldown--;
        }

        // Keep burst alive while actively swinging/holding attack with a sword
        if (player.getMainHandItem().is(ItemTags.SWORDS) && client.options.keyAttack.isDown()) {
            burstTicksRemaining = Math.max(burstTicksRemaining, 10);
        }

        if (burstTicksRemaining <= 0) {
            return;
        }
        burstTicksRemaining--;

        double range = config.crystalRange;
        double rangeSq = range * range;

        // 1. Break any nearby End Crystal on our tracked obsidian or within reach
        if (breakCooldown <= 0) {
            EndCrystal crystal = findBestCrystalToBreak(level, player, rangeSq);
            if (crystal != null) {
                gameMode.attack(player, crystal);
                player.swing(InteractionHand.MAIN_HAND);
                breakCooldown = config.crystalBreakDelayTicks;
            }
        }

        // 2. Place a new End Crystal on tracked (or nearest valid) obsidian/bedrock
        if (placeCooldown <= 0) {
            BlockPos basePos = resolveCrystalBase(level, player, rangeSq);
            if (basePos != null && canPlaceCrystalOn(level, basePos)) {
                int crystalSlot = InventoryHelper.findHotbarSlot(player, Items.END_CRYSTAL);
                if (crystalSlot != -1) {
                    int previousSlot = player.getInventory().getSelectedSlot();
                    InventoryHelper.selectHotbarSlot(client, player, crystalSlot);

                    Vec3 hitVec = Vec3.atCenterOf(basePos).add(0.0, 0.5, 0.0);
                    BlockHitResult hitResult = new BlockHitResult(hitVec, Direction.UP, basePos, false);
                    gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hitResult);
                    player.swing(InteractionHand.MAIN_HAND);

                    if (config.returnToSwordAfterCrystal && previousSlot != crystalSlot) {
                        InventoryHelper.selectHotbarSlot(client, player, previousSlot);
                    }
                    placeCooldown = config.crystalPlaceDelayTicks;
                }
            }
        }
    }

    private EndCrystal findBestCrystalToBreak(ClientLevel level, LocalPlayer player, double rangeSq) {
        AABB searchBox = player.getBoundingBox().inflate(config.crystalRange);
        List<EndCrystal> crystals = level.getEntitiesOfClass(EndCrystal.class, searchBox,
                crystal -> crystal.isAlive() && player.distanceToSqr(crystal) <= rangeSq);
        if (crystals.isEmpty()) {
            return null;
        }
        // Prioritize crystal directly on our tracked obsidian
        if (trackedObsidianPos != null) {
            BlockPos above = trackedObsidianPos.above();
            for (EndCrystal crystal : crystals) {
                if (crystal.blockPosition().equals(above)) {
                    return crystal;
                }
            }
        }
        Vec3 ref = lastTargetPos != null ? lastTargetPos : player.position();
        return crystals.stream()
                .min(Comparator.comparingDouble(c -> c.position().distanceToSqr(ref)))
                .orElse(null);
    }

    private BlockPos resolveCrystalBase(ClientLevel level, LocalPlayer player, double rangeSq) {
        if (trackedObsidianPos != null
                && isCrystalBaseBlock(level.getBlockState(trackedObsidianPos))
                && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(trackedObsidianPos)) <= rangeSq) {
            return trackedObsidianPos;
        }

        // Scan nearby blocks for obsidian/bedrock if tracked block is gone or out of range
        int radius = (int) Math.ceil(config.crystalRange);
        BlockPos origin = player.blockPosition();
        Vec3 eyePos = player.getEyePosition();
        Vec3 priorityPos = lastTargetPos != null ? lastTargetPos : player.position();

        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    Vec3 center = Vec3.atCenterOf(candidate);
                    if (eyePos.distanceToSqr(center) > rangeSq) {
                        continue;
                    }
                    if (!isCrystalBaseBlock(level.getBlockState(candidate))) {
                        continue;
                    }
                    if (!canPlaceCrystalOn(level, candidate)) {
                        continue;
                    }
                    double score = center.distanceToSqr(priorityPos);
                    if (score < bestScore) {
                        bestScore = score;
                        best = candidate.immutable();
                    }
                }
            }
        }

        if (best != null) {
            trackedObsidianPos = best;
        }
        return best;
    }

    private boolean isCrystalBaseBlock(BlockState state) {
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.BEDROCK);
    }

    private boolean canPlaceCrystalOn(ClientLevel level, BlockPos basePos) {
        BlockPos above = basePos.above();
        if (!level.isEmptyBlock(above)) {
            return false;
        }
        AABB crystalBox = new AABB(
                above.getX(), above.getY(), above.getZ(),
                above.getX() + 1.0, above.getY() + 2.0, above.getZ() + 1.0
        );
        return level.getEntities(null, crystalBox).isEmpty();
    }
}

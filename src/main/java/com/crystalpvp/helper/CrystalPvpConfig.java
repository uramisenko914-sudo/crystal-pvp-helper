package com.crystalpvp.helper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class CrystalPvpConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("crystalpvphelper.json");

    public boolean autoCrystalEnabled = true;
    public boolean autoAnchorEnabled = true;

    /**
     * Maximum reach distance (in blocks) for placing and breaking End Crystals.
     */
    public double crystalRange = 4.5;

    /**
     * Delay in ticks between placing consecutive End Crystals (1 tick = 50 ms).
     */
    public int crystalPlaceDelayTicks = 1;

    /**
     * Delay in ticks between breaking consecutive End Crystals (1 tick = 50 ms).
     */
    public int crystalBreakDelayTicks = 1;

    /**
     * How many ticks the crystal burst stays active after hitting with a sword or placing obsidian.
     */
    public int crystalBurstTicks = 40;

    /**
     * If true, switches back to the previous slot (e.g., sword) immediately after placing a crystal.
     */
    public boolean returnToSwordAfterCrystal = true;

    /**
     * Delay in ticks after placing the Respawn Anchor before charging it with Glowstone (1 tick = 50 ms).
     */
    public int anchorChargeDelayTicks = 3;

    /**
     * Delay in ticks between charging the Respawn Anchor with Glowstone and detonating with Totem (1 tick = 50 ms).
     */
    public int anchorDetonateDelayTicks = 3;

    /**
     * Maximum reach distance (in blocks) for AutoAnchor interactions.
     */
    public double anchorRange = 4.5;

    public static CrystalPvpConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                CrystalPvpConfig loaded = GSON.fromJson(reader, CrystalPvpConfig.class);
                if (loaded != null) {
                    return loaded;
                }
            } catch (IOException ignored) {
            }
        }
        CrystalPvpConfig defaults = new CrystalPvpConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException ignored) {
        }
    }
}

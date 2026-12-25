package com.colorfloor;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.DefaultPermissions;

public class ColorFloorMod implements ModInitializer {
    public static final String MOD_ID = "colorfloor";

    @Override
    public void onInitialize() {
        ModConfig.load();

        PayloadTypeRegistry.playS2C().register(ModPayloads.HudSyncPayload.ID, ModPayloads.HudSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ModPayloads.ConfigSyncPayload.ID, ModPayloads.ConfigSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ModPayloads.ConfigUpdatePayload.ID, ModPayloads.ConfigUpdatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ModPayloads.SkipRoundPayload.ID, ModPayloads.SkipRoundPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.ConfigUpdatePayload.ID, (payload, context) -> {
            context.server().execute(() -> {
                if (!context.server().isSingleplayer()
                        && !context.player().getPermissions().hasPermission(DefaultPermissions.ADMINS)) {
                    return;
                }
                ModConfig.enabled = payload.enabled();
                ModConfig.roundSeconds = ModConfig.clamp(payload.roundSeconds(), 10, 300);
                ModConfig.restoreSeconds = ModConfig.clamp(payload.restoreSeconds(), 3, 60);
                ModConfig.radius = ModConfig.clamp(payload.radius(), 8, 48);
                ModConfig.onlyNearbyColors = payload.onlyNearbyColors();
                ModConfig.save();
                GameManager.onConfigUpdated(context.server());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ModPayloads.SkipRoundPayload.ID, (payload, context) -> {
            context.server().execute(() -> {
                if (!context.server().isSingleplayer()
                        && !context.player().getPermissions().hasPermission(DefaultPermissions.ADMINS)) {
                    return;
                }
                GameManager.skipRound(context.server());
            });
        });

        ServerLifecycleEvents.SERVER_STARTED.register(GameManager::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(GameManager::onServerStopping);
        ServerTickEvents.END_SERVER_TICK.register(GameManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                GameManager.onPlayerJoin(server, handler.getPlayer()));
    }
}

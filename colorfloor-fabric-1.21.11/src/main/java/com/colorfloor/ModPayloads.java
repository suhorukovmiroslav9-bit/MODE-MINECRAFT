package com.colorfloor;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public class ModPayloads {

    public record HudSyncPayload(boolean enabled, int phase, int colorIndex, int ticksRemaining) implements CustomPayload {
        public static final CustomPayload.Id<HudSyncPayload> ID =
                new CustomPayload.Id<>(Identifier.of(ColorFloorMod.MOD_ID, "hud_sync"));

        public static final PacketCodec<RegistryByteBuf, HudSyncPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, HudSyncPayload::enabled,
                PacketCodecs.VAR_INT, HudSyncPayload::phase,
                PacketCodecs.VAR_INT, HudSyncPayload::colorIndex,
                PacketCodecs.VAR_INT, HudSyncPayload::ticksRemaining,
                HudSyncPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ConfigSyncPayload(boolean enabled, int roundSeconds, int restoreSeconds, int radius, boolean onlyNearbyColors) implements CustomPayload {
        public static final CustomPayload.Id<ConfigSyncPayload> ID =
                new CustomPayload.Id<>(Identifier.of(ColorFloorMod.MOD_ID, "config_sync"));

        public static final PacketCodec<RegistryByteBuf, ConfigSyncPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, ConfigSyncPayload::enabled,
                PacketCodecs.VAR_INT, ConfigSyncPayload::roundSeconds,
                PacketCodecs.VAR_INT, ConfigSyncPayload::restoreSeconds,
                PacketCodecs.VAR_INT, ConfigSyncPayload::radius,
                PacketCodecs.BOOL, ConfigSyncPayload::onlyNearbyColors,
                ConfigSyncPayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ConfigUpdatePayload(boolean enabled, int roundSeconds, int restoreSeconds, int radius, boolean onlyNearbyColors) implements CustomPayload {
        public static final CustomPayload.Id<ConfigUpdatePayload> ID =
                new CustomPayload.Id<>(Identifier.of(ColorFloorMod.MOD_ID, "config_update"));

        public static final PacketCodec<RegistryByteBuf, ConfigUpdatePayload> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, ConfigUpdatePayload::enabled,
                PacketCodecs.VAR_INT, ConfigUpdatePayload::roundSeconds,
                PacketCodecs.VAR_INT, ConfigUpdatePayload::restoreSeconds,
                PacketCodecs.VAR_INT, ConfigUpdatePayload::radius,
                PacketCodecs.BOOL, ConfigUpdatePayload::onlyNearbyColors,
                ConfigUpdatePayload::new
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record SkipRoundPayload() implements CustomPayload {
        public static final CustomPayload.Id<SkipRoundPayload> ID =
                new CustomPayload.Id<>(Identifier.of(ColorFloorMod.MOD_ID, "skip_round"));

        public static final PacketCodec<RegistryByteBuf, SkipRoundPayload> CODEC =
                PacketCodec.unit(new SkipRoundPayload());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}

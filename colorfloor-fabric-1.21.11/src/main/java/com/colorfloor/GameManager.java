package com.colorfloor;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.NbtReadView;
import net.minecraft.util.Clearable;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;

import java.util.*;

public class GameManager {
    public static final int PHASE_FIND_COLOR = 0;
    public static final int PHASE_RESTORE_WAIT = 1;

    private static int phase = PHASE_FIND_COLOR;
    private static int ticksRemaining = 60 * 20;
    private static ColorCategory currentColor = ColorCategory.YELLOW;
    private static boolean needsInitialColor = true;
    private static final Random RANDOM = new Random();

    private static final List<SavedBlock> SAVED_BLOCKS = new ArrayList<>();

    private record SavedBlock(RegistryKey<World> worldKey, BlockPos pos, BlockState state, NbtCompound blockEntityNbt) {}

    public static void onServerStarted(MinecraftServer server) {
        SAVED_BLOCKS.clear();
        phase = PHASE_FIND_COLOR;
        ticksRemaining = ModConfig.roundSeconds * 20;
        needsInitialColor = true;
    }

    public static void onServerStopping(MinecraftServer server) {
        if (!SAVED_BLOCKS.isEmpty()) {
            restoreBlocks(server, false);
        }
        phase = PHASE_FIND_COLOR;
        ticksRemaining = ModConfig.roundSeconds * 20;
        needsInitialColor = true;
    }

    public static void onPlayerJoin(MinecraftServer server, ServerPlayerEntity player) {
        if (needsInitialColor) {
            pickNextColor(server);
            needsInitialColor = false;
            ticksRemaining = ModConfig.roundSeconds * 20;
        }
        syncConfigToPlayer(player);
        syncHudAll(server);
    }

    public static void onConfigUpdated(MinecraftServer server) {
        if (!ModConfig.enabled && phase == PHASE_RESTORE_WAIT) {
            restoreBlocks(server, true);
            phase = PHASE_FIND_COLOR;
        }
        if (phase == PHASE_FIND_COLOR && ticksRemaining > ModConfig.roundSeconds * 20) {
            ticksRemaining = ModConfig.roundSeconds * 20;
        }
        syncConfigAll(server);
        syncHudAll(server);
    }

    public static void skipRound(MinecraftServer server) {
        if (phase == PHASE_RESTORE_WAIT) {
            restoreBlocks(server, true);
        }
        pickNextColor(server);
        needsInitialColor = false;
        phase = PHASE_FIND_COLOR;
        ticksRemaining = ModConfig.roundSeconds * 20;
        syncHudAll(server);
    }

    public static void tick(MinecraftServer server) {
        if (server.getPlayerManager().getPlayerList().isEmpty()) {
            return;
        }

        if (needsInitialColor) {
            pickNextColor(server);
            needsInitialColor = false;
            ticksRemaining = ModConfig.roundSeconds * 20;
            syncHudAll(server);
        }

        if (!ModConfig.enabled) {
            if (server.getTicks() % 20 == 0) {
                syncHudAll(server);
            }
            return;
        }

        ticksRemaining--;

        if (phase == PHASE_FIND_COLOR && ticksRemaining > 0 && ticksRemaining <= 100 && ticksRemaining % 20 == 0) {
            float pitch = (ticksRemaining <= 60) ? 1.3f : 0.9f;
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                player.getEntityWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.MASTER, 0.8f, pitch);
            }
        }

        if (ticksRemaining <= 0) {
            if (phase == PHASE_FIND_COLOR) {
                removeNonMatchingBlocks(server);
                phase = PHASE_RESTORE_WAIT;
                ticksRemaining = ModConfig.restoreSeconds * 20;
            } else {
                restoreBlocks(server, true);
                pickNextColor(server);
                phase = PHASE_FIND_COLOR;
                ticksRemaining = ModConfig.roundSeconds * 20;
            }
            syncHudAll(server);
        } else if (ticksRemaining % 5 == 0) {
            syncHudAll(server);
        }
    }

    private static void removeNonMatchingBlocks(MinecraftServer server) {
        if (!SAVED_BLOCKS.isEmpty()) {
            restoreBlocks(server, true);
        }

        int radius = ModConfig.radius;
        int radiusSq = radius * radius;
        int setFlags = Block.FORCE_STATE | Block.SKIP_DROPS;

        Map<RegistryKey<World>, Set<Long>> visitedByWorld = new HashMap<>();
        Map<ServerWorld, Set<WorldChunk>> dirtyChunksByWorld = new HashMap<>();

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator()) continue;

            ServerWorld world = player.getEntityWorld();
            BlockPos center = player.getBlockPos();
            int minY = world.getBottomY();
            int maxY = Math.min(world.getTopYInclusive(), center.getY() + 24);

            Set<Long> visited = visitedByWorld.computeIfAbsent(world.getRegistryKey(), k -> new HashSet<>());
            Set<WorldChunk> dirtyChunks = dirtyChunksByWorld.computeIfAbsent(world, k -> new HashSet<>());

            int minCx = (center.getX() - radius) >> 4;
            int maxCx = (center.getX() + radius) >> 4;
            int minCz = (center.getZ() - radius) >> 4;
            int maxCz = (center.getZ() + radius) >> 4;

            BlockPos.Mutable mutable = new BlockPos.Mutable();

            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int cz = minCz; cz <= maxCz; cz++) {
                    if (!world.getChunkManager().isChunkLoaded(cx, cz)) continue;

                    WorldChunk chunk = world.getChunk(cx, cz);
                    boolean chunkModified = false;
                    int baseX = cx << 4;
                    int baseZ = cz << 4;

                    for (int lx = 0; lx < 16; lx++) {
                        int x = baseX + lx;
                        int dx = x - center.getX();
                        int dxSq = dx * dx;
                        if (dxSq > radiusSq) continue;

                        for (int lz = 0; lz < 16; lz++) {
                            int z = baseZ + lz;
                            int dz = z - center.getZ();
                            if (dxSq + dz * dz > radiusSq) continue;

                            int surfaceY = chunk.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, lx, lz);
                            int colMaxY = Math.min(maxY, surfaceY + 1);

                            for (int y = minY; y <= colMaxY; y++) {
                                mutable.set(x, y, z);
                                if (!visited.add(mutable.asLong())) continue;

                                BlockState state = chunk.getBlockState(mutable);
                                if (state.isAir()) continue;

                                ColorCategory blockColor = ColorCategory.fromBlock(world, mutable, state);
                                if (blockColor == currentColor) {
                                    continue;
                                }

                                BlockPos immutablePos = mutable.toImmutable();
                                NbtCompound beNbt = null;
                                BlockEntity be = world.getBlockEntity(immutablePos);
                                if (be != null) {
                                    beNbt = be.createNbtWithIdentifyingData(world.getRegistryManager());
                                    Clearable.clear(be);
                                    world.removeBlockEntity(immutablePos);
                                }

                                SAVED_BLOCKS.add(new SavedBlock(world.getRegistryKey(), immutablePos, state, beNbt));
                                world.setBlockState(immutablePos, Blocks.AIR.getDefaultState(), setFlags);
                                chunkModified = true;
                            }
                        }
                    }

                    if (chunkModified) {
                        dirtyChunks.add(chunk);
                    }
                }
            }

            world.playSound(null, center, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.MASTER, 0.7f, 1.2f);
        }

        resyncChunks(server, dirtyChunksByWorld, true);
    }

    private static void restoreBlocks(MinecraftServer server, boolean sendPackets) {
        if (SAVED_BLOCKS.isEmpty()) return;

        int setFlags = Block.FORCE_STATE | Block.SKIP_DROPS;
        Map<ServerWorld, Set<WorldChunk>> dirtyChunksByWorld = new HashMap<>();

        for (SavedBlock saved : SAVED_BLOCKS) {
            ServerWorld world = server.getWorld(saved.worldKey());
            if (world == null) continue;

            world.setBlockState(saved.pos(), saved.state(), setFlags);

            if (saved.blockEntityNbt() != null) {
                BlockEntity be = world.getBlockEntity(saved.pos());
                if (be != null) {
                    be.read(NbtReadView.create(ErrorReporter.EMPTY, world.getRegistryManager(), saved.blockEntityNbt()));
                    be.markDirty();
                }
            }

            WorldChunk chunk = world.getChunk(saved.pos().getX() >> 4, saved.pos().getZ() >> 4);
            dirtyChunksByWorld.computeIfAbsent(world, k -> new HashSet<>()).add(chunk);
        }
        SAVED_BLOCKS.clear();

        resyncChunks(server, dirtyChunksByWorld, sendPackets);

        if (sendPackets) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                player.getEntityWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.MASTER, 0.8f, 1.0f);
            }
        }
    }

    private static void resyncChunks(MinecraftServer server, Map<ServerWorld, Set<WorldChunk>> dirtyChunksByWorld, boolean sendPackets) {
        int viewDist = server.getPlayerManager().getViewDistance() + 2;

        for (Map.Entry<ServerWorld, Set<WorldChunk>> entry : dirtyChunksByWorld.entrySet()) {
            ServerWorld world = entry.getKey();
            for (WorldChunk chunk : entry.getValue()) {
                chunk.markNeedsSaving();
                if (!sendPackets) continue;

                ChunkDataS2CPacket packet = new ChunkDataS2CPacket(chunk, world.getChunkManager().getLightingProvider(), null, null);
                int cx = chunk.getPos().x;
                int cz = chunk.getPos().z;

                for (ServerPlayerEntity player : world.getPlayers()) {
                    int dist = Math.max(Math.abs(player.getChunkPos().x - cx), Math.abs(player.getChunkPos().z - cz));
                    if (dist <= viewDist) {
                        player.networkHandler.sendPacket(packet);
                    }
                }
            }
        }
    }

    private static void pickNextColor(MinecraftServer server) {
        if (!ModConfig.onlyNearbyColors) {
            pickRandomDifferentColor(Arrays.asList(ColorCategory.values()));
            return;
        }

        Set<ColorCategory> standableColors = new HashSet<>();
        Set<ColorCategory> anySolidColors = new HashSet<>();
        int scanRadius = Math.min(ModConfig.radius, 20);

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.isSpectator()) continue;
            ServerWorld world = player.getEntityWorld();
            BlockPos center = player.getBlockPos();
            BlockPos.Mutable mutable = new BlockPos.Mutable();
            BlockPos.Mutable above = new BlockPos.Mutable();

            for (int dx = -scanRadius; dx <= scanRadius; dx += 2) {
                for (int dz = -scanRadius; dz <= scanRadius; dz += 2) {
                    for (int dy = -6; dy <= 8; dy++) {
                        int x = center.getX() + dx;
                        int y = center.getY() + dy;
                        int z = center.getZ() + dz;
                        mutable.set(x, y, z);

                        BlockState state = world.getBlockState(mutable);
                        if (state.isAir()) continue;
                        if (state.getCollisionShape(world, mutable).isEmpty() && state.getFluidState().isEmpty()) {
                            continue;
                        }

                        ColorCategory cat = ColorCategory.fromBlock(world, mutable, state);
                        if (cat == null) continue;

                        anySolidColors.add(cat);
                        above.set(x, y + 1, z);
                        if (world.getBlockState(above).getCollisionShape(world, above).isEmpty()) {
                            standableColors.add(cat);
                        }
                    }
                }
            }
        }

        if (!standableColors.isEmpty()) {
            pickRandomDifferentColor(new ArrayList<>(standableColors));
        } else if (!anySolidColors.isEmpty()) {
            pickRandomDifferentColor(new ArrayList<>(anySolidColors));
        } else {
            pickRandomDifferentColor(Arrays.asList(ColorCategory.values()));
        }
    }

    private static void pickRandomDifferentColor(List<ColorCategory> candidates) {
        if (candidates.size() > 1 && !needsInitialColor) {
            List<ColorCategory> filtered = new ArrayList<>();
            for (ColorCategory c : candidates) {
                if (c != currentColor) filtered.add(c);
            }
            if (!filtered.isEmpty()) {
                currentColor = filtered.get(RANDOM.nextInt(filtered.size()));
                return;
            }
        }
        currentColor = candidates.get(RANDOM.nextInt(candidates.size()));
    }

    public static void syncHudAll(MinecraftServer server) {
        ModPayloads.HudSyncPayload payload = new ModPayloads.HudSyncPayload(
                ModConfig.enabled,
                phase,
                currentColor.ordinal(),
                Math.max(0, ticksRemaining)
        );
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void syncConfigAll(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            syncConfigToPlayer(player);
        }
    }

    public static void syncConfigToPlayer(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, new ModPayloads.ConfigSyncPayload(
                ModConfig.enabled,
                ModConfig.roundSeconds,
                ModConfig.restoreSeconds,
                ModConfig.radius,
                ModConfig.onlyNearbyColors
        ));
    }
}

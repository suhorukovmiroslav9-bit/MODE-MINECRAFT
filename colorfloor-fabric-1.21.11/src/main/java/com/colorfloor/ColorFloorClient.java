package com.colorfloor;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public class ColorFloorClient implements ClientModInitializer {
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of(ColorFloorMod.MOD_ID, "main"));

    private static KeyBinding openConfigKey;

    private static boolean hudEnabled = true;
    private static int hudPhase = GameManager.PHASE_FIND_COLOR;
    private static int hudColorIndex = ColorCategory.YELLOW.ordinal();
    private static int hudTicksRemaining = 60 * 20;

    @Override
    public void onInitializeClient() {
        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.colorfloor.config",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                CATEGORY
        ));

        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.HudSyncPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                hudEnabled = payload.enabled();
                hudPhase = payload.phase();
                hudColorIndex = payload.colorIndex();
                hudTicksRemaining = payload.ticksRemaining();
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.ConfigSyncPayload.ID, (payload, context) -> {
            context.client().execute(() -> {
                ModConfig.enabled = payload.enabled();
                ModConfig.roundSeconds = payload.roundSeconds();
                ModConfig.restoreSeconds = payload.restoreSeconds();
                ModConfig.radius = payload.radius();
                ModConfig.onlyNearbyColors = payload.onlyNearbyColors();
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openConfigKey.wasPressed()) {
                client.setScreen(new ConfigScreen());
            }
        });

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.of(ColorFloorMod.MOD_ID, "hud"),
                (drawContext, tickCounter) -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client.player == null || client.world == null || client.options.hudHidden || !hudEnabled) return;

                    ColorCategory[] colors = ColorCategory.values();
                    ColorCategory targetColor = colors[ModConfig.clamp(hudColorIndex, 0, colors.length - 1)];

                    int seconds = (int) Math.ceil(hudTicksRemaining / 20.0);
                    int mins = seconds / 60;
                    int secs = seconds % 60;
                    String timeStr = String.format("%02d:%02d", mins, secs);

                    String mainLabel = (hudPhase == GameManager.PHASE_FIND_COLOR)
                            ? "Встань на: " + targetColor.displayName + "  |  " + timeStr
                            : "Возврат блоков: " + timeStr;

                    ColorCategory standingColor = getStandingBlockColor(client);
                    boolean isSafe = (hudPhase == GameManager.PHASE_FIND_COLOR) && (standingColor == targetColor);

                    String subLabel;
                    int subColor;
                    if (hudPhase == GameManager.PHASE_RESTORE_WAIT) {
                        subLabel = "Держись!";
                        subColor = 0xFFFF7777;
                    } else if (isSafe) {
                        subLabel = "БЕЗОПАСНО";
                        subColor = 0xFF55FF55;
                    } else {
                        subLabel = "Под тобой: " + (standingColor != null ? standingColor.displayName : "Воздух");
                        subColor = (seconds <= 10) ? 0xFFFF5555 : 0xFFCCCCCC;
                    }

                    int mainWidth = client.textRenderer.getWidth(mainLabel);
                    int subWidth = client.textRenderer.getWidth(subLabel);
                    int boxWidth = Math.max(mainWidth + 28, subWidth + 16);
                    int boxHeight = 34;
                    int x = (drawContext.getScaledWindowWidth() - boxWidth) / 2;
                    int y = 8;

                    int borderColor = isSafe ? 0xFF55FF55 : ((hudPhase == GameManager.PHASE_RESTORE_WAIT || seconds <= 5) ? 0xFFFF5555 : 0x88FFFFFF);
                    drawContext.fill(x - 1, y - 1, x + boxWidth + 1, y + boxHeight + 1, borderColor);
                    drawContext.fill(x, y, x + boxWidth, y + boxHeight, 0xBB000000);

                    int sqX = x + 6;
                    int sqY = y + 5;
                    drawContext.fill(sqX - 1, sqY - 1, sqX + 15, sqY + 15, 0xFFFFFFFF);
                    drawContext.fill(sqX, sqY, sqX + 14, sqY + 14, 0xFF000000 | targetColor.rgb);

                    int mainTextColor = (hudPhase == GameManager.PHASE_RESTORE_WAIT) ? 0xFFFF5555 : 0xFFFFFFFF;
                    drawContext.drawTextWithShadow(client.textRenderer, mainLabel, x + 25, y + 8, mainTextColor);

                    int subX = x + (boxWidth - subWidth) / 2;
                    drawContext.drawTextWithShadow(client.textRenderer, subLabel, subX, y + 22, subColor);
                }
        );
    }

    private static ColorCategory getStandingBlockColor(MinecraftClient client) {
        BlockPos feetPos = client.player.getBlockPos();
        BlockState feetState = client.world.getBlockState(feetPos);
        if (!feetState.getFluidState().isEmpty()) {
            return ColorCategory.fromBlock(client.world, feetPos, feetState);
        }

        BlockPos steppingPos = client.player.getSteppingPos();
        BlockState steppingState = client.world.getBlockState(steppingPos);
        if (!steppingState.isAir()) {
            return ColorCategory.fromBlock(client.world, steppingPos, steppingState);
        }

        BlockPos belowPos = feetPos.down();
        BlockState belowState = client.world.getBlockState(belowPos);
        if (!belowState.isAir()) {
            return ColorCategory.fromBlock(client.world, belowPos, belowState);
        }

        return null;
    }
}

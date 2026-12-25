package com.colorfloor;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

public class ConfigScreen extends Screen {
    private boolean enabled;
    private int roundSeconds;
    private int restoreSeconds;
    private int radius;
    private boolean onlyNearbyColors;

    public ConfigScreen() {
        super(Text.literal("Настройки Color Floor"));
        this.enabled = ModConfig.enabled;
        this.roundSeconds = ModConfig.roundSeconds;
        this.restoreSeconds = ModConfig.restoreSeconds;
        this.radius = ModConfig.radius;
        this.onlyNearbyColors = ModConfig.onlyNearbyColors;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = this.height / 2 - 86;
        int widgetWidth = 230;
        int leftX = centerX - widgetWidth / 2;

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Мод: " + (enabled ? "ВКЛ" : "ВЫКЛ")),
                button -> {
                    enabled = !enabled;
                    button.setMessage(Text.literal("Мод: " + (enabled ? "ВКЛ" : "ВЫКЛ")));
                }
        ).dimensions(leftX, startY, widgetWidth, 20).build());

        this.addDrawableChild(new SliderWidget(
                leftX, startY + 24, widgetWidth, 20,
                Text.literal("Время раунда: " + roundSeconds + " сек"),
                (roundSeconds - 10) / 290.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Время раунда: " + roundSeconds + " сек"));
            }

            @Override
            protected void applyValue() {
                roundSeconds = 10 + (int) Math.round(this.value * 290.0);
            }
        });

        this.addDrawableChild(new SliderWidget(
                leftX, startY + 48, widgetWidth, 20,
                Text.literal("Возврат блоков: " + restoreSeconds + " сек"),
                (restoreSeconds - 3) / 57.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Возврат блоков: " + restoreSeconds + " сек"));
            }

            @Override
            protected void applyValue() {
                restoreSeconds = 3 + (int) Math.round(this.value * 57.0);
            }
        });

        this.addDrawableChild(new SliderWidget(
                leftX, startY + 72, widgetWidth, 20,
                Text.literal("Радиус удаления: " + radius + " блоков"),
                (radius - 8) / 40.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Радиус удаления: " + radius + " блоков"));
            }

            @Override
            protected void applyValue() {
                radius = 8 + (int) Math.round(this.value * 40.0);
            }
        });

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Выбор цвета: " + (onlyNearbyColors ? "Рядом с игроком" : "Любой (хардкор)")),
                button -> {
                    onlyNearbyColors = !onlyNearbyColors;
                    button.setMessage(Text.literal("Выбор цвета: " + (onlyNearbyColors ? "Рядом с игроком" : "Любой (хардкор)")));
                }
        ).dimensions(leftX, startY + 96, widgetWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Сменить цвет сейчас"),
                button -> {
                    if (ClientPlayNetworking.canSend(ModPayloads.SkipRoundPayload.ID)) {
                        ClientPlayNetworking.send(new ModPayloads.SkipRoundPayload());
                    }
                    this.close();
                }
        ).dimensions(leftX, startY + 124, widgetWidth, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Сохранить и закрыть"),
                button -> {
                    ModConfig.enabled = enabled;
                    ModConfig.roundSeconds = roundSeconds;
                    ModConfig.restoreSeconds = restoreSeconds;
                    ModConfig.radius = radius;
                    ModConfig.onlyNearbyColors = onlyNearbyColors;
                    ModConfig.save();

                    if (ClientPlayNetworking.canSend(ModPayloads.ConfigUpdatePayload.ID)) {
                        ClientPlayNetworking.send(new ModPayloads.ConfigUpdatePayload(
                                enabled, roundSeconds, restoreSeconds, radius, onlyNearbyColors
                        ));
                    }
                    this.close();
                }
        ).dimensions(leftX, startY + 150, widgetWidth, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, this.height / 2 - 106, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return true;
    }
}

package com.colorfloor;

import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

public enum ColorCategory {
    WHITE("Белый", 0xFFFFFF),
    GRAY("Серый", 0x8E8E8E),
    BLACK("Чёрный", 0x222222),
    BROWN("Коричневый", 0x8B5A2B),
    RED("Красный", 0xE53935),
    ORANGE("Оранжевый", 0xFB8C00),
    YELLOW("Жёлтый", 0xFDD835),
    GREEN("Зелёный", 0x43A047),
    CYAN("Голубой", 0x29B6F6),
    BLUE("Синий", 0x1E88E5),
    PURPLE("Фиолетовый", 0x8E24AA),
    PINK("Розовый", 0xEC407A);

    public final String displayName;
    public final int rgb;

    ColorCategory(String displayName, int rgb) {
        this.displayName = displayName;
        this.rgb = rgb;
    }

    public static ColorCategory fromBlock(BlockView world, BlockPos pos, BlockState state) {
        if (state.isAir()) return null;
        MapColor mapColor = state.getMapColor(world, pos);
        if (mapColor == null || mapColor.id == 0) return null;
        return fromMapColor(mapColor);
    }

    public static ColorCategory fromMapColor(MapColor mapColor) {
        return switch (mapColor.id) {
            case 3, 8, 14, 36 -> WHITE;
            case 6, 9, 11, 21, 22, 43, 44, 59 -> GRAY;
            case 29, 51 -> BLACK;
            case 10, 13, 26, 34, 48, 60 -> BROWN;
            case 4, 28, 35, 50, 52, 54 -> RED;
            case 15, 37 -> ORANGE;
            case 2, 18, 30, 40 -> YELLOW;
            case 1, 7, 19, 27, 33, 41, 49, 61 -> GREEN;
            case 5, 17, 23, 31, 39, 45, 55, 56, 57, 58 -> CYAN;
            case 12, 25, 32, 47 -> BLUE;
            case 16, 24, 38, 46 -> PURPLE;
            case 20, 42, 53 -> PINK;
            default -> fromRgb(mapColor.color);
        };
    }

    public static ColorCategory fromRgb(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float v = max;
        float s = (max == 0) ? 0 : (delta / max);

        if (s < 0.16f) {
            if (v > 0.78f) return WHITE;
            if (v < 0.25f) return BLACK;
            return GRAY;
        }
        if (v < 0.20f) return BLACK;

        float h;
        if (delta == 0) {
            h = 0;
        } else if (max == r) {
            h = 60.0f * (((g - b) / delta) % 6.0f);
        } else if (max == g) {
            h = 60.0f * (((b - r) / delta) + 2.0f);
        } else {
            h = 60.0f * (((r - g) / delta) + 4.0f);
        }
        if (h < 0) h += 360.0f;

        if (h >= 15.0f && h < 48.0f && v < 0.62f) return BROWN;
        if (h < 15.0f || h >= 340.0f) return (v > 0.75f && s < 0.55f) ? PINK : RED;
        if (h < 42.0f) return ORANGE;
        if (h < 68.0f) return YELLOW;
        if (h < 165.0f) return GREEN;
        if (h < 220.0f) return CYAN;
        if (h < 260.0f) return BLUE;
        if (h < 305.0f) return PURPLE;
        return PINK;
    }
}

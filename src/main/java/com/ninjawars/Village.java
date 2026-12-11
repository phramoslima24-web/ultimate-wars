package com.ninjawars;

import net.minecraft.ChatFormatting;
import net.minecraft.util.RandomSource;

public enum Village {
    KONOHA("konoha", "Konohagakure", "Vila Oculta da Folha", ChatFormatting.GOLD, Element.FIRE, "Hokage", "Tsunade", 0x466E46,
            "konoha_headband_blue_helmet", "konoha_armor_chestplate", "konoha_armor_leggings", "ninja_boots_blue_boots",
            "minecraft:orange_terracotta", "minecraft:red_terracotta",
            new String[]{"Haruto", "Daichi", "Kenta", "Sora", "Renji", "Yuna", "Mizuki", "Aoi", "Shin", "Takumi"}),
    SUNA("suna", "Sunagakure", "Vila Oculta da Areia", ChatFormatting.YELLOW, Element.WIND, "Kazekage", "Gaara", 0xBEA064,
            "suna_headband_blue_helmet", "suna_armor_chestplate", "suna_armor_leggings", "ninja_boots_blue_boots",
            "minecraft:yellow_terracotta", "minecraft:smooth_sandstone",
            new String[]{"Kazan", "Sabaku", "Temar", "Yasha", "Reiko", "Omari", "Jiro", "Hana", "Riku", "Nagi"}),
    KIRI("kiri", "Kirigakure", "Vila Oculta da Névoa", ChatFormatting.AQUA, Element.WATER, "Mizukage", "Mei Terumi", 0x46647A,
            "kiri_headband_blue_helmet", "kiri_armor_chestplate", "kiri_armor_leggings", "ninja_boots_blue_boots",
            "minecraft:light_blue_terracotta", "minecraft:prismarine_bricks",
            new String[]{"Kiyoshi", "Tsubasa", "Ryota", "Miyu", "Hayate", "Umi", "Nobu", "Katsu", "Shiori", "Isamu"}),
    KUMO("kumo", "Kumogakure", "Vila Oculta da Nuvem", ChatFormatting.WHITE, Element.LIGHTNING, "Raikage", "A", 0xD2D2D7,
            "kumo_headband_white_helmet", "kumo_armor_chestplate", "kumo_armor_leggings", "ninja_boots_black_boots",
            "minecraft:white_terracotta", "minecraft:smooth_quartz",
            new String[]{"Raiden", "Kaminari", "Goro", "Tetsu", "Ryuji", "Akane", "Daigo", "Hibiki", "Masa", "Tora"}),
    IWA("iwa", "Iwagakure", "Vila Oculta da Pedra", ChatFormatting.RED, Element.EARTH, "Tsuchikage", "Onoki", 0x5A4B32,
            "iwa_headband_red_helmet", "iwa_armor_chestplate", "iwa_armor_leggings", "ninja_boots_black_boots",
            "minecraft:brown_terracotta", "minecraft:stone_bricks",
            new String[]{"Gantetsu", "Iwao", "Tsuchi", "Kenzo", "Bunta", "Gorou", "Shigeru", "Dai", "Mitsu", "Toru"});

    public enum Element { FIRE, WIND, WATER, LIGHTNING, EARTH }

    public final String id, fullName, description, kageTitle, kageName;
    public final ChatFormatting color;
    public final Element element;
    public final int rgb;
    public final String helmet, chest, legs, boots, wallBlock, roofBlock;
    private final String[] names;

    Village(String id, String fullName, String description, ChatFormatting color, Element element, String kageTitle, String kageName,
            int rgb, String helmet, String chest, String legs, String boots, String wallBlock, String roofBlock, String[] names) {
        this.id = id; this.fullName = fullName; this.description = description; this.color = color; this.element = element;
        this.kageTitle = kageTitle; this.kageName = kageName; this.rgb = rgb; this.helmet = helmet; this.chest = chest;
        this.legs = legs; this.boots = boots; this.wallBlock = wallBlock; this.roofBlock = roofBlock; this.names = names;
    }

    public String randomName(RandomSource r) { return names[r.nextInt(names.length)]; }

    public static Village byIndex(int i) {
        Village[] v = values();
        return v[Math.floorMod(i, v.length)];
    }

    public static Village byId(String s) {
        for (Village v : values()) if (v.id.equalsIgnoreCase(s)) return v;
        return null;
    }
}

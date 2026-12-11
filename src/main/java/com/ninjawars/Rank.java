package com.ninjawars;

import net.minecraft.util.RandomSource;

public enum Rank {
    STUDENT("Estudante da Academia", 12, 2, 0.26, 0, 0, 0, 0, 0, 1),
    GENIN("Genin", 20, 3, 0.28, 0, 60, 2, 15, 160, 2),
    CHUNIN("Chunin", 40, 5, 0.30, 2, 120, 3, 20, 140, 4),
    JONIN("Jonin", 70, 8, 0.32, 4, 200, 4, 25, 120, 6),
    SPECIAL_JONIN("Jonin Especial", 100, 10, 0.34, 6, 260, 5, 28, 100, 8),
    ANBU("ANBU", 130, 13, 0.37, 8, 300, 6, 30, 80, 10),
    KAGE("Kage", 400, 24, 0.40, 14, 800, 12, 40, 50, 40);

    public final String label;
    public final double health, damage, speed, armor;
    public final int chakra, regen, jutsuCost, jutsuCooldown, strength;

    Rank(String label, double health, double damage, double speed, double armor, int chakra, int regen, int jutsuCost, int jutsuCooldown, int strength) {
        this.label = label; this.health = health; this.damage = damage; this.speed = speed; this.armor = armor;
        this.chakra = chakra; this.regen = regen; this.jutsuCost = jutsuCost; this.jutsuCooldown = jutsuCooldown; this.strength = strength;
    }

    public static Rank byIndex(int i) {
        Rank[] v = values();
        return v[Math.floorMod(i, v.length)];
    }

    public static Rank byName(String s) {
        for (Rank r : values()) if (r.name().equalsIgnoreCase(s)) return r;
        return null;
    }

    public static Rank randomMilitary(RandomSource r) {
        int x = r.nextInt(100);
        if (x < 35) return GENIN;
        if (x < 70) return CHUNIN;
        if (x < 88) return JONIN;
        if (x < 96) return SPECIAL_JONIN;
        return ANBU;
    }
}

package com.ninjawars.util;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** Acesso opcional ao mod Narutoto por nome de registro (sem dependência de compilação). */
public final class Compat {
    private Compat() {}

    public static Item item(String path) {
        Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("narutoto", path));
        return (it == null || it == Items.AIR) ? null : it;
    }

    public static ItemStack stack(String path, Item fallback) {
        Item it = item(path);
        return new ItemStack(it != null ? it : fallback);
    }

    public static ItemStack gear(String path, Item leatherFallback, int rgb) {
        Item it = item(path);
        if (it != null) return new ItemStack(it);
        ItemStack f = new ItemStack(leatherFallback);
        if (f.getItem() instanceof DyeableLeatherItem d) d.setColor(f, rgb);
        return f;
    }

    /** Converte "ryo de cobre" em moedas do Narutoto (10 cobre = 1 prata); fallback: esmeraldas. */
    public static List<ItemStack> coins(int copper) {
        List<ItemStack> out = new ArrayList<>();
        Item cu = item("copper_coin"), ag = item("silver_coin");
        if (cu == null || ag == null) {
            out.add(new ItemStack(Items.EMERALD, Math.max(1, copper / 5)));
            return out;
        }
        if (copper / 10 > 0) out.add(new ItemStack(ag, copper / 10));
        if (copper % 10 > 0) out.add(new ItemStack(cu, copper % 10));
        return out;
    }
}

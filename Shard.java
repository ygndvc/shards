package dev.shardbound;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum Shard {
    CINDER("cinder", "Cinder Shard", Items.BLAZE_POWDER, MobEffects.FIRE_RESISTANCE, "Flare", 45),
    RIPTIDE("riptide", "Riptide Shard", Items.PRISMARINE_SHARD, MobEffects.WATER_BREATHING, "Surge", 45),
    ZEPHYR("zephyr", "Zephyr Shard", Items.FEATHER, MobEffects.SPEED, "Leap", 15),
    BASTION("bastion", "Bastion Shard", Items.FLINT, MobEffects.HASTE, "Bulwark", 60),
    HOLLOW("hollow", "Hollow Shard", Items.ECHO_SHARD, MobEffects.NIGHT_VISION, "Eclipse", 60);

    final String id;
    final String title;
    final Item item;
    final Holder<MobEffect> passive;
    final String abilityName;
    final int cooldownSeconds;

    Shard(String id, String title, Item item, Holder<MobEffect> passive, String abilityName, int cooldownSeconds) {
        this.id = id;
        this.title = title;
        this.item = item;
        this.passive = passive;
        this.abilityName = abilityName;
        this.cooldownSeconds = cooldownSeconds;
    }

    static Shard byId(String id) {
        for (Shard shard : values()) {
            if (shard.id.equals(id)) return shard;
        }
        return null;
    }
}

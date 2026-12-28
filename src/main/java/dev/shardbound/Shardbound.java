package dev.shardbound;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Shardbound implements ModInitializer {
    private static final int MAX_ENERGY = 5;
    private static final int KILLS_PER_ENERGY = 10;
    private static final int SHARD_DROP_PERCENT = 2;
    private static final String TAG = "shardbound";
    private static final String CELL = "cell";

    private final Gson gson = new Gson();
    private Map<String, Integer> energy = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private Path file;
    private int ticks;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(this::load);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            String id = player.getUUID().toString();
            if (!energy.containsKey(id)) {
                energy.put(id, MAX_ENERGY);
                save();
                Shard[] all = Shard.values();
                Shard shard = all[player.getRandom().nextInt(all.length)];
                give(player, shardStack(shard));
                player.sendSystemMessage(Component.literal("You are bound to the " + shard.title + "."));
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) applyPassives(player);
        });

        UseItemCallback.EVENT.register((user, level, hand) -> {
            String kind = kindOf(user.getItemInHand(hand));
            if (kind.isEmpty()) return InteractionResult.PASS;
            if (!(user instanceof ServerPlayer player)) return InteractionResult.SUCCESS;

            if (kind.equals(CELL)) {
                if (energyOf(player) >= MAX_ENERGY) {
                    player.displayClientMessage(Component.literal("Your energy is already full."), true);
                } else {
                    user.getItemInHand(hand).shrink(1);
                    changeEnergy(player, 1);
                }
                return InteractionResult.SUCCESS;
            }

            Shard shard = Shard.byId(kind);
            if (shard != null) useAbility(player, shard);
            return InteractionResult.SUCCESS;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                changeEnergy(player, -1);
            } else if (entity instanceof Enemy && source.getEntity() instanceof ServerPlayer player) {
                rewardKill(player);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
            Commands.literal("shard")
                .then(Commands.literal("energy").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    player.sendSystemMessage(Component.literal("Energy: " + energyOf(player) + "/" + MAX_ENERGY));
                    return 1;
                }))
                .then(Commands.literal("withdraw").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (energyOf(player) <= 1) {
                        player.sendSystemMessage(Component.literal("You need at least 2 energy to withdraw."));
                        return 0;
                    }
                    changeEnergy(player, -1);
                    give(player, cellStack());
                    return 1;
                }))
                .then(Commands.literal("give")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(giveBranch()))
        ));
    }

    private com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> giveBranch() {
        var target = Commands.argument("player", EntityArgument.player());
        for (Shard shard : Shard.values()) {
            target.then(Commands.literal(shard.id).executes(ctx -> adminGive(ctx, shardStack(shard))));
        }
        target.then(Commands.literal(CELL).executes(ctx -> adminGive(ctx, cellStack())));
        return target;
    }

    private int adminGive(CommandContext<CommandSourceStack> ctx, ItemStack stack) throws CommandSyntaxException {
        give(EntityArgument.getPlayer(ctx, "player"), stack);
        return 1;
    }

    private void rewardKill(ServerPlayer player) {
        String key = player.getUUID() + ":kills";
        int kills = energy.getOrDefault(key, 0) + 1;
        if (kills >= KILLS_PER_ENERGY) {
            kills = 0;
            if (energyOf(player) < MAX_ENERGY) changeEnergy(player, 1);
            else give(player, cellStack());
        }
        energy.put(key, kills);
        save();

        if (player.getRandom().nextInt(100) < SHARD_DROP_PERCENT) {
            Shard[] all = Shard.values();
            Shard shard = all[player.getRandom().nextInt(all.length)];
            give(player, shardStack(shard));
            player.sendSystemMessage(Component.literal("You found the " + shard.title + "!"));
        }
    }

    private void applyPassives(ServerPlayer player) {
        if (energyOf(player) == 0) return;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            Shard shard = Shard.byId(kindOf(inventory.getItem(i)));
            if (shard != null) {
                player.addEffect(new MobEffectInstance(shard.passive, 60, 0, true, false, true));
            }
        }
    }

    private void useAbility(ServerPlayer player, Shard shard) {
        if (energyOf(player) == 0) {
            player.displayClientMessage(Component.literal("No energy. Your shard is dormant."), true);
            return;
        }
        ServerLevel level = player.level();
        long now = level.getServer().getTickCount();
        long ready = cooldowns.getOrDefault(player.getUUID(), 0L);
        if (now < ready) {
            player.displayClientMessage(Component.literal("Cooldown: " + ((ready - now + 19) / 20) + "s"), true);
            return;
        }
        cooldowns.put(player.getUUID(), now + shard.cooldownSeconds * 20L);

        List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class,
            player.getBoundingBox().inflate(6), e -> e != player && e.isAlive());

        switch (shard) {
            case CINDER -> nearby.forEach(e -> {
                e.hurtServer(level, level.damageSources().playerAttack(player), 4.0F);
                e.igniteForSeconds(5);
            });
            case RIPTIDE -> {
                player.heal(8.0F);
                nearby.forEach(e -> shove(e, player.position(), 1.2));
            }
            case ZEPHYR -> {
                Vec3 look = player.getLookAngle();
                player.push(look.x * 1.6, 0.7, look.z * 1.6);
                player.hurtMarked = true;
            }
            case BASTION -> {
                player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 160, 2));
                player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 160, 1));
            }
            case HOLLOW -> nearby.forEach(e -> {
                e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 80, 0));
                e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 100, 2));
            });
        }
        player.displayClientMessage(Component.literal(shard.abilityName + "!"), true);
    }

    private static void shove(LivingEntity target, Vec3 from, double strength) {
        Vec3 away = target.position().subtract(from).normalize();
        target.push(away.x * strength, 0.5, away.z * strength);
        target.hurtMarked = true;
    }

    private int energyOf(ServerPlayer player) {
        return energy.getOrDefault(player.getUUID().toString(), MAX_ENERGY);
    }

    private void changeEnergy(ServerPlayer player, int delta) {
        int value = Math.max(0, Math.min(MAX_ENERGY, energyOf(player) + delta));
        energy.put(player.getUUID().toString(), value);
        save();
        player.sendSystemMessage(Component.literal("Energy: " + value + "/" + MAX_ENERGY));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    private static ItemStack shardStack(Shard shard) {
        return tagged(shard.item, shard.id, shard.title);
    }

    private static ItemStack cellStack() {
        return tagged(Items.NETHER_STAR, CELL, "Energy Cell");
    }

    private static ItemStack tagged(Item item, String kind, String name) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, kind);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static String kindOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr(TAG, "");
    }

    private void load(MinecraftServer server) {
        file = server.getWorldPath(LevelResource.ROOT).resolve("shardbound.json");
        energy = new HashMap<>();
        cooldowns.clear();
        if (!Files.exists(file)) return;
        try {
            Map<String, Integer> read = gson.fromJson(Files.readString(file),
                new TypeToken<Map<String, Integer>>() {}.getType());
            if (read != null) energy = read;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + file, e);
        }
    }

    private void save() {
        try {
            Files.writeString(file, gson.toJson(energy));
        } catch (IOException e) {
            System.err.println("[Shardbound] Could not save energy: " + e.getMessage());
        }
    }
}

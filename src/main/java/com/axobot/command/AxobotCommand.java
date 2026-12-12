package com.axobot.command;

import com.axobot.AxobotMod;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

public class AxobotCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("axobot")
            .then(CommandManager.literal("çağır")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    AxobotMod.summonBot(player);
                    return 1;
                }))
            .then(CommandManager.literal("başlat")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    AxobotMod.startBot(player);
                    return 1;
                }))
            .then(CommandManager.literal("kapa")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    AxobotMod.setBotEnabled(player, false);
                    return 1;
                }))
            .then(CommandManager.literal("aç")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                    AxobotMod.setBotEnabled(player, true);
                    return 1;
                }))
            .then(CommandManager.literal("görünmezlik")
                .then(CommandManager.literal("aç")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        AxobotMod.setBotInvisible(player, true);
                        return 1;
                    }))
                .then(CommandManager.literal("kapa")
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                        AxobotMod.setBotInvisible(player, false);
                        return 1;
                    })))
        );
    }
}

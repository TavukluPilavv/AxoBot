package com.axobot;

import com.axobot.bot.AxoBotEntity;
import com.axobot.command.AxobotCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AxobotMod implements ModInitializer {
    public static final String MOD_ID = "axobot";
    private static final Map<UUID, AxoBotEntity> BOTS = new HashMap<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            AxobotCommand.register(dispatcher)
        );

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            AxoBotEntity bot = BOTS.get(sender.getUuid());
            if (bot != null && bot.isActive()) {
                bot.onOwnerChat(sender, message.getSignedContent());
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (AxoBotEntity bot : BOTS.values()) {
                if (bot.isActive()) {
                    bot.tick();
                }
            }
        });
    }

    public static void summonBot(ServerPlayerEntity owner) {
        AxoBotEntity existing = BOTS.get(owner.getUuid());
        if (existing != null && existing.isActive()) {
            existing.moveNearOwner();
            existing.say("Zaten buradayim! Yine ne emredeceksin?");
            return;
        }

        AxoBotEntity bot = new AxoBotEntity(owner);
        BOTS.put(owner.getUuid(), bot);
        bot.spawn();
        owner.sendMessage(Text.literal("<AxoBot> Geldim! Bastan soyleyeyim, bazen inatciligim tutar."));
    }
}

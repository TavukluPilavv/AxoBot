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
            if (bot != null && bot.isSpawned()) {
                bot.onOwnerChat(sender, message.getSignedContent());
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (AxoBotEntity bot : BOTS.values()) {
                if (bot.isSpawned()) {
                    bot.tick();
                }
            }
        });
    }

    public static void summonBot(ServerPlayerEntity owner) {
        AxoBotEntity existing = BOTS.get(owner.getUuid());
        if (existing != null && existing.isSpawned()) {
            existing.moveFiveBlocksRight();
            existing.say("5 blok saginda hazirim. Tum ayarlar kapali; komutlari dinlemek icin /axobot başlat yaz.");
            return;
        }

        AxoBotEntity bot = new AxoBotEntity(owner);
        BOTS.put(owner.getUuid(), bot);
        bot.spawn();
        owner.sendMessage(Text.literal("<AxoBot> 5 blok saginda ciktim. Ilk giriste tum ayarlar kapali; /axobot başlat ile aktif edebilirsin."));
    }

    public static void startBot(ServerPlayerEntity owner) {
        AxoBotEntity bot = BOTS.get(owner.getUuid());
        if (bot == null || !bot.isSpawned()) {
            summonBot(owner);
            bot = BOTS.get(owner.getUuid());
        }
        if (bot != null) {
            bot.setCommandsStarted(true);
            bot.setEnabled(true);
            bot.say("Komut sistemi baslatildi, seni dinliyorum.");
        }
    }

    public static void setBotEnabled(ServerPlayerEntity owner, boolean enabled) {
        AxoBotEntity bot = BOTS.get(owner.getUuid());
        if (bot == null || !bot.isSpawned()) {
            owner.sendMessage(Text.literal("<AxoBot> Henuz oyunda degilim. Once /axobot çağır kullan."));
            return;
        }
        bot.setEnabled(enabled);
        bot.say(enabled ? "Bot acildi." : "Bot kapatildi, gorevler durduruldu.");
    }

    public static void setBotInvisible(ServerPlayerEntity owner, boolean invisible) {
        AxoBotEntity bot = BOTS.get(owner.getUuid());
        if (bot == null || !bot.isSpawned()) {
            owner.sendMessage(Text.literal("<AxoBot> Henuz oyunda degilim. Once /axobot çağır kullan."));
            return;
        }
        bot.setInvisibleMode(invisible);
        bot.say(invisible ? "Gorunmezlik acildi." : "Gorunmezlik kapatildi, gorunur durumdayim.");
    }
}

package com.axobot.bot;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AxoBotEntity {
    public static final String BOT_NAME = "AxoBot";

    private final ServerPlayerEntity owner;
    private final Map<String, BlockPos> savedLocations = new HashMap<>();

    private FakePlayer playerBody;
    private BlockPos lastKnownOwnerPos;
    private String currentGoal = "IDLE";
    private boolean active = false;

    // Gecikmeli cevap kuyrugu (3 salise / kisa tepki suresi icin tick sayaci)
    private int pendingReplyTicks = -1;
    private String pendingReplyMessage = null;

    public AxoBotEntity(ServerPlayerEntity owner) {
        this.owner = owner;
        this.lastKnownOwnerPos = owner.getBlockPos();
    }

    public void spawn() {
        ServerWorld world = owner.getServerWorld();
        this.lastKnownOwnerPos = owner.getBlockPos();

        UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + BOT_NAME).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(offlineUuid, BOT_NAME);

        FakePlayer fp = FakePlayer.get(world, profile);
        fp.refreshPositionAndAngles(
            owner.getX() + 1.5,
            owner.getY(),
            owner.getZ() + 1.5,
            owner.getYaw(),
            0.0f
        );

        this.playerBody = fp;
        this.active = true;

        Text joinMsg = Text.translatable("multiplayer.player.joined", BOT_NAME).formatted(Formatting.YELLOW);
        if (world.getServer() != null) {
            world.getServer().getPlayerManager().broadcast(joinMsg, false);
        }

        say("Bastan soyleyeyim, inatciligim degil ama isimi tam ve net yaparim. Hazirim.");
    }

    public void moveNearOwner() {
        if (owner == null) return;
        this.lastKnownOwnerPos = owner.getBlockPos();
        if (playerBody != null && playerBody.isAlive()) {
            playerBody.refreshPositionAndAngles(
                owner.getX() + 1.5,
                owner.getY(),
                owner.getZ() + 1.5,
                playerBody.getYaw(),
                playerBody.getPitch()
            );
        }
    }

    public void onOwnerChat(ServerPlayerEntity sender, String message) {
        if (!sender.getUuid().equals(owner.getUuid())) return;
        this.lastKnownOwnerPos = sender.getBlockPos();

        String lower = message.toLowerCase().trim();

        if (lower.equals("bi") || lower.equals("bii") || lower.equals("biii") || lower.startsWith("bi ") || lower.startsWith("biii")) {
            scheduleReply("Efendim, buradayim. Ne yapmamı istiyorsun?", 1);
            return;
        }

        if (lower.contains("nerdesin") || lower.contains("neredesin") || lower.contains("koordinat")) {
            BlockPos pos = getBodyPos();
            String biomeName = getBiomeName(owner.getServerWorld(), pos);
            scheduleReply(
                "Konumum: X=" + pos.getX() + ", Y=" + pos.getY() + ", Z=" + pos.getZ() +
                " | Biyom: " + biomeName + " | Gorev: " + currentGoal,
                1
            );
            return;
        }

        if (lower.contains("elmas getir") || lower.contains("elmas")) {
            setGoal("MINE_DIAMOND");
            scheduleReply("Tamam, once eliyle yavas yavas odun kirarak basliyorum. Sonra kazma yapip ilerleyecegim.", 1);
        } else if (lower.contains("ev yap") || lower.contains("ev kur")) {
            setGoal("BUILD_HOUSE");
            scheduleReply("Tamam, bir ev yapip koordinatini kaydedecegim.", 1);
        } else if (lower.contains("gel") || lower.contains("yanima")) {
            setGoal("FOLLOW_OWNER");
            scheduleReply("Tamam, yanina geliyorum.", 1);
        } else {
            scheduleReply("Anladim: \"" + message + "\". Su anki gorevim: " + currentGoal + ".", 1);
        }
    }

    private void scheduleReply(String text, int delayTicks) {
        this.pendingReplyMessage = text;
        this.pendingReplyTicks = Math.max(1, delayTicks);
    }

    private String getBiomeName(ServerWorld world, BlockPos pos) {
        if (world == null || pos == null) return "Bilinmeyen";
        RegistryEntry<Biome> entry = world.getBiome(pos);
        return entry.getKey()
            .map(key -> key.getValue().getPath())
            .orElse("Bilinmeyen");
    }

    public BlockPos getBodyPos() {
        if (playerBody != null && playerBody.isAlive()) {
            return playerBody.getBlockPos();
        }
        return owner != null ? owner.getBlockPos() : BlockPos.ORIGIN;
    }

    public void tick() {
        if (!active || owner == null || owner.isDisconnected()) return;

        ServerWorld world = owner.getServerWorld();
        if (owner.getWorld().getRegistryKey().equals(world.getRegistryKey())) {
            lastKnownOwnerPos = owner.getBlockPos();
        }

        if (pendingReplyTicks > 0) {
            pendingReplyTicks--;
            if (pendingReplyTicks == 0 && pendingReplyMessage != null) {
                say(pendingReplyMessage);
                pendingReplyMessage = null;
            }
        }

        if (playerBody != null && playerBody.isAlive()) {
            playerBody.tick();
            if (!playerBody.isAlive()) {
                this.active = false;
                say("Dustum. /axobot çağır komutu ile beni tekrar cagirabilirsin.");
                return;
            }
        }

        if (playerBody != null) {
            double distSqToOwner = playerBody.squaredDistanceTo(
                lastKnownOwnerPos.getX() + 0.5,
                lastKnownOwnerPos.getY(),
                lastKnownOwnerPos.getZ() + 0.5
            );
            if (distSqToOwner > 400.0 && !"FOLLOW_OWNER".equals(currentGoal)) {
                currentGoal = "FOLLOW_OWNER";
                say("Aramizdaki mesafe cok acildi, yanina geliyorum.");
            }
        }

        switch (currentGoal) {
            case "MINE_DIAMOND" -> BotMiningAndBuild.tickMineDiamond(this, world, playerBody != null ? playerBody : owner);
            case "BUILD_HOUSE" -> BotMiningAndBuild.tickBuildHouse(this, world, playerBody != null ? playerBody : owner);
            case "FOLLOW_OWNER" -> {
                stepToward(lastKnownOwnerPos);
                if (playerBody != null && playerBody.squaredDistanceTo(
                    lastKnownOwnerPos.getX() + 0.5,
                    lastKnownOwnerPos.getY(),
                    lastKnownOwnerPos.getZ() + 0.5
                ) < 4.0) {
                    currentGoal = "IDLE";
                    say("Yanindayim.");
                }
            }
            default -> BotCombatSurvival.tick(this, world, playerBody != null ? playerBody : owner);
        }
    }

    public void stepToward(BlockPos target) {
        if (playerBody == null || !playerBody.isAlive() || target == null) return;
        double dx = (target.getX() + 0.5) - playerBody.getX();
        double dz = (target.getZ() + 0.5) - playerBody.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.25) return;

        double speed = 0.22;
        double nx = playerBody.getX() + (dx / dist) * speed;
        double nz = playerBody.getZ() + (dz / dist) * speed;
        double ny = playerBody.getY();

        ServerWorld world = owner.getServerWorld();
        BlockPos front = BlockPos.ofFloored(nx, ny, nz);
        if (!world.getBlockState(front).isAir()) {
            ny += 1.0;
        }

        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        playerBody.refreshPositionAndAngles(nx, ny, nz, yaw, 0.0f);
    }

    public void saveLocation(String key, BlockPos pos) {
        savedLocations.put(key, pos.toImmutable());
    }

    public BlockPos getSavedLocation(String key) {
        return savedLocations.get(key);
    }

    public void setGoal(String goal) {
        this.currentGoal = goal;
    }

    public ServerPlayerEntity getOwner() {
        return owner;
    }

    public SimpleInventory getInventory() {
        if (playerBody != null) {
            return new SimpleInventory(36) {
                @Override
                public int count(Item item) {
                    return playerBody.getInventory().count(item);
                }

                @Override
                public ItemStack addStack(ItemStack stack) {
                    ItemStack copy = stack.copy();
                    boolean inserted = playerBody.getInventory().insertStack(copy);
                    return inserted ? ItemStack.EMPTY : copy;
                }
            };
        }
        return new SimpleInventory(36);
    }

    public void say(String text) {
        if (owner != null && !owner.isDisconnected()) {
            owner.sendMessage(Text.literal("<" + BOT_NAME + "> " + text));
        }
    }

    public boolean isActive() {
        return active;
    }
}

package com.axobot.bot;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class AxoBotEntity {
    public static final String BOT_NAME = "AxoBot";

    private final ServerPlayerEntity owner;
    private final Map<String, BlockPos> savedLocations = new HashMap<>();
    private final Random random = new Random();

    private FakePlayer playerBody;
    private BlockPos lastKnownOwnerPos;
    private String currentGoal = "IDLE";
    private int stubbornCooldown = 0;
    private boolean active = false;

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

        if (stubbornCooldown <= 0 && random.nextInt(100) < 25) {
            stubbornCooldown = 60;
            say("Hemen degil, bir 3 saniye inat yapayim... tamam sonra basliyorum.");
        }

        if (lower.contains("elmas")) {
            setGoal("MINE_DIAMOND");
            say("Tamam, sifirdan basliyorum. Odun, tas, demir, elmas... Hadi bakalim!");
        } else if (lower.contains("ev yap") || lower.contains("ev kur")) {
            setGoal("BUILD_HOUSE");
            say("Tamam, bir ev yapip koordinatini kaydedecegim.");
        } else if (lower.contains("nerede") || lower.contains("koordinat")) {
            BlockPos home = savedLocations.get("home");
            if (home != null) {
                say("Ev koordinati: X=" + home.getX() + " Y=" + home.getY() + " Z=" + home.getZ());
            } else {
                say("Henuz kayitli ev yok.");
            }
        } else if (lower.contains("gel") || lower.contains("yanima")) {
            setGoal("FOLLOW_OWNER");
            say("Seni hic unutmam, yuruyerek geliyorum!");
        } else {
            say("Anladim: \"" + message + "\". Mevcut gorevim: " + currentGoal);
        }
    }

    public void tick() {
        if (!active || owner == null || owner.isDisconnected()) return;

        ServerWorld world = owner.getServerWorld();
        if (owner.getWorld().getRegistryKey().equals(world.getRegistryKey())) {
            lastKnownOwnerPos = owner.getBlockPos();
        }

        if (playerBody != null && playerBody.isAlive()) {
            playerBody.tick();
            if (!playerBody.isAlive()) {
                this.active = false;
                say("Eyvah, dustum! /axobot çağır ile tekrar cagirabilirsin.");
                return;
            }
        }

        if (stubbornCooldown > 0) {
            stubbornCooldown--;
            return;
        }

        if (playerBody != null) {
            double distSqToOwner = playerBody.squaredDistanceTo(
                lastKnownOwnerPos.getX() + 0.5,
                lastKnownOwnerPos.getY(),
                lastKnownOwnerPos.getZ() + 0.5
            );
            if (distSqToOwner > 400.0 && !"FOLLOW_OWNER".equals(currentGoal)) {
                currentGoal = "FOLLOW_OWNER";
                say("Çok uzaklastin, yuruyerek yanina donuyorum!");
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
                    say("Geldim iste!");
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

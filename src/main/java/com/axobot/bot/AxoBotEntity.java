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
import net.minecraft.util.math.Vec3d;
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

    private boolean spawned = false;
    private boolean commandsStarted = false;
    private boolean enabled = false;
    private boolean invisibleMode = false;

    private int pendingReplyTicks = -1;
    private String pendingReplyMessage = null;

    public AxoBotEntity(ServerPlayerEntity owner) {
        this.owner = owner;
        this.lastKnownOwnerPos = owner.getBlockPos();
    }

    public void spawn() {
        ServerWorld world = owner.getServerWorld();
        this.lastKnownOwnerPos = owner.getBlockPos();

        this.commandsStarted = false;
        this.enabled = false;
        this.invisibleMode = false;

        Vec3d spawnPos = computeFiveBlocksRightPos(owner);

        UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + BOT_NAME).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(offlineUuid, BOT_NAME);

        FakePlayer fp = FakePlayer.get(world, profile);
        fp.refreshPositionAndAngles(
            spawnPos.x,
            spawnPos.y,
            spawnPos.z,
            owner.getYaw(),
            0.0f
        );
        fp.setInvisible(invisibleMode);

        this.playerBody = fp;
        this.spawned = true;

        Text joinMsg = Text.translatable("multiplayer.player.joined", BOT_NAME).formatted(Formatting.YELLOW);
        if (world.getServer() != null) {
            world.getServer().getPlayerManager().broadcast(joinMsg, false);
        }

        say("Bastan soyleyeyim, inatciligim degil; 5 blok saginda duruyorum. Ayarlar su an kapali.");
    }

    public void moveFiveBlocksRight() {
        if (owner == null) return;
        this.lastKnownOwnerPos = owner.getBlockPos();
        if (playerBody != null && playerBody.isAlive()) {
            Vec3d rightPos = computeFiveBlocksRightPos(owner);
            playerBody.setInvisible(invisibleMode);
            playerBody.refreshPositionAndAngles(
                rightPos.x,
                rightPos.y,
                rightPos.z,
                playerBody.getYaw(),
                playerBody.getPitch()
            );
        }
    }

    private Vec3d computeFiveBlocksRightPos(ServerPlayerEntity player) {
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d flatLook = new Vec3d(look.x, 0.0, look.z);
        if (flatLook.lengthSquared() < 1.0e-4) {
            flatLook = new Vec3d(0.0, 0.0, 1.0);
        } else {
            flatLook = flatLook.normalize();
        }
        Vec3d right = new Vec3d(-flatLook.z, 0.0, flatLook.x).normalize();
        double x = player.getX() + right.x * 5.0;
        double z = player.getZ() + right.z * 5.0;
        double y = player.getY();

        ServerWorld world = player.getServerWorld();
        BlockPos targetBlock = BlockPos.ofFloored(x, y, z);
        if (!world.getBlockState(targetBlock).isAir() && world.getBlockState(targetBlock.up()).isAir()) {
            y = targetBlock.up().getY();
        }
        return new Vec3d(x, y, z);
    }

    public void setCommandsStarted(boolean started) {
        this.commandsStarted = started;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            this.currentGoal = "IDLE";
        }
    }

    public void setInvisibleMode(boolean invisible) {
        this.invisibleMode = invisible;
        if (playerBody != null && playerBody.isAlive()) {
            playerBody.setInvisible(invisible);
        }
    }

    public void onOwnerChat(ServerPlayerEntity sender, String message) {
        if (!sender.getUuid().equals(owner.getUuid())) return;
        this.lastKnownOwnerPos = sender.getBlockPos();

        if (!commandsStarted || !enabled) {
            return;
        }

        String lower = message.toLowerCase().trim();

        if (lower.equals("bi") || lower.equals("bii") || lower.equals("biii") || lower.startsWith("bi ") || lower.startsWith("biii")) {
            scheduleReply("Buradayim, seni dinliyorum. Ne yapmamı istersin?", 3);
            return;
        }

        if (lower.contains("nerdesin") || lower.contains("neredesin") || lower.contains("koordinat")) {
            BlockPos pos = getBodyPos();
            String biomeName = getBiomeName(owner.getServerWorld(), pos);
            scheduleReply(
                "Konumum: X=" + pos.getX() + ", Y=" + pos.getY() + ", Z=" + pos.getZ() +
                " | Biyom: " + biomeName + " | Gorev: " + currentGoal,
                3
            );
            return;
        }

        if (lower.contains("tas kazma") || lower.contains("taş kazma")) {
            setGoal("CRAFT_STONE_PICKAXE");
            scheduleReply("Tamam, odun ve tas toplayip calisma masasinda tas kazma yapiyorum.", 3);
            return;
        }

        if (lower.contains("madene") || lower.contains("asagi") || lower.contains("aşağı") || lower.contains("kaz")) {
            setGoal("MINE_DIAMOND");
            scheduleReply("Tamam, basamak seklinde asagi dogru madene iniyorum.", 3);
            return;
        }

        if (lower.contains("elmas")) {
            setGoal("MINE_DIAMOND");
            scheduleReply("Tamam, odun kirip tas kazma yaptiktan sonra madene inip elmas ariyorum.", 3);
            return;
        }

        if (lower.contains("ev yap") || lower.contains("ev kur")) {
            setGoal("BUILD_HOUSE");
            scheduleReply("Tamam, bir ev yapip koordinatini kaydedecegim.", 3);
            return;
        }

        if (lower.contains("gel") || lower.contains("yanima")) {
            setGoal("FOLLOW_OWNER");
            scheduleReply("Tamam, yanina geliyorum.", 3);
            return;
        }

        if (lower.contains("dur") || lower.contains("bekle")) {
            setGoal("IDLE");
            scheduleReply("Tamam, burada bekliyorum.", 3);
            return;
        }

        scheduleReply("Anladim, notumu aldim. Su anki gorevim: " + currentGoal + ".", 3);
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
        if (!spawned || owner == null || owner.isDisconnected()) return;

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
            playerBody.setInvisible(invisibleMode);
            playerBody.tick();
            if (!playerBody.isAlive()) {
                this.spawned = false;
                this.enabled = false;
                this.commandsStarted = false;
                say("Dustum. /axobot çağır ile beni tekrar cagirabilirsin.");
                return;
            }
        }

        if (!commandsStarted || !enabled) {
            return;
        }

        if (playerBody != null) {
            double distSqToOwner = playerBody.squaredDistanceTo(
                lastKnownOwnerPos.getX() + 0.5,
                lastKnownOwnerPos.getY(),
                lastKnownOwnerPos.getZ() + 0.5
            );
            if (distSqToOwner > 400.0 && !"FOLLOW_OWNER".equals(currentGoal) && !"MINE_DIAMOND".equals(currentGoal)) {
                currentGoal = "FOLLOW_OWNER";
                say("Aramizdaki mesafe cok acildi, yanina geliyorum.");
            }
        }

        switch (currentGoal) {
            case "CRAFT_STONE_PICKAXE" -> BotMiningAndBuild.tickCraftStonePickaxe(this, world, playerBody != null ? playerBody : owner);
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

        double speed = 0.24;
        double nx = playerBody.getX() + (dx / dist) * speed;
        double nz = playerBody.getZ() + (dz / dist) * speed;
        double ny = playerBody.getY();

        ServerWorld world = owner.getServerWorld();
        BlockPos front = BlockPos.ofFloored(nx, ny, nz);
        if (!world.getBlockState(front).isAir()) {
            ny += 1.0;
        }

        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        playerBody.setInvisible(invisibleMode);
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

    public boolean isSpawned() {
        return spawned;
    }
}

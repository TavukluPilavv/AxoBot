package com.axobot.bot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public class BotMiningAndBuild {

    private static BlockPos activeMiningPos = null;
    private static int miningProgress = 0;

    public static void tickMineDiamond(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor) {
        if (world == null || actor == null) return;

        int logs = bot.getInventory().count(Items.OAK_LOG);
        int planks = bot.getInventory().count(Items.OAK_PLANKS);
        int sticks = bot.getInventory().count(Items.STICK);
        int cobble = bot.getInventory().count(Items.COBBLESTONE);
        int stonePick = bot.getInventory().count(Items.STONE_PICKAXE);
        int woodPick = bot.getInventory().count(Items.WOODEN_PICKAXE);
        int diamonds = bot.getInventory().count(Items.DIAMOND);

        // Elinde uygun kazma varsa ana ele al (gelisim gostergesi)
        if (stonePick > 0) {
            equipItemToMainHand(bot, actor, Items.STONE_PICKAXE);
        } else if (woodPick > 0) {
            equipItemToMainHand(bot, actor, Items.WOODEN_PICKAXE);
        }

        // 1. Adim: Once eliyle yavas yavas odun kir
        if (logs + planks < 6) {
            BlockPos logPos = findNearestBlock(world, actor.getBlockPos(), 12,
                Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG);
            if (logPos != null) {
                mineBlockGradually(bot, world, actor, logPos, Items.OAK_LOG, false);
                return;
            }
        }

        // 2. Adim: Crafting table kur ve etkilesim (tiklama) yap
        BlockPos tablePos = findNearestBlock(world, actor.getBlockPos(), 7, Blocks.CRAFTING_TABLE);
        if (tablePos == null && planks >= 4) {
            tablePos = actor.getBlockPos().east();
            if (world.getBlockState(tablePos).isAir() || world.getBlockState(tablePos).isReplaceable()) {
                world.setBlockState(tablePos, Blocks.CRAFTING_TABLE.getDefaultState());
                interactWithCraftingTable(bot, world, actor, tablePos);
                bot.say("Calisma masasi koydum ve basina gectim.");
                return;
            }
        }

        if (tablePos != null) {
            if (planks < 8 && logs > 0) {
                interactWithCraftingTable(bot, world, actor, tablePos);
                if (BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.OAK_PLANKS)) {
                    bot.say("Odunlari tahtaya cevirdim.");
                }
                return;
            }
            if (sticks < 4 && bot.getInventory().count(Items.OAK_PLANKS) >= 2) {
                interactWithCraftingTable(bot, world, actor, tablePos);
                if (BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.STICK)) {
                    bot.say("Cubuk hazirladim.");
                }
                return;
            }
            if (woodPick == 0 && cobble < 3 && bot.getInventory().count(Items.OAK_PLANKS) >= 3 && bot.getInventory().count(Items.STICK) >= 2) {
                interactWithCraftingTable(bot, world, actor, tablePos);
                if (BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.WOODEN_PICKAXE)) {
                    equipItemToMainHand(bot, actor, Items.WOODEN_PICKAXE);
                    bot.say("Tahta kazma yaptim, artik daha iyi kirarim.");
                }
                return;
            }
        }

        // 3. Adim: Tas topla ve tas kazma yap
        if (cobble < 8 && stonePick == 0) {
            BlockPos stonePos = findNearestBlock(world, actor.getBlockPos(), 10, Blocks.STONE, Blocks.COBBLESTONE);
            if (stonePos != null) {
                mineBlockGradually(bot, world, actor, stonePos, Items.COBBLESTONE, woodPick > 0);
                return;
            }
        }

        if (stonePick == 0 && cobble >= 3 && bot.getInventory().count(Items.STICK) >= 2 && tablePos != null) {
            interactWithCraftingTable(bot, world, actor, tablePos);
            if (BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.STONE_PICKAXE)) {
                equipItemToMainHand(bot, actor, Items.STONE_PICKAXE);
                bot.say("Tas kazmaya gectim! Derine inip elmas ariyorum.");
            }
            return;
        }

        // 4. Adim: Derine in ve elmas madenini kir
        if (actor.getBlockY() > -54) {
            BlockPos downPos = actor.getBlockPos().down();
            if (!world.getBlockState(downPos).isAir() && !world.getBlockState(downPos).isOf(Blocks.BEDROCK)) {
                mineBlockGradually(bot, world, actor, downPos, null, stonePick > 0 || woodPick > 0);
                return;
            }
        }

        BlockPos diamondPos = findNearestBlock(world, actor.getBlockPos(), 12, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        if (diamondPos != null) {
            mineBlockGradually(bot, world, actor, diamondPos, Items.DIAMOND, stonePick > 0);
            if (bot.getInventory().count(Items.DIAMOND) >= 1) {
                bot.say("Elmas buldum ve envanterime aldim! Gelismis asamadayim, yeni emir bekliyorsun.");
                bot.setGoal("IDLE");
            }
            return;
        }

        bot.stepToward(actor.getBlockPos().north());
    }

    public static void tickBuildHouse(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor) {
        if (world == null || actor == null) return;

        BlockPos origin = bot.getSavedLocation("home");
        if (origin == null) {
            origin = actor.getBlockPos().east(3);
            bot.saveLocation("home", origin);
            bot.say("Ev koordinati kaydedildi: X=" + origin.getX() + " Y=" + origin.getY() + " Z=" + origin.getZ());
        }

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    boolean isWall = (Math.abs(dx) == 2 || Math.abs(dz) == 2) && dy < 3;
                    boolean isRoof = dy == 3;
                    boolean isDoorOpening = (dz == 2 && dx == 0 && (dy == 0 || dy == 1));
                    boolean isWindow = (Math.abs(dx) == 2 && dz == 0 && dy == 1);

                    if ((isWall || isRoof) && !isDoorOpening && !isWindow) {
                        BlockPos target = origin.add(dx, dy, dz);
                        BlockState current = world.getBlockState(target);
                        if (current.isAir() || current.isReplaceable()) {
                            actor.swingHand(Hand.MAIN_HAND);
                            world.setBlockState(target, isRoof ? Blocks.OAK_PLANKS.getDefaultState() : Blocks.COBBLESTONE.getDefaultState());
                            return;
                        }
                    }
                }
            }
        }

        bot.say("Evi bitirdim! Koordinat: X=" + origin.getX() + " Y=" + origin.getY() + " Z=" + origin.getZ());
        bot.setGoal("IDLE");
    }

    private static void interactWithCraftingTable(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor, BlockPos tablePos) {
        if (actor.squaredDistanceTo(tablePos.getX() + 0.5, tablePos.getY() + 0.5, tablePos.getZ() + 0.5) > 12.0) {
            bot.stepToward(tablePos);
            return;
        }
        actor.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, Vec3d.ofCenter(tablePos));
        actor.swingHand(Hand.MAIN_HAND);
        BlockState state = world.getBlockState(tablePos);
        ActionResult result = state.onUse(world, actor, new BlockHitResult(Vec3d.ofCenter(tablePos), Direction.UP, tablePos, false));
        if (result.isAccepted()) {
            actor.closeHandledScreen();
        }
    }

    private static void mineBlockGradually(AxoBotEntity bot,
                                         ServerWorld world,
                                         ServerPlayerEntity actor,
                                         BlockPos pos,
                                         Item dropItem,
                                         boolean hasTool) {
        if (actor.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 16.0) {
            bot.stepToward(pos);
            return;
        }

        if (!pos.equals(activeMiningPos)) {
            if (activeMiningPos != null) {
                world.setBlockBreakingInfo(actor.getId(), activeMiningPos, -1);
            }
            activeMiningPos = pos.toImmutable();
            miningProgress = 0;
        }

        actor.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, Vec3d.ofCenter(pos));
        actor.swingHand(Hand.MAIN_HAND);

        // Elle yavas (18 tick), aletle daha hizli (8 tick) kirilir
        int requiredTicks = hasTool ? 8 : 18;
        miningProgress++;

        int stage = Math.min(9, (miningProgress * 10) / requiredTicks);
        world.setBlockBreakingInfo(actor.getId(), pos, stage);

        if (miningProgress >= requiredTicks) {
            world.setBlockBreakingInfo(actor.getId(), pos, -1);
            world.breakBlock(pos, false, actor);
            if (dropItem != null) {
                bot.getInventory().addStack(new ItemStack(dropItem, 1));
            }
            activeMiningPos = null;
            miningProgress = 0;
        }
    }

    private static void equipItemToMainHand(AxoBotEntity bot, ServerPlayerEntity actor, Item item) {
        if (actor.getMainHandStack().isOf(item)) return;
        for (int i = 0; i < bot.getInventory().size(); i++) {
            ItemStack s = bot.getInventory().getStack(i);
            if (!s.isEmpty() && s.isOf(item)) {
                ItemStack prev = actor.getMainHandStack().copy();
                actor.setStackInHand(Hand.MAIN_HAND, s.copy());
                bot.getInventory().setStack(i, prev);
                return;
            }
        }
    }

    private static BlockPos findNearestBlock(ServerWorld world, BlockPos center, int radius, Block... targets) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = center.add(dx, dy, dz);
                    BlockState st = world.getBlockState(p);
                    for (Block b : targets) {
                        if (st.isOf(b)) {
                            double d = center.getSquaredDistance(p);
                            if (d < bestDist) {
                                bestDist = d;
                                best = p;
                            }
                        }
                    }
                }
            }
        }
        return best;
    }
}

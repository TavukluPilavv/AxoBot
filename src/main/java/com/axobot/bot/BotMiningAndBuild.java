package com.axobot.bot;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

public class BotMiningAndBuild {

    public static void tickMineDiamond(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor) {
        if (world == null || actor == null) return;

        int logs = bot.getInventory().count(Items.OAK_LOG);
        int planks = bot.getInventory().count(Items.OAK_PLANKS);
        int sticks = bot.getInventory().count(Items.STICK);
        int cobble = bot.getInventory().count(Items.COBBLESTONE);
        int ironIngots = bot.getInventory().count(Items.IRON_INGOT);
        int diamonds = bot.getInventory().count(Items.DIAMOND);

        if (logs + planks < 6) {
            BlockPos logPos = findNearestBlock(world, actor.getBlockPos(), 10, Blocks.OAK_LOG);
            if (logPos != null) {
                mineBlockStep(bot, world, actor, logPos, Items.OAK_LOG);
                return;
            }
        }

        BlockPos tablePos = findNearestBlock(world, actor.getBlockPos(), 6, Blocks.CRAFTING_TABLE);
        if (tablePos == null && planks >= 4) {
            tablePos = actor.getBlockPos().east();
            if (world.getBlockState(tablePos).isAir()) {
                world.setBlockState(tablePos, Blocks.CRAFTING_TABLE.getDefaultState());
            }
        }

        if (planks < 8 && logs > 0 && tablePos != null) {
            BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.OAK_PLANKS);
            return;
        }
        if (sticks < 4 && bot.getInventory().count(Items.OAK_PLANKS) >= 2 && tablePos != null) {
            BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.STICK);
            return;
        }
        if (bot.getInventory().count(Items.WOODEN_PICKAXE) == 0 && cobble < 3 && bot.getInventory().count(Items.OAK_PLANKS) >= 3 && tablePos != null) {
            BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.WOODEN_PICKAXE);
            return;
        }

        if (cobble < 8 && bot.getInventory().count(Items.STONE_PICKAXE) == 0) {
            BlockPos stonePos = findNearestBlock(world, actor.getBlockPos(), 8, Blocks.STONE);
            if (stonePos != null) {
                mineBlockStep(bot, world, actor, stonePos, Items.COBBLESTONE);
                return;
            }
        }
        if (bot.getInventory().count(Items.STONE_PICKAXE) == 0 && cobble >= 3 && tablePos != null) {
            BotCraftingHelper.craftWithTable(world, actor, bot.getInventory(), tablePos, Items.STONE_PICKAXE);
            return;
        }

        if (actor.getBlockY() > -54) {
            BlockPos downPos = actor.getBlockPos().down();
            if (!world.getBlockState(downPos).isAir() && !world.getBlockState(downPos).isOf(Blocks.BEDROCK)) {
                mineBlockStep(bot, world, actor, downPos, null);
                return;
            }
        }

        BlockPos diamondPos = findNearestBlock(world, actor.getBlockPos(), 10, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        if (diamondPos != null) {
            mineBlockStep(bot, world, actor, diamondPos, Items.DIAMOND);
            if (diamonds >= 1) {
                bot.say("Elmas buldum ve kazdim! Simdi ne emredeceksin?");
                bot.setGoal("IDLE");
            }
            return;
        }

        BlockPos ironPos = findNearestBlock(world, actor.getBlockPos(), 10, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
        if (ironPos != null && ironIngots < 3) {
            mineBlockStep(bot, world, actor, ironPos, Items.RAW_IRON);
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

    private static void mineBlockStep(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor, BlockPos pos, Item dropItem) {
        if (actor.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 16.0) {
            bot.stepToward(pos);
            return;
        }
        actor.swingHand(Hand.MAIN_HAND);
        world.breakBlock(pos, false, actor);
        if (dropItem != null) {
            bot.getInventory().addStack(new ItemStack(dropItem, 1));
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

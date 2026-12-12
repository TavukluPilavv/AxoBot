package com.axobot.bot;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class BotCraftingHelper {

    public static boolean craftWithTable(ServerWorld world,
                                         ServerPlayerEntity actor,
                                         SimpleInventory botInv,
                                         BlockPos tablePos,
                                         Item targetItem) {
        if (world == null || actor == null || tablePos == null) return false;

        NamedScreenHandlerFactory factory = world.getBlockState(tablePos).createScreenHandlerFactory(world, tablePos);
        if (factory != null) {
            actor.openHandledScreen(factory);
        }

        CraftingScreenHandler handler = new CraftingScreenHandler(0, actor.getInventory(), ScreenHandlerContext.create(world, tablePos)) {
            @Override
            public boolean canUse(PlayerEntity player) {
                return true;
            }
        };

        CraftingInventory grid = new CraftingInventory(handler, 3, 3);
        List<ItemStack> takenStacks = new ArrayList<>();

        if (!fillGridForTarget(grid, botInv, targetItem, takenStacks)) {
            returnStacks(botInv, takenStacks);
            actor.closeHandledScreen();
            return false;
        }

        CraftingRecipeInput input = grid.createRecipeInput();
        Optional<RecipeEntry<CraftingRecipe>> match = world.getRecipeManager()
            .getFirstMatch(RecipeType.CRAFTING, input, world);

        if (match.isEmpty()) {
            returnStacks(botInv, takenStacks);
            actor.closeHandledScreen();
            return false;
        }

        ItemStack result = match.get().value().craft(input, world.getRegistryManager());
        if (result.isEmpty()) {
            returnStacks(botInv, takenStacks);
            actor.closeHandledScreen();
            return false;
        }

        for (int i = 0; i < grid.size(); i++) {
            ItemStack s = grid.getStack(i);
            if (!s.isEmpty()) {
                handler.setStackInSlot(i + 1, handler.getRevision(), s.copy());
            }
        }
        handler.setStackInSlot(0, handler.getRevision(), result.copy());
        handler.onSlotClick(0, 0, SlotActionType.PICKUP, actor);

        botInv.addStack(result.copy());
        actor.closeHandledScreen();
        return true;
    }

    private static boolean fillGridForTarget(CraftingInventory grid, SimpleInventory inv, Item target, List<ItemStack> taken) {
        if (target == Items.OAK_PLANKS) {
            return placeSingleAnyLog(grid, inv, 0, taken);
        }
        if (target == Items.STICK) {
            return placeVerticalTwo(grid, inv, Items.OAK_PLANKS, 0, 3, taken);
        }
        if (target == Items.CRAFTING_TABLE) {
            return placeTwoByTwo(grid, inv, Items.OAK_PLANKS, taken);
        }
        if (target == Items.WOODEN_PICKAXE) {
            return placePickaxe(grid, inv, Items.OAK_PLANKS, taken);
        }
        if (target == Items.STONE_PICKAXE) {
            return placePickaxe(grid, inv, Items.COBBLESTONE, taken);
        }
        if (target == Items.IRON_PICKAXE) {
            return placePickaxe(grid, inv, Items.IRON_INGOT, taken);
        }
        if (target == Items.DIAMOND_PICKAXE) {
            return placePickaxe(grid, inv, Items.DIAMOND, taken);
        }
        return false;
    }

    private static boolean placeSingleAnyLog(CraftingInventory grid, SimpleInventory inv, int slot, List<ItemStack> taken) {
        Item[] logTypes = {Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG};
        for (Item log : logTypes) {
            ItemStack take = takeItem(inv, log, 1, taken);
            if (!take.isEmpty()) {
                grid.setStack(slot, take);
                return true;
            }
        }
        return false;
    }

    private static boolean placeVerticalTwo(CraftingInventory grid, SimpleInventory inv, Item mat, int top, int bottom, List<ItemStack> taken) {
        ItemStack a = takeItem(inv, mat, 1, taken);
        ItemStack b = takeItem(inv, mat, 1, taken);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        grid.setStack(top, a);
        grid.setStack(bottom, b);
        return true;
    }

    private static boolean placeTwoByTwo(CraftingInventory grid, SimpleInventory inv, Item mat, List<ItemStack> taken) {
        int[] slots = {0, 1, 3, 4};
        for (int s : slots) {
            ItemStack takenStack = takeItem(inv, mat, 1, taken);
            if (takenStack.isEmpty()) return false;
            grid.setStack(s, takenStack);
        }
        return true;
    }

    private static boolean placePickaxe(CraftingInventory grid, SimpleInventory inv, Item headMat, List<ItemStack> taken) {
        ItemStack h0 = takeItem(inv, headMat, 1, taken);
        ItemStack h1 = takeItem(inv, headMat, 1, taken);
        ItemStack h2 = takeItem(inv, headMat, 1, taken);
        ItemStack s4 = takeItem(inv, Items.STICK, 1, taken);
        ItemStack s7 = takeItem(inv, Items.STICK, 1, taken);

        if (h0.isEmpty() || h1.isEmpty() || h2.isEmpty() || s4.isEmpty() || s7.isEmpty()) {
            return false;
        }

        grid.setStack(0, h0);
        grid.setStack(1, h1);
        grid.setStack(2, h2);
        grid.setStack(4, s4);
        grid.setStack(7, s7);
        return true;
    }

    private static ItemStack takeItem(SimpleInventory inv, Item item, int count, List<ItemStack> taken) {
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.isOf(item) && stack.getCount() >= count) {
                ItemStack removed = inv.removeStack(i, count);
                if (!removed.isEmpty()) {
                    taken.add(removed.copy());
                }
                return removed;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void returnStacks(SimpleInventory inv, List<ItemStack> taken) {
        for (ItemStack stack : taken) {
            if (!stack.isEmpty()) {
                inv.addStack(stack.copy());
            }
        }
        taken.clear();
    }
}

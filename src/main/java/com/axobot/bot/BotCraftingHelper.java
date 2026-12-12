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
        if (!fillGridForTarget(grid, botInv, targetItem)) {
            actor.closeHandledScreen();
            return false;
        }

        CraftingRecipeInput input = grid.createRecipeInput();
        Optional<RecipeEntry<CraftingRecipe>> match = world.getRecipeManager()
            .getFirstMatch(RecipeType.CRAFTING, input, world);

        if (match.isEmpty()) {
            actor.closeHandledScreen();
            return false;
        }

        ItemStack result = match.get().value().craft(input, world.getRegistryManager());
        if (result.isEmpty()) {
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

    private static boolean fillGridForTarget(CraftingInventory grid, SimpleInventory inv, Item target) {
        if (target == Items.OAK_PLANKS) {
            return placeSingle(grid, inv, Items.OAK_LOG, 0);
        }
        if (target == Items.STICK) {
            return placeVerticalTwo(grid, inv, Items.OAK_PLANKS, 0, 3);
        }
        if (target == Items.CRAFTING_TABLE) {
            return placeTwoByTwo(grid, inv, Items.OAK_PLANKS);
        }
        if (target == Items.WOODEN_PICKAXE) {
            return placePickaxe(grid, inv, Items.OAK_PLANKS);
        }
        if (target == Items.STONE_PICKAXE) {
            return placePickaxe(grid, inv, Items.COBBLESTONE);
        }
        if (target == Items.IRON_PICKAXE) {
            return placePickaxe(grid, inv, Items.IRON_INGOT);
        }
        if (target == Items.DIAMOND_PICKAXE) {
            return placePickaxe(grid, inv, Items.DIAMOND);
        }
        return false;
    }

    private static boolean placeSingle(CraftingInventory grid, SimpleInventory inv, Item mat, int slot) {
        ItemStack take = takeItem(inv, mat, 1);
        if (take.isEmpty()) return false;
        grid.setStack(slot, take);
        return true;
    }

    private static boolean placeVerticalTwo(CraftingInventory grid, SimpleInventory inv, Item mat, int top, int bottom) {
        ItemStack a = takeItem(inv, mat, 1);
        ItemStack b = takeItem(inv, mat, 1);
        if (a.isEmpty() || b.isEmpty()) {
            if (!a.isEmpty()) inv.addStack(a);
            if (!b.isEmpty()) inv.addStack(b);
            return false;
        }
        grid.setStack(top, a);
        grid.setStack(bottom, b);
        return true;
    }

    private static boolean placeTwoByTwo(CraftingInventory grid, SimpleInventory inv, Item mat) {
        int[] slots = {0, 1, 3, 4};
        for (int s : slots) {
            ItemStack taken = takeItem(inv, mat, 1);
            if (taken.isEmpty()) return false;
            grid.setStack(s, taken);
        }
        return true;
    }

    private static boolean placePickaxe(CraftingInventory grid, SimpleInventory inv, Item headMat) {
        ItemStack h0 = takeItem(inv, headMat, 1);
        ItemStack h1 = takeItem(inv, headMat, 1);
        ItemStack h2 = takeItem(inv, headMat, 1);
        ItemStack s4 = takeItem(inv, Items.STICK, 1);
        ItemStack s7 = takeItem(inv, Items.STICK, 1);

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

    private static ItemStack takeItem(SimpleInventory inv, Item item, int count) {
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.isOf(item) && stack.getCount() >= count) {
                return inv.removeStack(i, count);
            }
        }
        return ItemStack.EMPTY;
    }
}

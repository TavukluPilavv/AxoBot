package com.axobot.bot;

import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;

import java.util.List;

public class BotCombatSurvival {

    public static void tick(AxoBotEntity bot, ServerWorld world, ServerPlayerEntity actor) {
        if (world == null || actor == null) return;

        if (actor.getHungerManager().getFoodLevel() <= 12) {
            eatFoodIfAvailable(bot, actor);
        }

        Box searchBox = actor.getBoundingBox().expand(8.0);
        List<LivingEntity> threats = world.getEntitiesByClass(
            LivingEntity.class,
            searchBox,
            e -> e.isAlive() && e != actor && e != bot.getOwner() && (e instanceof HostileEntity || e instanceof ServerPlayerEntity)
        );

        if (!threats.isEmpty()) {
            LivingEntity target = threats.get(0);
            double distSq = actor.squaredDistanceTo(target);

            if (hasShieldInInv(bot) && !actor.getOffHandStack().isOf(Items.SHIELD)) {
                equipShield(bot, actor);
            }
            if (actor.getOffHandStack().isOf(Items.SHIELD) && actor.getHealth() < 12.0f) {
                actor.setCurrentHand(Hand.OFF_HAND);
            } else if (actor.isUsingItem() && actor.getActiveItem().isOf(Items.SHIELD) && actor.getHealth() >= 14.0f) {
                actor.stopUsingItem();
            }

            if (distSq > 9.0) {
                bot.stepToward(target.getBlockPos());
            } else {
                actor.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, target.getEyePos());
                if (actor.isOnGround() && actor.getAttackCooldownProgress(0.5f) >= 0.9f) {
                    actor.addVelocity(0, 0.42, 0);
                    actor.velocityModified = true;
                }
                if (!actor.isOnGround() && actor.fallDistance > 0.0f && actor.getAttackCooldownProgress(0.5f) >= 0.9f) {
                    actor.attack(target);
                    actor.swingHand(Hand.MAIN_HAND);
                } else if (actor.getAttackCooldownProgress(0.5f) >= 1.0f) {
                    actor.attack(target);
                    actor.swingHand(Hand.MAIN_HAND);
                }
            }
        } else if (actor.isUsingItem()) {
            actor.stopUsingItem();
        }
    }

    private static void eatFoodIfAvailable(AxoBotEntity bot, ServerPlayerEntity actor) {
        ItemStack food = findFood(bot);
        if (!food.isEmpty()) {
            int restore = food.isOf(Items.COOKED_BEEF) ? 8 : 4;
            actor.getHungerManager().add(restore, 0.6f);
            food.decrement(1);
            bot.say("Karnim acikmisti, biraz atistirdim.");
        }
    }

    private static ItemStack findFood(AxoBotEntity bot) {
        for (int i = 0; i < bot.getInventory().size(); i++) {
            ItemStack s = bot.getInventory().getStack(i);
            if (!s.isEmpty() && (s.isOf(Items.COOKED_BEEF) || s.isOf(Items.BREAD) || s.isOf(Items.APPLE) || s.isOf(Items.COOKED_PORKCHOP))) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean hasShieldInInv(AxoBotEntity bot) {
        for (int i = 0; i < bot.getInventory().size(); i++) {
            if (bot.getInventory().getStack(i).isOf(Items.SHIELD)) return true;
        }
        return false;
    }

    private static void equipShield(AxoBotEntity bot, ServerPlayerEntity actor) {
        for (int i = 0; i < bot.getInventory().size(); i++) {
            ItemStack s = bot.getInventory().getStack(i);
            if (s.isOf(Items.SHIELD)) {
                ItemStack prev = actor.getOffHandStack().copy();
                actor.setStackInHand(Hand.OFF_HAND, s.copy());
                bot.getInventory().setStack(i, prev);
                return;
            }
        }
    }
}

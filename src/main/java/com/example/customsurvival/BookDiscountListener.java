package com.example.customsurvival;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * 주민이 파는 인챈트 책의 에메랄드 가격을 20% 깎는다.
 * - 새로 생기는 거래는 거래가 만들어질 때 바로 할인.
 * - 이미 있던 주민은 처음 말을 걸 때 한 번만 전부 할인하고 표식을 남긴다. (중복 할인 방지)
 */
public final class BookDiscountListener implements Listener {
    /** 가격 배율 (0.8 = 20% 할인) */
    private static final double PRICE_MULTIPLIER = 0.8;

    private final NamespacedKey key;

    public BookDiscountListener(JavaPlugin plugin) {
        this.key = new NamespacedKey(plugin, "book_discount");
    }

    private static boolean isBookTrade(MerchantRecipe recipe) {
        return recipe.getResult().getType() == Material.ENCHANTED_BOOK;
    }

    private static void discount(MerchantRecipe recipe) {
        List<ItemStack> ingredients = new ArrayList<>(recipe.getIngredients());
        if (ingredients.isEmpty()) return;
        ItemStack price = ingredients.get(0).clone();
        if (price.getType() != Material.EMERALD) return;
        price.setAmount(Math.max(1, (int) Math.round(price.getAmount() * PRICE_MULTIPLIER)));
        ingredients.set(0, price);
        recipe.setIngredients(ingredients);
    }

    @EventHandler(ignoreCancelled = true)
    public void onAcquire(VillagerAcquireTradeEvent e) {
        if (!(e.getEntity() instanceof Villager villager)) return;
        // 표식이 없는 주민은 처음 말을 걸 때 모든 책 거래를 한꺼번에 할인하므로 여기서는 건너뛴다.
        if (!villager.getPersistentDataContainer().has(key, PersistentDataType.BYTE)) return;
        MerchantRecipe recipe = e.getRecipe();
        if (isBookTrade(recipe)) {
            discount(recipe);
            e.setRecipe(recipe);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Villager villager)) return;
        PersistentDataContainer pdc = villager.getPersistentDataContainer();
        if (pdc.has(key, PersistentDataType.BYTE)) return;

        List<MerchantRecipe> recipes = new ArrayList<>(villager.getRecipes());
        boolean changed = false;
        for (MerchantRecipe recipe : recipes) {
            if (isBookTrade(recipe)) {
                discount(recipe);
                changed = true;
            }
        }
        if (changed) {
            villager.setRecipes(recipes);
        }
        pdc.set(key, PersistentDataType.BYTE, (byte) 1);
    }
}

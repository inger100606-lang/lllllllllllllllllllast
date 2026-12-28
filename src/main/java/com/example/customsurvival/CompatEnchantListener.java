package com.example.customsurvival;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.view.AnvilView;

import java.util.List;

/**
 * 바닐라에서는 서로 함께 붙을 수 없는 인챈트를 모루에서 함께 붙일 수 있게 한다.
 *  - 활: 무한 + 수선
 *  - 갑옷: 보호 + 폭발 보호 + 발사체 보호 + 화염 보호 (네 가지 전부 동시에)
 */
public final class CompatEnchantListener implements Listener {
    private static final List<Enchantment> PROTECTIONS = List.of(
            Enchantment.PROTECTION, Enchantment.BLAST_PROTECTION,
            Enchantment.PROJECTILE_PROTECTION, Enchantment.FIRE_PROTECTION);

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareAnvilEvent e) {
        AnvilInventory inventory = e.getInventory();
        ItemStack first = inventory.getItem(0);
        ItemStack second = inventory.getItem(1);
        if (first == null || second == null) return;
        if (second.getType() != Material.ENCHANTED_BOOK && second.getType() != first.getType()) return;

        ItemStack result = e.getResult();
        ItemStack base = null;

        // 1) 활: 무한 + 수선
        boolean bowLike = first.getType() == Material.BOW || first.getType() == Material.ENCHANTED_BOOK;
        if (bowLike) {
            boolean infinity = level(first, Enchantment.INFINITY) > 0 || level(second, Enchantment.INFINITY) > 0;
            boolean mending = level(first, Enchantment.MENDING) > 0 || level(second, Enchantment.MENDING) > 0;
            if (infinity && mending) {
                base = baseOf(base, result, first);
                setLevel(base, Enchantment.INFINITY, 1);
                setLevel(base, Enchantment.MENDING, 1);
            }
        }

        // 2) 갑옷: 보호 4종 동시
        boolean armorLike = first.getType() == Material.ENCHANTED_BOOK || Enchantment.PROTECTION.canEnchantItem(first);
        if (armorLike) {
            int families = 0;
            for (Enchantment enchantment : PROTECTIONS) {
                if (level(first, enchantment) > 0 || level(second, enchantment) > 0) {
                    families++;
                }
            }
            if (families >= 2) {
                base = baseOf(base, result, first);
                for (Enchantment enchantment : PROTECTIONS) {
                    int a = level(first, enchantment);
                    int b = level(second, enchantment);
                    if (a == 0 && b == 0) continue;
                    int cap = enchantment == Enchantment.PROTECTION ? 7 : enchantment.getMaxLevel();
                    int target = a == b ? a + 1 : Math.max(a, b);
                    setLevel(base, enchantment, Math.min(cap, target));
                }
            }
        }

        if (base == null) return;
        e.setResult(base);
        AnvilView view = e.getView();
        view.setRepairCost(Math.min(39, Math.max(view.getRepairCost(), 20)));
    }

    private static ItemStack baseOf(ItemStack current, ItemStack result, ItemStack first) {
        if (current != null) return current;
        return (result != null && !result.getType().isAir() ? result : first).clone();
    }

    private static int level(ItemStack item, Enchantment enchantment) {
        if (item == null || !item.hasItemMeta()) return 0;
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storage) {
            return storage.getStoredEnchantLevel(enchantment);
        }
        return meta.getEnchantLevel(enchantment);
    }

    private static void setLevel(ItemStack item, Enchantment enchantment, int level) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storage) {
            storage.addStoredEnchant(enchantment, level, true);
        } else {
            meta.addEnchant(enchantment, level, true);
        }
        item.setItemMeta(meta);
    }
}

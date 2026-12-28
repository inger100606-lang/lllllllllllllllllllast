package com.example.customsurvival;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 모루 규칙:
 * - "너무 비쌉니다!" 제한(40레벨)을 없앤다.
 *     1) 모루를 여는 순간 최대 비용 제한을 푼다.
 *     2) 아이템에 쌓인 "이전 작업 페널티"(작업할수록 비싸지는 원인)를 모루에 올릴 때 0으로 되돌린다.
 *     3) 그래도 비용이 COST 레벨보다 비싸면 COST 레벨로 낮춘다. (COST 이하인 작업은 그대로)
 */
public final class AnvilCostListener implements Listener {
    private static final int COST = 30;
    private static final int UNLIMITED = 1_000_000;

    private final JavaPlugin plugin;

    public AnvilCostListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** 모루를 열 때 가장 먼저 최대 비용 제한을 푼다. (첫 계산부터 "너무 비쌉니다"가 나오지 않도록) */
    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        if (e.getView() instanceof AnvilView view) {
            view.setMaximumRepairCost(UNLIMITED);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareAnvilEvent e) {
        AnvilView view = e.getView();
        AnvilInventory inventory = e.getInventory();

        boolean limitStillOn = view.getMaximumRepairCost() < UNLIMITED;
        if (limitStillOn) {
            view.setMaximumRepairCost(UNLIMITED);
        }

        // 제한이 켜져 있었거나, 페널티가 남은 아이템이 있으면 다음 틱에 정리하고 다시 계산시킨다.
        if (limitStillOn || hasPenalty(inventory.getItem(0)) || hasPenalty(inventory.getItem(1))) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (int slot = 0; slot <= 1; slot++) {
                    ItemStack item = inventory.getItem(slot);
                    if (item != null && !item.getType().isAir()) {
                        inventory.setItem(slot, hasPenalty(item) ? cleared(item) : item);
                    }
                }
            });
        }

        ItemStack result = e.getResult();
        if (result != null && !result.getType().isAir() && view.getRepairCost() > COST) {
            view.setRepairCost(COST);
        }
    }

    private static boolean hasPenalty(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta instanceof Repairable repairable && repairable.getRepairCost() > 0;
    }

    private static ItemStack cleared(ItemStack item) {
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta instanceof Repairable repairable) {
            repairable.setRepairCost(0);
        }
        copy.setItemMeta(meta);
        return copy;
    }
}

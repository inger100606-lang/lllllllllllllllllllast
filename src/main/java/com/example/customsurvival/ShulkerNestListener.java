package com.example.customsurvival;

import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * 셜커 상자 안에 셜커 상자를 넣을 수 있게 한다.
 * 바닐라는 셜커 상자 화면에서 셜커 상자 아이템을 넣는 동작을 거부하므로, 그 클릭을 대신 처리해 준다.
 * (지원: 커서로 놓기/바꾸기, Shift+클릭, 숫자키. 호퍼나 드래그로 넣는 것은 지원하지 않음)
 */
public final class ShulkerNestListener implements Listener {

    private static boolean isShulker(ItemStack item) {
        return item != null && Tag.SHULKER_BOXES.isTagged(item.getType());
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (top.getType() != InventoryType.SHULKER_BOX) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null) return;

        ItemStack cursor = e.getCursor();
        ItemStack current = e.getCurrentItem();

        // 1) 커서에 든 셜커 상자를 위쪽(열린 셜커 상자) 칸에 놓기 / 바꾸기
        if (clicked == top && isShulker(cursor)
                && (e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT)) {
            e.setCancelled(true);
            ItemStack placed = cursor.clone();
            ItemStack swapped = isEmpty(current) ? null : current.clone();
            top.setItem(e.getSlot(), placed);
            player.setItemOnCursor(swapped);
            player.updateInventory();
            return;
        }

        // 2) 내 인벤토리의 셜커 상자를 Shift+클릭으로 열린 셜커 상자에 넣기
        if (clicked != top && e.isShiftClick() && isShulker(current)) {
            e.setCancelled(true);
            int empty = top.firstEmpty();
            if (empty != -1) {
                top.setItem(empty, current.clone());
                e.setCurrentItem(null);
                player.updateInventory();
            }
            return;
        }

        // 3) 숫자키로 핫바의 셜커 상자를 위쪽 칸과 바꾸기
        if (clicked == top && e.getClick() == ClickType.NUMBER_KEY) {
            int button = e.getHotbarButton();
            if (button < 0) return;
            ItemStack hotbar = player.getInventory().getItem(button);
            if (isShulker(hotbar)) {
                e.setCancelled(true);
                ItemStack moving = hotbar.clone();
                ItemStack swapped = isEmpty(current) ? null : current.clone();
                top.setItem(e.getSlot(), moving);
                player.getInventory().setItem(button, swapped);
                player.updateInventory();
            }
        }
    }
}

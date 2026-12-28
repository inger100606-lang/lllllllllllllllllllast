package com.example.customsurvival;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Iterator;
import java.util.Map;

/**
 * - 드래곤 알을 좌클릭하면 순간이동하지 않고 바로 인벤토리로 들어온다.
 * - 알을 가진 플레이어가 죽으면, 알은 드롭되지 않고 죽은 위치에 블록으로 설치된다.
 */
public final class DragonEggListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        Block block = e.getClickedBlock();
        if (block == null || block.getType() != Material.DRAGON_EGG) return;

        e.setCancelled(true); // 알이 순간이동하는 것을 막는다
        Player player = e.getPlayer();

        // 청크 보호 등 다른 규칙을 지키도록 블록 파괴 이벤트를 직접 발생시킨다
        BlockBreakEvent breakEvent = new BlockBreakEvent(block, player);
        Bukkit.getPluginManager().callEvent(breakEvent);
        if (breakEvent.isCancelled()) return;

        block.setType(Material.AIR);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(Material.DRAGON_EGG));
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player player = e.getEntity();
        int eggs = 0;

        Iterator<ItemStack> it = e.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack drop = it.next();
            if (drop != null && drop.getType() == Material.DRAGON_EGG) {
                eggs += drop.getAmount();
                it.remove();
            }
        }
        if (e.getKeepInventory()) { // 인벤토리 유지 설정이어도 알은 죽은 자리에 남긴다
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack != null && stack.getType() == Material.DRAGON_EGG) {
                    eggs += stack.getAmount();
                }
            }
            player.getInventory().remove(Material.DRAGON_EGG);
        }
        if (eggs > 0) {
            placeEgg(player.getLocation(), eggs);
        }
    }

    private void placeEgg(Location death, int amount) {
        World world = death.getWorld();
        Block spot = findSpot(death);
        if (spot == null) { // 허공(낙사)이거나 막혀 있으면 월드 스폰 근처에 둔다
            Location spawn = world.getSpawnLocation();
            spawn.setY(world.getHighestBlockYAt(spawn) + 1);
            spot = findSpot(spawn);
        }
        if (spot == null) {
            world.dropItemNaturally(death, new ItemStack(Material.DRAGON_EGG, amount));
            return;
        }
        spot.setType(Material.DRAGON_EGG);
        if (amount > 1) {
            world.dropItemNaturally(spot.getLocation().add(0.5, 1.0, 0.5), new ItemStack(Material.DRAGON_EGG, amount - 1));
        }
    }

    /** 알을 놓을 수 있는 빈 자리(공기, 액체, 풀 같은 통과 가능한 블록)를 위로 6칸까지 찾는다. */
    private Block findSpot(Location loc) {
        World world = loc.getWorld();
        if (loc.getBlockY() < world.getMinHeight() + 1) return null;
        Block block = loc.getBlock();
        for (int i = 0; i < 6; i++) {
            if (block.getY() >= world.getMaxHeight()) return null;
            if (block.getType().isAir() || block.isLiquid() || block.isPassable()) {
                return hasGround(block) ? block : null; // 아래가 허공이면 알이 떨어져 사라지므로 쓰지 않는다
            }
            block = block.getRelative(0, 1, 0);
        }
        return null;
    }

    /** 아래 64칸 안에 단단한 블록이 있어야 알이 안전하게 내려앉는다. */
    private static boolean hasGround(Block block) {
        World world = block.getWorld();
        int min = world.getMinHeight();
        for (int y = block.getY() - 1; y >= min && y >= block.getY() - 64; y--) {
            if (world.getBlockAt(block.getX(), y, block.getZ()).getType().isSolid()) {
                return true;
            }
        }
        return false;
    }
}

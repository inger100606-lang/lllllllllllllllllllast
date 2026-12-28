package com.example.customsurvival;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;

/**
 * 드래곤 알이 사라지지 않게 지킨다.
 * - 아이템 상태의 알은 5분이 지나도 사라지지 않고, 불/폭발에도 망가지지 않는다.
 * - 허공(월드 아래)으로 떨어지는 알은 월드 스폰 근처로 되돌린다.
 */
public final class EggGuard implements Listener, Runnable {

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        Item item = e.getEntity();
        if (item.getItemStack().getType() == Material.DRAGON_EGG) {
            item.setUnlimitedLifetime(true);
            item.setInvulnerable(true);
        }
    }

    /** 5틱마다 호출: 월드 바닥 아래로 떨어진 알을 구조한다. */
    @Override
    public void run() {
        for (World world : Bukkit.getWorlds()) {
            double limit = world.getMinHeight() - 8;
            for (FallingBlock falling : world.getEntitiesByClass(FallingBlock.class)) {
                if (falling.getBlockData().getMaterial() == Material.DRAGON_EGG && falling.getLocation().getY() < limit) {
                    rescue(world, falling);
                }
            }
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (item.getItemStack().getType() == Material.DRAGON_EGG && item.getLocation().getY() < limit) {
                    rescue(world, item);
                }
            }
        }
    }

    private void rescue(World world, Entity entity) {
        entity.remove();
        Location spawn = world.getSpawnLocation();
        spawn.setY(world.getHighestBlockYAt(spawn) + 1);
        Block block = spawn.getBlock();
        if (block.getType().isAir() || block.isPassable()) {
            block.setType(Material.DRAGON_EGG);
        } else {
            world.dropItem(spawn, new ItemStack(Material.DRAGON_EGG));
        }
        Bukkit.broadcast(Component.text("[드래곤 알] 허공으로 떨어진 알을 " + EggTracker.dimension(world)
                + " 스폰 근처(" + spawn.getBlockX() + ", " + spawn.getBlockY() + ", " + spawn.getBlockZ()
                + ")로 되돌렸습니다.", NamedTextColor.LIGHT_PURPLE));
    }
}

package com.example.customsurvival;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * 셜커 상자를 손에 들고 Shift + F 를 누르면 설치하지 않고 바로 열린다.
 * 열려 있는 동안 그 셜커 상자는 인벤토리 칸에 잠겨 있고, 닫을 때 안의 내용이 아이템에 저장된다.
 */
public final class ShulkerQuickOpenListener implements Listener {

    private static final class ShulkerHolder implements InventoryHolder {
        final int slot;
        final String token;
        Inventory inventory;
        boolean finished;

        ShulkerHolder(int slot, String token) {
            this.slot = slot;
            this.token = token;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final NamespacedKey tokenKey;

    public ShulkerQuickOpenListener(JavaPlugin plugin) {
        this.tokenKey = new NamespacedKey(plugin, "quick_open");
    }

    private static boolean isShulker(ItemStack item) {
        return item != null && Tag.SHULKER_BOXES.isTagged(item.getType());
    }

    private boolean hasToken(ItemStack item, String token) {
        if (item == null || !item.hasItemMeta()) return false;
        String value = item.getItemMeta().getPersistentDataContainer().get(tokenKey, PersistentDataType.STRING);
        return token.equals(value);
    }

    // ---------------------------------------------------------------- open

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player player = e.getPlayer();
        if (!player.isSneaking()) return;

        PlayerInventory inventory = player.getInventory();
        ItemStack hand = inventory.getItemInMainHand();
        if (!isShulker(hand)) return;

        ItemMeta meta = hand.getItemMeta();
        if (!(meta instanceof BlockStateMeta)) return;
        BlockStateMeta stateMeta = (BlockStateMeta) meta;
        if (!(stateMeta.getBlockState() instanceof ShulkerBox)) return;
        ShulkerBox box = (ShulkerBox) stateMeta.getBlockState();

        e.setCancelled(true); // 손 바꾸기는 하지 않는다

        int slot = inventory.getHeldItemSlot();
        String token = UUID.randomUUID().toString();
        ItemStack[] contents = box.getInventory().getContents();

        stateMeta.getPersistentDataContainer().set(tokenKey, PersistentDataType.STRING, token);
        hand.setItemMeta(stateMeta);
        inventory.setItem(slot, hand);

        Component title = meta.hasDisplayName() ? meta.displayName() : Component.text("셜커 상자");
        ShulkerHolder holder = new ShulkerHolder(slot, token);
        Inventory virtual = Bukkit.createInventory(holder, InventoryType.SHULKER_BOX, title);
        holder.inventory = virtual;
        virtual.setContents(contents);

        player.openInventory(virtual);
        player.playSound(player.getLocation(), Sound.BLOCK_SHULKER_BOX_OPEN, SoundCategory.BLOCKS, 0.5f, 1.0f);
    }

    // ---------------------------------------------------------------- save

    /** 열린 가상 인벤토리의 내용을 원래 셜커 상자 아이템에 저장한다. 저장된 아이템을 돌려준다. */
    private ItemStack save(Player player, ShulkerHolder holder, Inventory virtual) {
        if (holder.finished) return null;
        holder.finished = true;

        ItemStack item = player.getInventory().getItem(holder.slot);
        ItemMeta meta = item == null ? null : item.getItemMeta();
        if (!hasToken(item, holder.token) || !(meta instanceof BlockStateMeta)
                || !(((BlockStateMeta) meta).getBlockState() instanceof ShulkerBox)) {
            // 원래 상자를 찾을 수 없으면(예외 상황) 내용물을 잃지 않도록 발밑에 떨어뜨린다.
            for (ItemStack stack : virtual.getContents()) {
                if (stack != null && !stack.getType().isAir()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), stack);
                }
            }
            return null;
        }

        BlockStateMeta stateMeta = (BlockStateMeta) meta;
        ShulkerBox box = (ShulkerBox) stateMeta.getBlockState();
        box.getInventory().setContents(virtual.getContents());
        stateMeta.setBlockState(box);
        stateMeta.getPersistentDataContainer().remove(tokenKey);
        item.setItemMeta(stateMeta);
        player.getInventory().setItem(holder.slot, item);
        return item;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof ShulkerHolder)) return;
        if (!(e.getPlayer() instanceof Player)) return;
        ShulkerHolder holder = (ShulkerHolder) e.getInventory().getHolder();
        Player player = (Player) e.getPlayer();
        boolean wasOpen = !holder.finished;
        save(player, holder, e.getInventory());
        if (wasOpen) {
            player.playSound(player.getLocation(), Sound.BLOCK_SHULKER_BOX_CLOSE, SoundCategory.BLOCKS, 0.5f, 1.0f);
        }
    }

    /** 죽을 때 열려 있었다면 먼저 저장하고, 떨어지는 아이템도 저장된 것으로 바꾼다. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent e) {
        Player player = e.getEntity();
        Inventory top = player.getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof ShulkerHolder)) return;
        ShulkerHolder holder = (ShulkerHolder) top.getHolder();

        ItemStack saved = save(player, holder, top);
        if (saved != null && !e.getKeepInventory()) {
            e.getDrops().removeIf(drop -> hasToken(drop, holder.token));
            e.getDrops().add(saved);
        }
        top.clear();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player player = e.getPlayer();
        Inventory top = player.getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof ShulkerHolder)) return;
        save(player, (ShulkerHolder) top.getHolder(), top);
        top.clear();
    }

    /** 플러그인이 꺼질 때 열려 있는 상자를 모두 닫아 저장한다. */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof ShulkerHolder) {
                player.closeInventory();
            }
        }
    }

    // ---------------------------------------------------------------- lock

    /** 열려 있는 동안 그 셜커 상자 아이템을 옮기거나 꺼낼 수 없게 잠근다. (복사/분실 방지) */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player player = (Player) e.getWhoClicked();
        if (!(e.getView().getTopInventory().getHolder() instanceof ShulkerHolder)) return;
        ShulkerHolder holder = (ShulkerHolder) e.getView().getTopInventory().getHolder();

        if (e.getClickedInventory() == player.getInventory() && e.getSlot() == holder.slot) {
            e.setCancelled(true);
            return;
        }
        if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() == holder.slot) {
            e.setCancelled(true);
        }
    }
}

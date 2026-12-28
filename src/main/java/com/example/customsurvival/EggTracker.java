package com.example.customsurvival;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 드래곤 알이 어디에 있든(플레이어 인벤토리/엔더 상자, 상자 등 보관함, 셜커 상자 안, 땅에 떨어짐, 액자, 설치됨 ...) 위치를 찾습니다.
 * - 로드된 청크는 직접 훑어서 찾고,
 * - 청크가 언로드될 때 그 안에 알이 있으면 위치를 기억해 두었다가(파일 저장) 로드되지 않은 곳의 알도 알려줍니다.
 */
public final class EggTracker implements Listener {

    public record Found(String description, Location location, boolean stale) {}

    private record Memory(String key, String description, String world, int x, int y, int z, boolean chunkBound) {}

    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, Memory> memories = new HashMap<>();

    public EggTracker(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "egg.yml");
    }

    // ---------------------------------------------------------------- lifecycle

    public void start() {
        load();
        // 엔드 섬 중앙 청크를 한 번 불러서, 이미 있는 알이 있다면 언로드 때 위치가 기록되게 한다.
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World world : Bukkit.getWorlds()) {
                if (world.getEnvironment() == World.Environment.THE_END) {
                    world.getChunkAt(0, 0);
                }
            }
        });
    }

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("items");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            ConfigurationSection c = section.getConfigurationSection(id);
            if (c == null) continue;
            String key = c.getString("key");
            String world = c.getString("world");
            if (key == null || world == null) continue;
            memories.put(key, new Memory(key, c.getString("desc", "드래곤 알"), world,
                    c.getInt("x"), c.getInt("y"), c.getInt("z"), c.getBoolean("chunkBound")));
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        int i = 0;
        for (Memory m : memories.values()) {
            String p = "items." + i++;
            cfg.set(p + ".key", m.key());
            cfg.set(p + ".desc", m.description());
            cfg.set(p + ".world", m.world());
            cfg.set(p + ".x", m.x());
            cfg.set(p + ".y", m.y());
            cfg.set(p + ".z", m.z());
            cfg.set(p + ".chunkBound", m.chunkBound());
        }
        try {
            plugin.getDataFolder().mkdirs();
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("egg.yml 저장 실패: " + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- queries

    /** 지금 로드되어 있는 곳(온라인 플레이어 포함)에서 찾은 알들. */
    public List<Found> scanLoaded() {
        List<Found> result = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                result.addAll(scanChunk(chunk));
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (hasEgg(player.getInventory())) {
                result.add(new Found(player.getName() + " 님이 소지 중", player.getLocation(), false));
            }
            if (hasEgg(player.getEnderChest())) {
                result.add(new Found(player.getName() + " 님의 엔더 상자 안 (소유자 현재 위치)", player.getLocation(), false));
            }
        }
        return result;
    }

    /** 로드되지 않은 곳에서 마지막으로 확인된 알들. */
    public List<Found> remembered() {
        List<Found> result = new ArrayList<>();
        for (Memory m : memories.values()) {
            World world = Bukkit.getWorld(m.world());
            if (world == null) continue;
            result.add(new Found(m.description(), new Location(world, m.x() + 0.5, m.y(), m.z() + 0.5), true));
        }
        return result;
    }

    public static String dimension(World world) {
        return switch (world.getEnvironment()) {
            case NORMAL -> "오버월드";
            case NETHER -> "네더";
            case THE_END -> "디 엔드";
            default -> world.getName();
        };
    }

    // ---------------------------------------------------------------- scanning

    private List<Found> scanChunk(Chunk chunk) {
        List<Found> out = new ArrayList<>();
        World world = chunk.getWorld();

        // 1) 설치된 알 블록
        if (chunk.contains(Material.DRAGON_EGG.createBlockData())) {
            int minY = world.getMinHeight();
            int maxY = world.getMaxHeight();
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = minY; y < maxY; y++) {
                        Block block = chunk.getBlock(x, y, z);
                        if (block.getType() == Material.DRAGON_EGG) {
                            out.add(new Found("설치되어 있음", block.getLocation(), false));
                        }
                    }
                }
            }
        }

        // 2) 상자, 통, 셜커 상자, 호퍼 등 보관함 안
        for (BlockState state : chunk.getTileEntities()) {
            if (state instanceof Container container && hasEgg(container.getSnapshotInventory())) {
                out.add(new Found(containerName(state.getType()) + " 안에 있음", state.getLocation(), false));
            }
        }

        // 3) 땅에 떨어진 알, 액자, 떨어지는 알, 보관함이 있는 엔티티(광산 수레, 말 등)
        for (Entity entity : chunk.getEntities()) {
            if (entity instanceof Player) continue;
            if (entity instanceof Item item) {
                if (isEgg(item.getItemStack())) {
                    out.add(new Found("바닥에 떨어져 있음", entity.getLocation(), false));
                }
            } else if (entity instanceof ItemFrame frame) {
                if (isEgg(frame.getItem())) {
                    out.add(new Found("아이템 액자에 걸려 있음", entity.getLocation(), false));
                }
            } else if (entity instanceof FallingBlock falling) {
                if (falling.getBlockData().getMaterial() == Material.DRAGON_EGG) {
                    out.add(new Found("떨어지는 중", entity.getLocation(), false));
                }
            } else if (entity instanceof InventoryHolder holder && hasEgg(holder.getInventory())) {
                out.add(new Found(entity.getType().name().toLowerCase() + " 안에 있음", entity.getLocation(), false));
            } else if (entity instanceof LivingEntity living && holdsEgg(living)) {
                out.add(new Found(entity.getType().name().toLowerCase() + " 이(가) 들고 있음", entity.getLocation(), false));
            }
        }
        return out;
    }

    private static boolean holdsEgg(LivingEntity living) {
        EntityEquipment equipment = living.getEquipment();
        if (equipment == null) return false;
        return isEgg(equipment.getItemInMainHand()) || isEgg(equipment.getItemInOffHand());
    }

    private static String containerName(Material material) {
        if (material.name().endsWith("SHULKER_BOX")) return "셜커 상자";
        return switch (material) {
            case CHEST, TRAPPED_CHEST -> "상자";
            case BARREL -> "통";
            case HOPPER -> "호퍼";
            case FURNACE, BLAST_FURNACE, SMOKER -> "화로";
            case DISPENSER, DROPPER -> "발사기/공급기";
            default -> "보관함";
        };
    }

    public static boolean hasEgg(Inventory inventory) {
        for (ItemStack item : inventory.getContents()) {
            if (isEgg(item)) return true;
        }
        return false;
    }

    /** 알 자체이거나, 알이 들어 있는 셜커 상자/묶음인지 */
    private static boolean isEgg(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        if (item.getType() == Material.DRAGON_EGG) return true;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BlockStateMeta stateMeta && stateMeta.hasBlockState()
                && stateMeta.getBlockState() instanceof ShulkerBox box) {
            for (ItemStack inner : box.getInventory().getContents()) {
                if (inner != null && inner.getType() == Material.DRAGON_EGG) return true;
            }
        }
        if (meta instanceof BundleMeta bundle) {
            for (ItemStack inner : bundle.getItems()) {
                if (inner.getType() == Material.DRAGON_EGG) return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- remembering unloaded places

    @EventHandler
    public void onUnload(ChunkUnloadEvent e) {
        remember(e.getChunk());
    }

    private void remember(Chunk chunk) {
        String world = chunk.getWorld().getName();
        for (Found found : scanChunk(chunk)) {
            Location l = found.location();
            String key = "c;" + world + ";" + l.getBlockX() + ";" + l.getBlockY() + ";" + l.getBlockZ();
            memories.put(key, new Memory(key, found.description(), world,
                    l.getBlockX(), l.getBlockY(), l.getBlockZ(), true));
        }
    }

    private void rememberPlayer(Player player) {
        String key = "p;" + player.getUniqueId();
        memories.remove(key);
        boolean inInventory = hasEgg(player.getInventory());
        boolean inEnderChest = hasEgg(player.getEnderChest());
        if (inInventory || inEnderChest) {
            Location l = player.getLocation();
            String how = inInventory ? "소지한 채" : "엔더 상자에 넣어 둔 채";
            memories.put(key, new Memory(key, player.getName() + " 님이 " + how + " 접속 종료",
                    l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), false));
        }
    }

    /** 서버를 끌 때: 로드된 모든 곳의 알 위치를 기록한다. (다시 켰을 때 로드되지 않은 곳의 알도 알려주기 위해) */
    public void rememberAllLoaded() {
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                remember(chunk);
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            rememberPlayer(player);
        }
    }

    public static String format(Found found) {
        Location loc = found.location();
        String text = "[드래곤 알] " + found.description() + " - " + dimension(loc.getWorld())
                + " (" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")";
        if (found.stale()) {
            text += "  ※ 청크가 로드되지 않아 마지막으로 확인된 위치";
        }
        return text;
    }

    /** 청크가 다시 로드되면 직접 훑어서 찾으므로 기억해 둔 정보는 지운다. */
    @EventHandler
    public void onLoad(ChunkLoadEvent e) {
        if (memories.isEmpty()) return;
        Chunk chunk = e.getChunk();
        String world = chunk.getWorld().getName();
        memories.values().removeIf(m -> m.chunkBound() && m.world().equals(world)
                && (m.x() >> 4) == chunk.getX() && (m.z() >> 4) == chunk.getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        rememberPlayer(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        memories.remove("p;" + e.getPlayer().getUniqueId());
    }
}

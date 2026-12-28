package com.example.customsurvival;

import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class CustomSurvivalPlugin extends JavaPlugin {
    private ChunkManager chunkManager;
    private LevelTagListener levelTag;
    private CropGrowthManager crops;
    private EggTracker eggTracker;
    private ShulkerQuickOpenListener quickOpen;

    @Override
    public void onEnable() {
        chunkManager = new ChunkManager(this);
        chunkManager.load();

        ChunkRecipes recipes = new ChunkRecipes(this);
        recipes.register();
        ExtraRecipes extraRecipes = new ExtraRecipes(this);
        extraRecipes.register();

        NoDropStore noDropStore = new NoDropStore(this);
        WorldEditFeature worldEdit = new WorldEditFeature(this, chunkManager, noDropStore);
        SmeltingListener smelting = new SmeltingListener(this);
        levelTag = new LevelTagListener(this);

        ChunkCommands commands = new ChunkCommands(chunkManager, recipes);
        getCommand("chunkbuy").setExecutor(commands);
        getCommand("chunkmanage").setExecutor(commands);
        getCommand("chunkedit").setExecutor(worldEdit);
        getCommand("chunkedit").setTabCompleter(worldEdit);
        getCommand("smeltgive").setExecutor(smelting);
        getCommand("mychunks").setExecutor(new MyChunksCommand(this, chunkManager));
        getCommand("invsee").setExecutor(new InventoryViewCommand(this));
        TeleportRequests teleports = new TeleportRequests();
        getCommand("tpa").setExecutor(teleports);
        getCommand("tpaccept").setExecutor(teleports);
        getCommand("tpdeny").setExecutor(teleports);
        getCommand("leveltransfer").setExecutor(new LevelTransferCommand());

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new ProtectionListener(chunkManager), this);
        pm.registerEvents(new GuiListener(), this);
        pm.registerEvents(new EnchantListener(), this);
        pm.registerEvents(new XpListener(), this);
        pm.registerEvents(new BowListener(), this);
        pm.registerEvents(worldEdit, this);
        pm.registerEvents(new NoDropListener(noDropStore), this);
        pm.registerEvents(smelting, this);
        pm.registerEvents(levelTag, this);
        pm.registerEvents(recipes, this);
        pm.registerEvents(new DragonEggListener(), this);
        pm.registerEvents(new ProtectionScaleListener(), this);

        pm.registerEvents(extraRecipes, this);
        crops = new CropGrowthManager(this);
        pm.registerEvents(crops, this);
        crops.start();

        RespawnCompassListener compass = new RespawnCompassListener(this);
        pm.registerEvents(compass, this);
        compass.start();
        pm.registerEvents(new VillagerListener(this), this);
        pm.registerEvents(teleports, this);
        pm.registerEvents(new BookDiscountListener(this), this);
        pm.registerEvents(new AnvilCostListener(this), this);
        pm.registerEvents(new CompatEnchantListener(), this);
        pm.registerEvents(new ShulkerNestListener(), this);
        quickOpen = new ShulkerQuickOpenListener(this);
        pm.registerEvents(quickOpen, this);
        pm.registerEvents(new DarkPlantingListener(), this);

        levelTag.start();

        eggTracker = new EggTracker(this);
        eggTracker.start();
        pm.registerEvents(eggTracker, this);

        EggGuard eggGuard = new EggGuard();
        pm.registerEvents(eggGuard, this);
        getServer().getScheduler().runTaskTimer(this, eggGuard, 5L, 5L);
        getCommand("eggfind").setExecutor(new EggFindCommand(eggTracker));

        getServer().getScheduler().runTaskTimer(this, new DragonEggTask(), 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, new EggAnnounceTask(eggTracker), 6000L, 6000L); // 5분
    }

    @Override
    public void onDisable() {
        if (quickOpen != null) {
            quickOpen.closeAll();
        }
        if (levelTag != null) {
            levelTag.stop();
        }
        if (crops != null) {
            crops.stop();
        }
        if (eggTracker != null) {
            eggTracker.rememberAllLoaded();
            eggTracker.save();
        }
        if (chunkManager != null) {
            chunkManager.save();
        }
    }
}

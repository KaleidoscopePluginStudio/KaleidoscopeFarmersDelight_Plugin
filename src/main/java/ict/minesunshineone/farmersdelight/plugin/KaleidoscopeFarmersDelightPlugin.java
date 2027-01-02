package ict.minesunshineone.farmersdelight.plugin;

import ict.minesunshineone.farmersdelight.block.CanvasSignListener;
import ict.minesunshineone.farmersdelight.block.CanvasSignItemBehavior;
import ict.minesunshineone.farmersdelight.block.CanvasSignSupports;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureBehaviors;
import net.momirealms.craftengine.core.item.behavior.ItemBehaviors;
import ict.minesunshineone.farmersdelight.block.behavior.BasketBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.BuildingBehaviors;
import ict.minesunshineone.farmersdelight.block.behavior.CabinetBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.CabinetDoorProperty;
import ict.minesunshineone.farmersdelight.block.behavior.CookingPotBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.CuttingBoardBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.FdCropBehaviors;
import ict.minesunshineone.farmersdelight.block.behavior.FeastBehavior;
import ict.minesunshineone.farmersdelight.block.CookwareShape;
import ict.minesunshineone.farmersdelight.block.FoodShapes;
import net.kaleidoscope.lib.block.GuardedBlockItemBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.PieBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.SkilletBehavior;
import ict.minesunshineone.farmersdelight.block.behavior.SoilBehaviors;
import ict.minesunshineone.farmersdelight.block.behavior.SupportBehaviors;
import ict.minesunshineone.farmersdelight.block.behavior.StoveBehavior;
import ict.minesunshineone.farmersdelight.block.entity.CampfireCookingHelper;
import ict.minesunshineone.farmersdelight.block.entity.CookingPotController;
import ict.minesunshineone.farmersdelight.fluid.JugController;
import ict.minesunshineone.farmersdelight.effect.FarmersDelightEffects;
import ict.minesunshineone.farmersdelight.interop.CookeryInterop;
import ict.minesunshineone.farmersdelight.item.FarmersDelightItemListener;
import ict.minesunshineone.farmersdelight.recipe.CookingPotRecipes;
import ict.minesunshineone.farmersdelight.recipe.CuttingBoardRecipes;
import ict.minesunshineone.farmersdelight.ui.FarmersDelightBlockHud;
import ict.minesunshineone.farmersdelight.ui.FarmersDelightRecipeGuide;
import ict.minesunshineone.farmersdelight.world.FarmerTradeListener;
import java.util.List;
import java.util.Set;
import net.kaleidoscope.lib.block.ClientShapes;
import net.kaleidoscope.lib.block.CropRegistry;
import net.kaleidoscope.lib.compat.CompatLoader;
import net.kaleidoscope.lib.effect.SourceFoodEffectProfiles;
import net.kaleidoscope.lib.hud.BlockHudService;
import net.kaleidoscope.lib.hud.BlockHudSnapshot;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.plugin.ContentInstaller;
import net.kaleidoscope.lib.plugin.IntegrationStatus;
import net.kaleidoscope.lib.plugin.KaleidoscopeUpdateChecker;
import net.kaleidoscope.lib.recipe.ConditionalCraftingRecipes;
import net.kaleidoscope.lib.world.SourceFeatureDecoration;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviors;
import net.momirealms.craftengine.core.util.Key;

/**
 * Kaleidoscope: Farmer's Delight (森罗物语：农夫乐事)
 * Built on kaleidoscope-lib (API 18) + CraftEngine 26.12 with full bidirectional KaleidoscopeCookery interoperability.
 */
public final class KaleidoscopeFarmersDelightPlugin extends AddonPlugin {
    private FarmersDelightEffects effects;
    private CookingPotRecipes cookingPotRecipes;
    private CuttingBoardRecipes cuttingBoardRecipes;
    private FarmersDelightItemListener itemListener;
    private List<net.kaleidoscope.lib.recipe.RecipeHub.Station> guideStations = List.of();
    private volatile double organicCompostBaseChance = 0.05;
    private volatile double richSoilBonusChance = 0.20;
    private volatile double backstabbingBonusPerLevel = 0.40;
    public List<net.kaleidoscope.lib.recipe.RecipeHub.Station> guideStations() { return guideStations; }
    public double organicCompostBaseChance() { return organicCompostBaseChance; }
    public double richSoilBonusChance() { return richSoilBonusChance; }
    public double backstabbingBonusPerLevel() { return backstabbingBonusPerLevel; }

    @Override
    public void reloadConfig() {
        super.reloadConfig();
        refreshPassives();
    }

    private void refreshPassives() {
        this.organicCompostBaseChance = getConfig().getDouble("passives.organic-compost-base-chance", 0.05);
        this.richSoilBonusChance = getConfig().getDouble("passives.rich-soil-bonus-chance", 0.20);
        this.backstabbingBonusPerLevel = getConfig().getDouble("passives.backstabbing-bonus-per-level", 0.40);
    }

    @Override
    public String namespace() {
        return FarmersDelightIds.NAMESPACE;
    }

    @Override
    public String commandName() {
        return "kfd";
    }

    @Override
    public FarmersDelightEffects effects() {
        return this.effects;
    }

    public CookingPotRecipes cookingPotRecipes() {
        return this.cookingPotRecipes;
    }

    public CuttingBoardRecipes cuttingBoardRecipes() {
        return this.cuttingBoardRecipes;
    }

    @Override
    protected ContentInstaller.EntryFilter managedPackFilter(ContentInstaller.EntryFilter base) throws java.io.IOException {
        return NativeCanvasSigns.filter(this, base);
    }

    @Override
    protected boolean useManagedContentInstaller() {
        return true;
    }

    @Override
    protected boolean registerWorkstationSystem() {
        return false;
    }

    @Override
    protected boolean registerSourceLootSystem() {
        return true;
    }

    @Override
    protected boolean registerNativeItemUses() {
        return true;
    }

    @Override
    protected int requiredLibApiLevel() {
        return 18;
    }

    @Override
    protected List<String> requiredBlockPaths() {
        return List.of("stove", "cooking_pot", "skillet", "cutting_board", "organic_compost", "rich_soil", "cabbages", "onions", "jug", "glass_jug");
    }

    @Override
    protected KaleidoscopeUpdateChecker.ReleaseTarget updateCheckTarget() {
        return new KaleidoscopeUpdateChecker.ReleaseTarget(
                "森罗物语 · 农夫乐事",
                "KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin",
                "");
    }

    @Override
    protected Set<String> additionalStations() {
        return FarmersDelightRecipeGuide.stationIds();
    }

    @Override
    protected List<String> additionalRecipeDescriptions(String station) {
        return net.kaleidoscope.lib.recipe.CraftEngineRecipeEntries.describeStations(guideStations, station);
    }

    @Override
    protected List<String> completeCommand(org.bukkit.command.CommandSender sender, String[] args) {
        var options = new java.util.ArrayList<>(super.completeCommand(sender, args));
        if (args.length == 1) {
            if ("stats".startsWith(args[0])) options.add("stats");
            if ("journal".startsWith(args[0]) && net.kaleidoscope.lib.recipe.RecipePermissions.canBrowse(sender, namespace())) {
                options.add("journal");
            }
            if (sender.hasPermission(namespace() + ".admin") && "edit".startsWith(args[0])) options.add("edit");
        }
        if (args.length == 2 && args[0].equals("edit") && sender.hasPermission(namespace() + ".admin")) {
            return List.of("pot", "board").stream().filter(s -> s.startsWith(args[1])).toList();
        }
        return options;
    }

    @Override
    protected boolean executeCommand(org.bukkit.command.CommandSender sender, String label, String[] args) {
        if (args.length > 0 && "edit".equalsIgnoreCase(args[0])) {
            if (!sender.hasPermission(namespace() + ".admin")) { sender.sendMessage("没有配方编辑权限。"); return true; }
            ict.minesunshineone.farmersdelight.recipe.RecipeEditor.edit(this, sender, args);
            return true;
        }
        if (args.length == 1 && "journal".equalsIgnoreCase(args[0]) && sender instanceof org.bukkit.entity.Player player) {
            if (net.kaleidoscope.lib.recipe.RecipePermissions.canBrowse(player, namespace())) {
                ict.minesunshineone.farmersdelight.progress.FarmProgress.journal(this, player);
            } else sender.sendMessage("没有查看农夫乐事食谱的权限。");
            return true;
        }
        if (args.length == 1 && "stats".equalsIgnoreCase(args[0]) && sender instanceof org.bukkit.entity.Player player) {
            ict.minesunshineone.farmersdelight.progress.FarmProgress.report(player);
            return true;
        }
        if (args.length == 1 && "migration-export".equalsIgnoreCase(args[0])) {
            ict.minesunshineone.farmersdelight.migration.MigrationCatalog.export(this, sender);
            return true;
        }
        return super.executeCommand(sender, label, args);
    }

    @Override
    public void onEnable() {
        super.onEnable();
        if (!isEnabled()) return;
        refreshPassives();

        var progress = new ict.minesunshineone.farmersdelight.progress.FarmProgress(this);
        getServer().getPluginManager().registerEvents(progress, this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            try {
                var placeholders = new ict.minesunshineone.farmersdelight.progress.FarmPlaceholders(this);
                if (placeholders.register()) manage(placeholders::unregister);
            } catch (RuntimeException | LinkageError unavailable) {
                getLogger().warning("PlaceholderAPI integration unavailable: " + unavailable.getMessage());
            }
        }
        registerEffectsAndFoods(progress);
        registerRecipes();
        registerBlockBehaviorsAndCrops();
        registerWorldAndListeners();
        registerInteropAndHud();
    }

    private void registerEffectsAndFoods(ict.minesunshineone.farmersdelight.progress.FarmProgress progress) {
        this.effects = manage(new FarmersDelightEffects(this));
        this.effects.start();

        this.itemListener = new FarmersDelightItemListener(this);
        getServer().getPluginManager().registerEvents(this.itemListener, this);

        registerSourceFoods(new SourceFoodEffectProfiles(this),
                this.itemListener::onConsumed,
                (actor, food) -> {
                    if (actor instanceof org.bukkit.entity.Player player && org.bukkit.Bukkit.isOwnedByCurrentRegion(player)) {
                        progress.consumed(player, net.kaleidoscope.lib.item.Items.id(food));
                    }
                });
    }

    private void registerRecipes() {
        this.cookingPotRecipes = new CookingPotRecipes(this);
        this.cuttingBoardRecipes = new CuttingBoardRecipes(this);
        registerManagedParser(this.cookingPotRecipes);
        registerManagedParser(this.cuttingBoardRecipes);

        ConditionalCraftingRecipes conditionalCrafting = manage(new ConditionalCraftingRecipes(
                Key.of(FarmersDelightIds.NAMESPACE + ":conditional_crafting"),
                "farmersdelight conditional crafting"));
        registerManagedParser(conditionalCrafting);
        IntegrationStatus.register(this, "条件合成", () -> "已激活 " + conditionalCrafting.activeIds().size());
        getServer().getPluginManager().registerEvents(conditionalCrafting, this);

        guideStations = FarmersDelightRecipeGuide.stations(cookingPotRecipes, cuttingBoardRecipes);
        registerRecipeHub(
                "农夫乐事",
                FarmersDelightIds.COOKING_POT,
                List.of("厨锅烹煮、砧板切配与拆解、炉灶/煎锅炙烤及农夫合成"),
                guideStations
        );
        registerRecipeBrowser();
    }

    private void registerBlockBehaviorsAndCrops() {
        CabinetDoorProperty.register();
        var signs = manage(new CanvasSignSupports(this));
        getServer().getPluginManager().registerEvents(signs, this);
        getServer().getPluginManager().registerEvents(new CanvasSignListener(this, signs), this);
        var signKey = Key.of(FarmersDelightIds.NAMESPACE + ":canvas_sign");
        FurnitureBehaviors.register(signKey, (definition, section) -> signs.template(definition));
        ItemBehaviors.register(signKey, (pack, path, id, section) ->
                new CanvasSignItemBehavior(section.getNonNullIdentifier("furniture"), signs));
        ItemBehaviors.register(Key.of(namespace() + ":place_on_block"), (pack, path, id, section) ->
                new GuardedBlockItemBehavior(id, section.getNonNullIdentifier("block")));
        var jug = Key.of(namespace() + ":jug");
        ItemBehaviors.register(jug, (pack, path, id, section) ->
                new ict.minesunshineone.farmersdelight.fluid.JugItemBehavior(id, this));
        BlockBehaviors.register(jug, (block, cfg) -> new ict.minesunshineone.farmersdelight.fluid.JugBehavior(block, this));
        getServer().getPluginManager().registerEvents(new ict.minesunshineone.farmersdelight.fluid.JugEvents(this), this);
        for (String path : List.of("tray", "egg_carton")) {
            BlockBehaviors.register(Key.of(namespace() + ":" + path), (block, cfg) -> new BuildingBehaviors.SimpleBehavior(block));
        }
        // Workstations & storage
        BlockBehaviors.register(Key.of(FarmersDelightIds.STOVE), (block, cfg) -> new StoveBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.COOKING_POT), (block, cfg) -> new CookingPotBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.SKILLET), (block, cfg) -> new SkilletBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.CUTTING_BOARD), (block, cfg) -> new CuttingBoardBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":basket"), (block, cfg) -> new BasketBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":cabinet"), (block, cfg) -> new CabinetBehavior(block, this));

        // Pastries & Feasts
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":pie"), (block, cfg) -> new PieBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":feast"), (block, cfg) -> new FeastBehavior(block));

        // Building & utility
        BlockBehaviors.register(Key.of(FarmersDelightIds.ROPE), (block, cfg) -> new BuildingBehaviors.RopeBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.SAFETY_NET), (block, cfg) -> new BuildingBehaviors.SimpleBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.ROPE_FENCE), (block, cfg) -> new BuildingBehaviors.RopeFenceBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.ROPE_FENCE_GATE), (block, cfg) -> new BuildingBehaviors.RopeFenceGateBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":bale"), (block, cfg) ->
                new BuildingBehaviors.OrientedBehavior(block, context -> context.getClickedFace()));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":tatami"), (block, cfg) ->
                new BuildingBehaviors.OrientedBehavior(block, context -> context.getClickedFace().opposite()));
        BlockBehaviors.register(Key.of(FarmersDelightIds.CANVAS_RUG), (block, cfg) -> new BuildingBehaviors.SimpleBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.HALF_TATAMI_MAT), (block, cfg) -> new BuildingBehaviors.TatamiMatBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.FULL_TATAMI_MAT), (block, cfg) -> new BuildingBehaviors.FullTatamiMatBehavior(block));

        // Soil & compost
        BlockBehaviors.register(Key.of(FarmersDelightIds.ORGANIC_COMPOST), (block, cfg) -> new SoilBehaviors.OrganicCompostBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.RICH_SOIL), (block, cfg) -> new SoilBehaviors.RichSoilBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.RICH_SOIL_FARMLAND), (block, cfg) -> new SoilBehaviors.RichSoilFarmlandBehavior(block, this));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":colony_support"), (block, cfg) -> new SupportBehaviors.Colony(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":wild_rice"), (block, cfg) -> new SupportBehaviors.WildRice(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":mushroom_colony"), (block, cfg) -> new SoilBehaviors.MushroomColonyBehavior(block));

        // Crops
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":fd_crop"), (block, cfg) -> {
            String path = block.id().value();
            String produce = "cabbages".equals(path) ? FarmersDelightIds.NAMESPACE + ":cabbage" : FarmersDelightIds.NAMESPACE + ":onion";
            return new FdCropBehaviors.StandardCropBehavior(block, cfg, 7, produce, 0);
        });
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":budding_tomato"), (block, cfg) -> new FdCropBehaviors.BuddingTomatoBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":tomato_vine"), (block, cfg) -> new FdCropBehaviors.TomatoVineBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":rice_crop"), (block, cfg) -> new FdCropBehaviors.RiceCropBehavior(block));
        BlockBehaviors.register(Key.of(FarmersDelightIds.NAMESPACE + ":rice_panicles"),
                (block, cfg) -> new FdCropBehaviors.StandardCropBehavior(block, cfg, 3, FarmersDelightIds.NAMESPACE + ":rice_panicle", 0));

        // Register logical crops into shared CropRegistry
        CropRegistry.registerAge(this, FarmersDelightIds.CABBAGES, 7, true, true,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".cabbages", "卷心菜作物"));
        CropRegistry.registerAge(this, FarmersDelightIds.ONIONS, 7, true, true,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".onions", "洋葱作物"));
        CropRegistry.registerAge(this, FarmersDelightIds.BUDDING_TOMATOES, 4, true, false,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".budding_tomatoes", "番茄幼苗"));
        CropRegistry.registerAge(this, FarmersDelightIds.TOMATOES, 3, true, true,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".tomatoes", "番茄藤"));
        CropRegistry.registerAge(this, FarmersDelightIds.TOMATOES_ON_ROPE, 3, true, true,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".tomatoes_on_rope", "绳上番茄藤"));
        CropRegistry.registerAge(this, FarmersDelightIds.RICE, 3, true, false,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".rice", "水稻"));
        CropRegistry.registerAge(this, FarmersDelightIds.RICE_PANICLES, 3, true, true,
                BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".rice_panicles", "稻穗"));

        // Custom shapes for compact blocks & crops
        manage(ClientShapes.instance().register(this,
                BuildingBehaviors.RopeBehavior.class,
                BuildingBehaviors.RopeFenceBehavior.class,
                BuildingBehaviors.RopeFenceGateBehavior.class,
                BuildingBehaviors.SimpleBehavior.class, BuildingBehaviors.TatamiMatBehavior.class,
                PieBehavior.class, FeastBehavior.class, CuttingBoardBehavior.class,
                SkilletBehavior.class, CookingPotBehavior.class,
                FdCropBehaviors.StandardCropBehavior.class,
                FdCropBehaviors.BuddingTomatoBehavior.class,
                FdCropBehaviors.TomatoVineBehavior.class,
                FdCropBehaviors.RiceCropBehavior.class));
        manage(ClientShapes.instance().register(this, ict.minesunshineone.farmersdelight.fluid.JugBehavior.class));
        for (String id : List.of("jug", "glass_jug")) {
            registerBlockShape(namespace() + ":" + id, state -> new double[][]{
                    {2, 0, 2, 14, 12, 14}, {5, 12, 5, 11, 16, 11}}, true);
        }
        registerBlockShape(namespace() + ":tray", state -> new double[][]{{0, 0, 0, 16, 2, 16}}, true);
        registerBlockShape(namespace() + ":egg_carton", state -> new double[][]{{1, 0, 2, 15, 7, 14}}, true);
        registerFixedBlockShape(new BuildingBehaviors.ConnectedShape(false));
        registerFixedBlockShape(new BuildingBehaviors.ConnectedShape(true));
        registerFixedBlockShape(new BuildingBehaviors.GateShape());
        registerBlockShape(FarmersDelightIds.CANVAS_RUG, state -> new double[][]{{0, 0, 0, 16, 1, 16}}, true);
        for (String mat : List.of(FarmersDelightIds.FULL_TATAMI_MAT, FarmersDelightIds.HALF_TATAMI_MAT)) {
            registerBlockShape(mat, state -> new double[][]{{0, 0, 0, 16, 2, 16}}, true);
        }
        registerBlockShape(FarmersDelightIds.CUTTING_BOARD, state -> new double[][]{{1, 0, 1, 15, 1, 15}}, true);
        registerFixedBlockShape(new CookwareShape(FarmersDelightIds.SKILLET, 1, 4));
        registerFixedBlockShape(new CookwareShape(FarmersDelightIds.COOKING_POT, 2, 10));
        registerBlockShape(FarmersDelightIds.SAFETY_NET, state -> new double[][]{{0, 7, 0, 16, 9, 16}}, true);
        for (String pieId : FarmersDelightIds.PIES) {
            registerBlockShape(pieId, FoodShapes::pie, true);
        }
        for (String feastId : FarmersDelightIds.FEASTS) {
            registerBlockShape(feastId, FoodShapes::feast, true);
        }
    }

    private void registerWorldAndListeners() {
        var pm = getServer().getPluginManager();
        pm.registerEvents(new CookingPotBehavior.GuiListener(), this);
        pm.registerEvents(new ict.minesunshineone.farmersdelight.item.HandCooking(this), this);
        pm.registerEvents(new CabinetBehavior.CloseListener(), this);
        pm.registerEvents(new BuildingBehaviors.WorldMechanicsListener(), this);
        pm.registerEvents(new FarmerTradeListener(this), this);
        pm.registerEvents(CampfireCookingHelper.cacheInvalidator(), this);
        manage(CampfireCookingHelper::clearCache);
        manage(CookingPotController::clearLoaded);
        manage(JugController::clearLoaded);

        SourceFeatureDecoration wildCrops = manage(new SourceFeatureDecoration(getClassLoader(), List.of(
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_cabbages", "VEGETAL_DECORATION", 0),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_onions", "VEGETAL_DECORATION", 1),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_tomatoes", "VEGETAL_DECORATION", 2),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_carrots", "VEGETAL_DECORATION", 3),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_potatoes", "VEGETAL_DECORATION", 4),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":wild_beetroots", "VEGETAL_DECORATION", 5),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":sandy_shrub", "VEGETAL_DECORATION", 6),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":brown_mushroom_colony", "VEGETAL_DECORATION", 7),
                new SourceFeatureDecoration.Profile(FarmersDelightIds.NAMESPACE + ":red_mushroom_colony", "VEGETAL_DECORATION", 8)
        ), features().bind("wild-crop-worldgen")));
        pm.registerEvents(wildCrops, this);
        if (features().enabled("village-compost")) {
            var villages = CompatLoader.createFrom(KaleidoscopeFarmersDelightPlugin.class,
                    "ict.minesunshineone.farmersdelight.world.VillageCompost", org.bukkit.event.Listener.class);
            manage((AutoCloseable) villages);
            pm.registerEvents(villages, this);
        }
    }

    private void registerInteropAndHud() {
        CookeryInterop interop = manage(new CookeryInterop(this));
        interop.register();
        BlockHudService.instance().register(this, 60, FarmersDelightBlockHud::provide);
    }
}

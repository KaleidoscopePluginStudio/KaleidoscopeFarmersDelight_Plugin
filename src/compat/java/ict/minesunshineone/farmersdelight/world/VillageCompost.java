package ict.minesunshineone.farmersdelight.world;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProcessorRule;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Supplement vanilla village house pools without replacing another pack's pool JSON. */
public final class VillageCompost implements Listener, AutoCloseable {
    private static final Map<String, Integer> WEIGHTS = Map.of("plains", 5, "snowy", 3, "savanna", 4, "desert", 3, "taiga", 4);
    private final List<Runnable> removals = new ArrayList<>();

    @EventHandler(priority = EventPriority.MONITOR)
    public synchronized void loaded(CraftEngineReloadEvent event) {
        close();
        // Markers only occur in these five templates. Resolve the server's current CE palette, never persist numeric IDs.
        var rules = List.of(
                rule(Blocks.ROOTED_DIRT, FarmersDelightIds.RICH_SOIL, null, 0),
                rule(Blocks.MUD_BRICKS, FarmersDelightIds.RICH_SOIL_FARMLAND, "moisture", 7),
                rule(Blocks.MUD, FarmersDelightIds.ORGANIC_COMPOST, "composting", 0),
                rule(Blocks.PACKED_MUD, FarmersDelightIds.ORGANIC_COMPOST, "composting", 1),
                rule(Blocks.TERRACOTTA, FarmersDelightIds.ORGANIC_COMPOST, "composting", 2),
                rule(Blocks.CLAY, FarmersDelightIds.ORGANIC_COMPOST, "composting", 3),
                rule(Blocks.WHEAT, FarmersDelightIds.CABBAGES, "age", 0),
                rule(Blocks.BEETROOTS, FarmersDelightIds.TOMATOES, "age", 0),
                rule(Blocks.CARROTS, FarmersDelightIds.ONIONS, "age", 0),
                rule(Blocks.RED_MUSHROOM_BLOCK, FarmersDelightIds.BROWN_MUSHROOM_COLONY, "age", 3));
        var processors = Holder.direct(new StructureProcessorList(List.of(new RuleProcessor(rules))));
        Object registry = RegistryCompat.lookupOrThrow(Registries.TEMPLATE_POOL);
        try {
            // Replace the expanded list atomically (copy-on-write) so concurrent worldgen workers never see in-place mutation.
            Field field = StructureTemplatePool.class.getDeclaredField("templates");
            field.setAccessible(true);
            for (var entry : WEIGHTS.entrySet()) {
                String biome = entry.getKey();
                Object pool = RegistryCompat.getValue(registry, Key.of("minecraft:village/" + biome + "/houses"));
                if (pool == null) continue;
                NamespacedKey template = new NamespacedKey(FarmersDelightIds.NAMESPACE, "village/houses/" + biome + "_compost_pile");
                // Older Paper versions require manual datapack installation; never add a missing house to a pool.
                if (Bukkit.getStructureManager().loadStructure(template) == null) continue;
                var piece = StructurePoolElement.single(template.toString(), processors)
                        .apply(StructureTemplatePool.Projection.RIGID);
                @SuppressWarnings("unchecked")
                List<StructurePoolElement> choices = (List<StructurePoolElement>) field.get(pool);
                List<StructurePoolElement> updated = new ArrayList<>(choices.size() + entry.getValue());
                updated.addAll(choices);
                updated.addAll(Collections.nCopies(entry.getValue(), piece));
                field.set(pool, choices.getClass().getConstructor(java.util.Collection.class).newInstance(updated));
                removals.add(() -> {
                    try {
                        @SuppressWarnings("unchecked")
                        List<StructurePoolElement> current = (List<StructurePoolElement>) field.get(pool);
                        List<StructurePoolElement> restored = new ArrayList<>(current.size());
                        for (StructurePoolElement candidate : current) {
                            if (candidate != piece) restored.add(candidate);
                        }
                        field.set(pool, current.getClass().getConstructor(java.util.Collection.class).newInstance(restored));
                    } catch (ReflectiveOperationException ignored) {
                    }
                });
            }
            if (removals.size() != WEIGHTS.size()) {
                event.plugin().logger().warn("Village compost: installed " + removals.size() + "/" + WEIGHTS.size()
                        + " house pools; check village-data.zip and enabled village pools");
            }
        } catch (ReflectiveOperationException | RuntimeException failure) {
            close();
            throw new IllegalStateException("Could not extend village house pools", failure);
        }
    }

    private static ProcessorRule rule(Block marker, String id, String property, int value) {
        var definition = CraftEngineBlocks.byId(Key.of(id));
        if (definition == null) throw new IllegalStateException("Missing village block " + id);
        var state = definition.defaultState();
        if (property != null) state = state.with(state.<Integer>getProperty(property), value);
        return new ProcessorRule(new BlockMatchTest(marker), AlwaysTrueTest.INSTANCE, (BlockState) state.customBlockState().minecraftState());
    }

    @Override public synchronized void close() {
        removals.forEach(Runnable::run);
        removals.clear();
    }
}

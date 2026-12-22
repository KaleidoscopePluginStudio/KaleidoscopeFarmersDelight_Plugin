package ict.minesunshineone.farmersdelight.migration;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.VersionHelper;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.Plugin;

/** Read the installed CE definitions, never a world's data. Only the local server console may export. */
public final class MigrationCatalog {
    private MigrationCatalog() { }

    public static void export(Plugin owner, CommandSender sender) {
        if (!(sender instanceof ConsoleCommandSender)) {
            sender.sendMessage("请从服务器控制台执行此命令。");
            return;
        }
        if (CraftEngine.instance().isReloading()) {
            sender.sendMessage("请在 CraftEngine 加载完成后再导出。");
            return;
        }
        try {
            var entries = new ArrayList<String>();
            int blocks = 0, items = 0;
            for (var entry : CraftEngineBlocks.loadedBlocks().entrySet()) {
                if (!FarmersDelightIds.NAMESPACE.equals(entry.getKey().namespace())) continue;
                for (var state : entry.getValue().variantProvider().states()) {
                    entries.add("B\t" + state + "\t" + (state.hasConstantBlockEntityRenderer() ? 1 : 0)
                            + "\t" + (state.hasBlockEntity() ? 1 : 0));
                    blocks++;
                }
            }
            for (var key : CraftEngineItems.loadedItems().keySet()) {
                if (!FarmersDelightIds.NAMESPACE.equals(key.namespace())) continue;
                var stack = Items.create(key.asString(), 1);
                if (stack == null || stack.isEmpty() || !key.asString().equals(Items.id(stack))) {
                    throw new IOException("Cannot build " + key);
                }
                entries.add("I\t" + key.asString() + "\t" + stack.getMaxStackSize() + "\t" + Items.encodeBytes(stack));
                items++;
            }
            if (items == 0 || blocks == 0 || CraftEngine.instance().isReloading()) throw new IOException("CE not ready");
            Collections.sort(entries);
            entries.addFirst("KFD1\t" + VersionHelper.WORLD_VERSION);
            Path folder = owner.getDataFolder().toPath();
            Path temp = Files.createTempFile(folder, "migration-", ".tmp");
            try {
                Files.write(temp, entries);
                Files.move(temp, folder.resolve("migration-target.tsv"), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temp);
            }
            sender.sendMessage("KFD migration-target.tsv: states=" + blocks + ", items=" + items);
        } catch (IOException | RuntimeException failure) {
            owner.getLogger().log(java.util.logging.Level.SEVERE, "Migration export failed; do not use a stale catalog", failure);
        }
    }
}

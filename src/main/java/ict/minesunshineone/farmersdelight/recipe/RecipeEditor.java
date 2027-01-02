package ict.minesunshineone.farmersdelight.recipe;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.kaleidoscope.lib.fluid.FluidTank;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.util.AtomicFiles;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import org.bukkit.command.CommandSender;

/** Admin-only editor for explicitly named, separate CE recipe files. Never edits bundled definitions. */
public final class RecipeEditor {
    private RecipeEditor() { }
    private static final String HELP = "/kfd edit pot <名称> <产物> <数量> <容器或-> <耗时tick> <1~6个原料>\n"
            + "/kfd edit board <名称> <产物> <数量> <工具类型> <原料>\n/kfd edit <pot|board> <名称> enable|disable";
    private static final Set<String> TOOLS = Set.of("knife", "axe", "pickaxe", "shovel", "hoe", "shears");

    public static synchronized void edit(KaleidoscopeFarmersDelightPlugin plugin, CommandSender sender, String[] args) {
        if (args.length < 4 || !Set.of("pot", "board").contains(args[1]) || !args[2].matches("[a-z0-9_-]{1,48}")) {
            sender.sendMessage(HELP); return;
        }
        if (CraftEngine.instance().isReloading()) { sender.sendMessage("请等待资源重载完成。"); return; }
        boolean pot = args[1].equals("pot");
        String name = args[1] + "_" + args[2];
        String prefix = plugin.namespace() + ":";
        String header = "# KFD editor: " + name + "\n" + prefix + (pot ? "cooking_pot_recipes" : "cutting_board_recipes")
                + ":\n  " + prefix + "editor/" + name + ":\n";
        Path folder = plugin.getDataFolder().toPath().resolveSibling("CraftEngine").resolve("resources")
                .resolve(plugin.namespace()).resolve("configuration/recipe/editor");
        Path target = folder.resolve(name + ".yml");
        try {
            if (Files.isSymbolicLink(folder) || Files.isSymbolicLink(target)) throw new IOException("不支持链接文件");
            boolean exists = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
            String previous = exists ? Files.readString(target) : "";
            if (exists && !previous.startsWith(header)) throw new IOException("不会覆盖手工配置文件");
            boolean disable = args.length == 4 && args[3].equals("disable");
            if (disable && !exists) { sender.sendMessage("找不到这条自定义配方。"); return; }
            String body;
            if (disable) {
                body = previous.substring(header.length());
                if (!body.startsWith("    enable: false\n")) body = "    enable: false\n" + body;
            } else if (args.length == 4 && args[3].equals("enable") && exists) {
                body = previous.substring(header.length());
                if (!body.startsWith("    enable: false\n") || body.lines().count() < 2) {
                    sender.sendMessage("没有可恢复的配方内容。"); return;
                }
                body = body.substring("    enable: false\n".length());
            } else body = render(args, pot);
            String next = header + body;
            if (!next.equals(previous)) AtomicFiles.writeAtomic(target, next.getBytes(StandardCharsets.UTF_8));
            sender.sendMessage("已保存 " + name + "，执行 /ce reload all 生效。请检查同材料配方冲突。");
        } catch (IllegalArgumentException invalid) { sender.sendMessage(HELP + "\n" + invalid.getMessage()); }
        catch (IOException failure) { sender.sendMessage("无法保存配方：" + failure.getMessage()); }
    }
    private static String item(String id) {
        if (!FluidTank.validId(id) || id.equals("minecraft:air") || Items.create(id, 1) == null) {
            throw new IllegalArgumentException("未注册的物品：" + id);
        }
        return id;
    }
    private static String render(String[] args, boolean pot) {
        if (pot ? args.length < 8 || args.length > 13 : args.length != 7) throw new IllegalArgumentException("参数数量不符");
        String result = item(args[3]);
        int count = Integer.parseInt(args[4]);
        if (count < 1 || count > Items.create(result, 1).getMaxStackSize()) throw new IllegalArgumentException("产物超出堆叠限制");
        if (!pot) {
            String tool = TOOLS.contains(args[5]) ? args[5] : item(args[5]);
            return "    ingredients: [" + item(args[6]) + "]\n    tool: " + tool
                    + "\n    results:\n      - id: " + result + "\n        count: " + count + "\n";
        }
        int ticks = Integer.parseInt(args[6]);
        if (ticks < 20 || ticks > 72000) throw new IllegalArgumentException("耗时须为 20~72000 tick");
        List<String> ingredients = Arrays.stream(args, 7, args.length).map(RecipeEditor::item).toList();
        return "    ingredients:\n      - " + String.join("\n      - ", ingredients) + "\n    result: " + result
                + "\n    count: " + count + "\n    time: " + ticks + "\n"
                + (args[5].equals("-") ? "" : "    container: " + item(args[5]) + "\n");
    }
}

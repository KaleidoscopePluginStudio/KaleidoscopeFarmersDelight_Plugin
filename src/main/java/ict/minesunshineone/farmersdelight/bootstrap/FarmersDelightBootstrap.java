package ict.minesunshineone.farmersdelight.bootstrap;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import net.kaleidoscope.lib.plugin.SourceDataBootstrap;

/** Local Paper PluginBootstrap ensuring kaleidoscope-lib API >= 18 and loading Backstabbing enchantment data. */
public final class FarmersDelightBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        try {
            net.kaleidoscope.lib.plugin.KaleidoscopeLibVersion.requireApiLevel(null, 18);
        } catch (NoClassDefFoundError | NoSuchMethodError missingApi) {
            throw new IllegalStateException("请先更新 KaleidoscopeCookeryPlugin（需要 kaleidoscope-lib API >= 18）", missingApi);
        }
        SourceDataBootstrap.register(context, "enchantment-data.zip", "enchantments");
        SourceDataBootstrap.register(context, "village-data.zip", "village");
        SourceDataBootstrap.register(context, "advancement-data.zip", "advancements");
    }
}

package ict.minesunshineone.farmersdelight.progress;

import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

/** Optional dependency: this class is only loaded when the host is enabled. */
public final class FarmPlaceholders extends PlaceholderExpansion {
    private final Plugin owner;
    public FarmPlaceholders(Plugin owner) { this.owner = owner; }
    @Override public String getIdentifier() { return "kfd"; }
    @Override public String getVersion() { return owner.getPluginMeta().getVersion(); }
    @Override public String getAuthor() { return String.join(", ", owner.getPluginMeta().getAuthors()); }
    @Override public boolean canRegister() { return true; }
    @Override public boolean persist() { return true; }
    @Override public String onRequest(OfflinePlayer user, String key) {
        var player = user == null ? null : user.getPlayer();
        if (player == null || !Bukkit.isOwnedByCurrentRegion(player)) return null;
        try { return Long.toString(FarmProgress.Counter.valueOf(key.toUpperCase(Locale.ROOT)).value(player)); }
        catch (IllegalArgumentException unknown) { return null; }
    }
}

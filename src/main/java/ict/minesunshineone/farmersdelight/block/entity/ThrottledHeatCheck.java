package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import org.bukkit.block.Block;

/** Throttled heat-source state shared by CookingPotController and SkilletController. */
final class ThrottledHeatCheck {
    private int cooldown;
    private boolean heated;

    boolean refresh(Block block) {
        this.heated = FarmersDelightIds.isHeated(block);
        this.cooldown = this.heated ? 5 : 10;
        return this.heated;
    }

    boolean check(Block block, boolean active) {
        if (--this.cooldown <= 0) {
            this.heated = FarmersDelightIds.isHeated(block);
            this.cooldown = (this.heated || active) ? 5 : 10;
        }
        return this.heated;
    }

    boolean cachedOrRefresh(Block block) {
        if (this.cooldown <= 0) {
            return refresh(block);
        }
        return this.heated;
    }

    void invalidate() {
        this.cooldown = 0;
    }
}

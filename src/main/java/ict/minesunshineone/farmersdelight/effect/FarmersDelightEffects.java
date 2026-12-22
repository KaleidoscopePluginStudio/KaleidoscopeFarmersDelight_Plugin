package ict.minesunshineone.farmersdelight.effect;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.Set;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.kaleidoscope.lib.effect.EffectCategory;
import net.kaleidoscope.lib.effect.LivingEffects;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/**
 * Farmer's Delight custom status effects integrated with kaleidoscope-lib EffectService & ClientEnhanced HUD:
 * - Nourishment: prevents hunger loss by zeroing exhaustion unless healing with saturation.
 * - Comfort: slow natural regeneration (1 HP / 80 ticks) regardless of hunger when saturation == 0 and no Regeneration.
 */
public final class FarmersDelightEffects extends LivingEffects implements AutoCloseable {
    private static final Set<String> IDS = Set.of(FarmersDelightIds.NOURISHMENT, FarmersDelightIds.COMFORT);
    private static final Attribute MAX_HEALTH = RegistryCompat.maxHealth();
    @SuppressWarnings("unchecked")
    private static final GameRule<Boolean> NATURAL_REGEN = resolveNaturalRegen();

    @SuppressWarnings("unchecked")
    private static GameRule<Boolean> resolveNaturalRegen() {
        for (String name : new String[]{"natural_health_regeneration", "naturalRegeneration"}) {
            GameRule<?> rule = GameRule.getByName(name);
            if (rule != null && rule.getType() == Boolean.class) {
                return (GameRule<Boolean>) rule;
            }
        }
        return null;
    }

    private static boolean naturalRegeneration(World world) {
        return NATURAL_REGEN == null || Boolean.TRUE.equals(world.getGameRuleValue(NATURAL_REGEN));
    }

    public FarmersDelightEffects(KaleidoscopeFarmersDelightPlugin plugin) {
        super(plugin, plugin.namespace());
    }

    @Override
    protected Set<String> supported() {
        return IDS;
    }

    @Override
    public EffectCategory effectCategory(String id) {
        return EffectCategory.BENEFICIAL;
    }

    @Override
    protected int effectColor(String id) {
        return switch (id) {
            case FarmersDelightIds.NOURISHMENT -> 0xF3B300;
            case FarmersDelightIds.COMFORT -> 0xDDFF95;
            default -> -1;
        };
    }

    @Override
    protected void changed(LivingEntity actor) { }

    @Override
    protected void tick(LivingEntity actor, int tick) {
        if (has(actor, FarmersDelightIds.NOURISHMENT) && actor instanceof Player player) {
            double maxHealth = maxHealth(player);
            boolean healingWithSaturation = naturalRegeneration(player.getWorld())
                    && player.getHealth() < maxHealth
                    && player.getSaturation() > 0.0f;
            if (!healingWithSaturation && player.getExhaustion() > 0.0f) {
                player.setExhaustion(0.0f);
            }
        }
        if (has(actor, FarmersDelightIds.COMFORT) && remaining(actor, FarmersDelightIds.COMFORT) % 80 == 0) {
            if (actor.hasPotionEffect(PotionEffectType.REGENERATION)) {
                return;
            }
            if (actor instanceof Player player && player.getSaturation() > 0.0f) {
                return;
            }
            double max = maxHealth(actor);
            if (actor.getHealth() < max && actor.getHealth() > 0.0) {
                actor.setHealth(Math.min(max, actor.getHealth() + 1.0));
            }
        }
    }

    private static double maxHealth(LivingEntity entity) {
        AttributeInstance inst = MAX_HEALTH == null ? null : entity.getAttribute(MAX_HEALTH);
        return inst == null ? 20.0 : inst.getValue();
    }
}

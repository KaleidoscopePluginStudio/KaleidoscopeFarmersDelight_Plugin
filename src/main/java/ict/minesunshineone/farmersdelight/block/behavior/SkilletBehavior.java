package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.SkilletController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;

/** CraftEngine behavior for placed Skillet block. */
public final class SkilletBehavior extends CookwareBehavior {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public SkilletBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition, false);
        this.plugin = plugin;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || !FdBehaviorGuards.isMainHand(context)) {
            return InteractionResult.PASS;
        }
        var hit = FdBehaviorGuards.interact(this.plugin, context, Flag.INTERACT);
        if (hit == null) return InteractionResult.FAIL;
        SkilletController controller = FdBehaviorGuards.controller(context, hit.pos(), SkilletController.class, this.controllerId);
        return controller != null && controller.interact(hit.player())
                ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.PASS;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new SkilletController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }
}

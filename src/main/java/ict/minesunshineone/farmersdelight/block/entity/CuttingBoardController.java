package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import ict.minesunshineone.farmersdelight.recipe.CuttingBoardRecipes;
import java.util.List;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Farmer's Delight Cutting Board BlockEntity: 1-item display with cutting, salvaging, and tool carving. */
public final class CuttingBoardController extends FdBlockEntityController {
    private ItemStack stored = ItemStack.empty();
    private boolean itemCarved;
    private final ItemDisplaySlots display;

    public CuttingBoardController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity, plugin);
        this.display = ItemDisplaySlots.forContainer(plugin, entity.pos, 1);
    }

    public ItemStack storedView() {
        return this.stored.isEmpty() ? ItemStack.empty() : this.stored;
    }

    public boolean interact(Player player) {
        if (!owned()) return false;
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();

        if (this.stored.isEmpty()) {
            // Place item from main hand (or off-hand if main hand is a tool)
            if (!main.isEmpty()) {
                boolean carve = player.isSneaking() && (FarmersDelightIds.isAnyKnife(main)
                        || main.getType().name().endsWith("_SWORD")
                        || main.getType().name().endsWith("_AXE")
                        || main.getType().name().endsWith("_PICKAXE")
                        || main.getType().name().endsWith("_SHOVEL"));
                this.stored = main.asOne();
                this.itemCarved = carve;
                Items.consume(player, main);
                world().playSound(centered(0.15),
                        carve ? Sound.BLOCK_WOOD_HIT : Sound.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.8f, 1.0f);
                changed();
                render();
                return true;
            }
            if (!off.isEmpty()) {
                this.stored = off.asOne();
                this.itemCarved = false;
                Items.consume(player, off);
                world().playSound(centered(0.15), Sound.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.8f, 1.0f);
                changed();
                render();
                return true;
            }
            return false;
        }

        // Board is occupied: empty hand removes item
        if (main.isEmpty()) {
            ItemStack out = this.stored.clone();
            this.stored = ItemStack.empty();
            this.itemCarved = false;
            Items.give(player, out);
            world().playSound(centered(0.15), Sound.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.5f, 1.0f);
            changed();
            render();
            return true;
        }

        // Try cutting / salvaging recipe with held tool
        CuttingBoardRecipes.Recipe recipe = this.plugin.cuttingBoardRecipes().match(this.stored, main);
        if (recipe == null) {
            return false;
        }
        int fortune = main.getEnchantmentLevel(Enchantment.FORTUNE);
        List<ItemStack> drops = recipe.rollOutputs(fortune);
        Location dropAt = centered(0.25);
        ItemStack cutParticleItem = this.stored.clone();
        this.stored = ItemStack.empty();
        this.itemCarved = false;
        for (ItemStack drop : drops) {
            world().dropItem(dropAt, drop);
        }
        world().spawnParticle(Particle.ITEM, dropAt, 8, 0.12, 0.08, 0.12, 0.05, cutParticleItem);
        String sound = recipe.sound().isBlank() ? "kaleidoscope_farmersdelight:block.cutting_board.knife" : recipe.sound();
        world().playSound(dropAt, sound, SoundCategory.BLOCKS, 0.9f, 1.0f);
        if (player.getGameMode() != GameMode.CREATIVE) {
            player.damageItemStack(EquipmentSlot.HAND, 1);
        }
        ict.minesunshineone.farmersdelight.progress.FarmProgress.Counter.CUTS.increment(player);
        ict.minesunshineone.farmersdelight.progress.FarmProgress.award(player, "use_cutting_board");
        player.swingMainHand();
        changed();
        render();
        return true;
    }

    private void render() {
        if (this.stored.isEmpty()) {
            this.display.publish(List.of());
            return;
        }
        var facingProp = this.blockEntity.blockState.<Direction>getProperty("facing");
        Direction dir = facingProp != null ? this.blockEntity.blockState.get(facingProp) : Direction.NORTH;
        // Rotate local positions with the block, not with the item display's model correction.
        int turns = (dir.data2d() + 2) & 3;
        Quaternionf rot = new Quaternionf().rotateY((float) (-turns * Math.PI / 2));
        Vector3f pos;
        Vector3f scale;
        if (this.itemCarved) {
            rot.rotateZ((float) Math.toRadians(-45.0));
            pos = new Vector3f(0.0f, -0.22f, 0.0f);
            scale = new Vector3f(0.55f);
        } else {
            rot.rotateX((float) (Math.PI / 2.0));
            pos = new Vector3f(0.0f, -0.43f, 0.0f);
            scale = new Vector3f(0.55f);
        }
        this.display.publish(List.of(new ItemDisplaySlots.Draw(
                new ItemDisplaySlots.Appearance(ItemStackUtils.wrap(this.stored.asOne()), scale, rot, (byte) 8, -1),
                pos
        )));
    }

    private void changed() {
        markBlockEntityChanged();
    }

    @Override public boolean hasElement() { return true; }
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer) { consumer.accept(this.display); }

    @Override
    public void onLoad() {
        this.unloaded = false;
        this.display.activate();
        render();
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        this.display.deactivate();
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
        this.display.deactivate();
        ItemStack drop = this.stored;
        this.stored = ItemStack.empty();
        this.itemCarved = false;
        if (!drop.isEmpty()) {
            dropItemsIfAllowed(List.of(drop), 0.25);
        }
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        if (!this.stored.isEmpty()) {
            data.putString("item", Items.encodeBytes(this.stored));
            data.putBoolean("carved", this.itemCarved);
        }
        tag.put("kfd:cutting_board", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        this.stored = ItemStack.empty();
        this.itemCarved = false;
        CompoundTag data = tag.getCompound("kfd:cutting_board");
        if (data != null && data.containsKey("item")) {
            this.stored = Items.decodeBytes(data.getString("item"));
            this.itemCarved = data.getBoolean("carved");
        }
    }
}

package ict.minesunshineone.farmersdelight.block.behavior;

import java.util.List;
import java.util.Optional;
import net.momirealms.craftengine.core.block.property.Properties;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.ByteTag;
import net.momirealms.craftengine.libraries.nbt.Tag;

/** Keep the old closed-state cache key and byte encoding. Viewers never survive a restart. */
public final class CabinetDoorProperty extends Property<Boolean> {
    private static final ByteTag CLOSED = new ByteTag((byte) 0);

    private CabinetDoorProperty(String name) {
        super(name, Boolean.class, false);
        if (!name.equals("open")) throw new IllegalArgumentException("Expected cabinet open property");
        setById(new Boolean[]{false});
    }

    public static void register() {
        Properties.<Boolean>register(Key.of("kaleidoscope_farmersdelight:cabinet_door"),
                (name, config) -> new CabinetDoorProperty(name));
    }

    @Override public List<Boolean> possibleValues() { return List.of(false); }
    @Override public int indexOf(Boolean value) { return Boolean.FALSE.equals(value) ? 0 : -1; }
    @Override public int idFor(Boolean value) { return indexOf(value); }
    @Override public String valueName(Boolean value) { return value.toString(); }
    @Override public Boolean valueByName(String name) { return "false".equals(name) ? Boolean.FALSE : null; }
    @Override public Optional<Boolean> optional(String name) { return Optional.ofNullable(valueByName(name)); }
    @Override public Optional<Tag> createOptionalTag(String name) { return optional(name).map(this::pack); }
    @Override public Tag pack(Boolean value) { return CLOSED; }
    @Override public Boolean unpack(Tag tag) {
        if (tag instanceof ByteTag) return false;
        throw new IllegalArgumentException("Invalid saved cabinet open flag: " + tag);
    }
}

package ict.minesunshineone.farmersdelight.block.behavior;

import net.momirealms.craftengine.core.block.property.BooleanProperty;
import net.momirealms.craftengine.core.block.property.Properties;
import net.momirealms.craftengine.core.util.Key;

/** CE owns the byte codec. Identity distinguishes our animated doors from legacy static packs. */
public final class CabinetDoorProperty {
    public static final BooleanProperty OPEN = BooleanProperty.create("open", false);

    private CabinetDoorProperty() { }

    public static void register() {
        Properties.<Boolean>register(Key.of("kaleidoscope_farmersdelight:cabinet_door"), (name, config) -> {
            if (!name.equals("open")) throw new IllegalArgumentException("Expected cabinet open property");
            return OPEN;
        });
    }
}

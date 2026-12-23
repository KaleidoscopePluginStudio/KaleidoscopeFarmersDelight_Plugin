package ict.minesunshineone.farmersdelight.block.entity;

import static ict.minesunshineone.farmersdelight.block.entity.CookingPotController.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

final class CookingPotLayoutTest {
    @Test
    void movingSlotsNeverChangesSavedOrMigratedContents() {
        var slots = Set.of(1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT);
        for (int slot = 0; slot < 27; slot++) assertEquals(slots.contains(slot), isInteractiveSlot(slot));
        for (int slot : INPUT_SLOTS) assertEquals("slot_" + slot, storageKey(slot));
        assertEquals("slot_15", storageKey(SLOT_MEAL));
        assertEquals("slot_24", storageKey(SLOT_CONTAINER));
        assertEquals("slot_16", storageKey(SLOT_OUTPUT));
        for (int slot : Set.of(SLOT_BOOK, SLOT_HEAT, SLOT_PROGRESS)) assertFalse(isInteractiveSlot(slot));
    }
}

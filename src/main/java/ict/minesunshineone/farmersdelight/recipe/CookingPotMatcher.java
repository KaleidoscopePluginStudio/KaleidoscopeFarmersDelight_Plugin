package ict.minesunshineone.farmersdelight.recipe;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure-Java unordered ingredient matcher with alias support for Farmer's Delight Cooking Pot. */
public final class CookingPotMatcher {
    private CookingPotMatcher() { }

    public static boolean matchesUnordered(List<String> presentIds,
                                           List<Set<String>> requiredSlots,
                                           Map<String, Set<String>> aliases) {
        if (presentIds.size() != requiredSlots.size()) {
            return false;
        }
        Map<String, Set<String>> aliasMap = aliases == null ? Map.of() : aliases;
        boolean[] used = new boolean[presentIds.size()];
        return matchSlot(0, presentIds, requiredSlots, used, aliasMap);
    }

    private static boolean matchSlot(int slotIndex,
                                     List<String> items,
                                     List<Set<String>> required,
                                     boolean[] used,
                                     Map<String, Set<String>> aliases) {
        if (slotIndex == required.size()) {
            return true;
        }
        Set<String> allowed = required.get(slotIndex);
        for (int i = 0; i < items.size(); i++) {
            if (used[i]) continue;
            if (matchesAny(items.get(i), allowed, aliases)) {
                used[i] = true;
                if (matchSlot(slotIndex + 1, items, required, used, aliases)) {
                    return true;
                }
                used[i] = false;
            }
        }
        return false;
    }

    private static boolean matchesAny(String itemId, Set<String> allowed, Map<String, Set<String>> aliases) {
        if (allowed.contains(itemId)) {
            return true;
        }
        Set<String> alts = aliases.get(itemId);
        if (alts != null) {
            for (String alt : alts) {
                if (allowed.contains(alt)) {
                    return true;
                }
            }
        }
        return false;
    }
}

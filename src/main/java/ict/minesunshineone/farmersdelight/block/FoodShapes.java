package ict.minesunshineone.farmersdelight.block;

import java.util.ArrayList;
import java.util.List;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Direction;

/** North-facing boxes in model pixels, computed only when the state palette is bound. */
public final class FoodShapes {
    private FoodShapes() { }

    public static double[][] pie(ImmutableBlockState state) {
        int bites = state.get(state.<Integer>getProperty("bites"));
        double[][] boxes = switch (bites) {
            case 0 -> new double[][] {{2, 0, 2, 14, 4, 14}};
            case 1 -> new double[][] {{2, 0, 2, 14, 4, 8}, {2, 0, 8, 8, 4, 14}};
            case 2 -> new double[][] {{2, 0, 2, 14, 4, 8}};
            case 3 -> new double[][] {{8, 0, 2, 14, 4, 8}};
            default -> throw new IllegalArgumentException("Invalid pie bites: " + bites);
        };
        return orient(state, boxes);
    }

    public static double[][] feast(ImmutableBlockState state) {
        int n = state.get(state.<Integer>getProperty("servings"));
        String dish = state.owner().value().id().value();
        return switch (dish) {
            case "stuffed_pumpkin_block" -> new double[][] {{2, 0, 2, 14, Math.max(2, n * 2), 14}};
            case "gleaming_salad_block" -> new double[][] {{3, 0, 3, 13, 2, 13}, {2, 2, 2, 14, 6, 14}};
            case "rice_roll_medley_block" -> orient(state, new double[][] {
                    {1, 1, 2, 15, 3, 14}, {3, 0, 2, 5, 2, 14}, {11, 0, 2, 13, 2, 14}});
            default -> orient(state, plated(dish, n));
        };
    }

    private static double[][] plated(String dish, int n) {
        // The empty tray retains its base and raised rim, not the last portion of food.
        List<double[]> boxes = new ArrayList<>(7);
        boxes.add(new double[] {1, 0, 1, 15, 1, 15});
        boxes.add(new double[] {1, 1, 1, 15, 2, 2});
        boxes.add(new double[] {1, 1, 14, 15, 2, 15});
        boxes.add(new double[] {1, 1, 2, 2, 2, 14});
        boxes.add(new double[] {14, 1, 2, 15, 2, 14});
        if (n > 0) switch (dish) {
            case "roast_chicken_block" -> boxes.add(new double[] {4, 1, 12 - 2 * n, 12, 8, 12});
            case "honey_glazed_ham_block" -> boxes.add(switch (n) {
                case 1 -> new double[] {4, 1, 3, 12, 3, 11};
                case 2 -> new double[] {4, 1, 6, 12, 9, 10};
                default -> new double[] {4, 2, 10 - 2 * n, 12, 10, 10};
            });
            case "shepherds_pie_block" -> {
                boxes.add(new double[] {2, 1, 8, n == 1 ? 8 : 14, 8, 14});
                if (n >= 3) boxes.add(new double[] {n == 3 ? 8 : 2, 1, 2, 14, 8, 8});
            }
            default -> throw new IllegalArgumentException("Unknown plated dish: " + dish);
        }
        return boxes.toArray(double[][]::new);
    }

    private static double[][] orient(ImmutableBlockState state, double[][] boxes) {
        Direction facing = state.get(state.<Direction>getProperty("facing"));
        for (int i = 0; i < boxes.length; i++) {
            double[] b = boxes[i];
            boxes[i] = switch (facing) {
                case NORTH -> b;
                case EAST -> new double[] {16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]};
                case SOUTH -> new double[] {16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]};
                case WEST -> new double[] {b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]};
                default -> throw new IllegalArgumentException("Expected horizontal facing");
            };
        }
        return boxes;
    }
}

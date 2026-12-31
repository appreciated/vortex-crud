package com.github.appreciated.vortex_forge.core.ui.factories.route.kanban.component;

public class FractionalIndex {
    private static final int BASE_POSITION = 0;

    /** Left free next to new positions, so that others fit in between later. */
    public static final int GAP = 1024;

    /**
     * Generate a position key between two positions.
     * <p>
     * The behaviour follows the documentation of fractional indexes used in the
     * Kanban component:
     * <ul>
     *     <li>If both {@code prev} and {@code next} are {@code null}, the base position is returned.</li>
     *     <li>If {@code prev} is {@code null}, a position before {@code next} is generated.</li>
     *     <li>If {@code next} is {@code null}, a position after {@code prev} is generated.</li>
     *     <li>If both are present, the position halfway between them is returned. It equals {@code prev} if there is no
     *     free position, and the caller has to spread out the positions first.</li>
     * </ul>
     */
    public static Integer generateKeyBetween(Integer prev, Integer next) {
        if (prev == null && next == null) {
            return BASE_POSITION;
        }
        if (prev == null) {
            return next - GAP;
        }
        if (next == null) {
            return prev + GAP;
        }
        return prev + (next - prev) / 2;
    }

}
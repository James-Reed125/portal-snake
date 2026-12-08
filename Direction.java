/**
 * Direction enum
 * Backend representation of the four cardinal movement directions.
 * Uses grid-space deltas where +x is right and +y is down, with the
 * origin (0,0) in the top-left corner of the grid.
 *
 * This type intentionally has no java.awt dependencies so that game
 * logic can be unit tested independently of the GUI.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public enum Direction {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    // Change in column (x) applied when moving one tile in this direction
    private final int dx;
    // Change in row (y) applied when moving one tile in this direction
    private final int dy;

    /**
     * Creates a direction with its grid-space step vector.
     *
     * @param dx column delta
     * @param dy row delta
     */
    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    /** @return the column delta for this direction */
    public int getDx() {
        return dx;
    }

    /** @return the row delta for this direction */
    public int getDy() {
        return dy;
    }

    /**
     * Reports whether this direction points exactly opposite another, i.e. a
     * 180-degree reversal. Used to forbid the character from turning around.
     *
     * @param other the direction to compare against
     * @return true when the two directions are opposites
     */
    public boolean isOpposite(Direction other) {
        return this.dx == -other.dx && this.dy == -other.dy;
    }
}

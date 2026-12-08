import java.util.Objects;

/**
 * Coord class
 * Immutable backend value object representing a single grid tile position.
 * The coordinate system starts at (0,0) in the top-left corner; x increases
 * to the right and y increases downward.
 *
 * No java.awt dependencies are used so game state stays testable.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public final class Coord {
    // Column index (x), increasing to the right
    private final int x;
    // Row index (y), increasing downward
    private final int y;

    /**
     * Creates a grid coordinate.
     *
     * @param x column index
     * @param y row index
     */
    public Coord(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /** @return the column index */
    public int getX() {
        return x;
    }

    /** @return the row index */
    public int getY() {
        return y;
    }

    /**
     * Returns a new coordinate offset by the given deltas.
     *
     * @param dx column delta
     * @param dy row delta
     * @return the resulting coordinate
     */
    public Coord translate(int dx, int dy) {
        return new Coord(x + dx, y + dy);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Coord)) {
            return false;
        }
        Coord other = (Coord) o;
        return x == other.x && y == other.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}

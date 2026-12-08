import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SnakeCharacter class
 * Backend model for the player-controlled character. The character occupies
 * a fixed number of grid tiles (two by default), with a distinct head and a
 * trailing body that extends opposite the current facing direction.
 *
 * The initial character starts at head coordinate (4,8) facing RIGHT with the
 * origin (0,0) in the top-left corner of the grid.
 *
 * This type uses no java.awt dependencies so its movement and layout rules can
 * be unit tested without the GUI.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public class SnakeCharacter {
    // Default number of tiles the character occupies (head + body)
    public static final int DEFAULT_LENGTH = 2;
    // Default starting head column
    public static final int DEFAULT_HEAD_X = 4;
    // Default starting head row
    public static final int DEFAULT_HEAD_Y = 8;
    // Default starting facing direction
    public static final Direction DEFAULT_DIRECTION = Direction.RIGHT;

    // Ordered tiles occupied by the character; index 0 is the head
    private final List<Coord> segments;
    // Number of tiles the character spans
    private final int length;
    // Current facing direction
    private Direction direction;

    /**
     * Creates the default starting character: two tiles long, head at (4,8),
     * facing right.
     */
    public SnakeCharacter() {
        this(DEFAULT_HEAD_X, DEFAULT_HEAD_Y, DEFAULT_LENGTH, DEFAULT_DIRECTION);
    }

    /**
     * Creates a character whose body trails opposite the facing direction.
     *
     * @param headX     starting head column
     * @param headY     starting head row
     * @param length    number of tiles the character occupies (>= 1)
     * @param direction the facing direction
     * @throws IllegalArgumentException if length is less than 1
     */
    public SnakeCharacter(int headX, int headY, int length, Direction direction) {
        if (length < 1) {
            throw new IllegalArgumentException("length must be at least 1");
        }
        this.length = length;
        this.direction = direction;
        this.segments = buildBody(new Coord(headX, headY), length, direction);
    }

    /*
     * Fills the segment list starting at the head and extending backwards
     * (opposite the direction) for the remaining body tiles.
     */
    private static List<Coord> buildBody(Coord head, int length, Direction direction) {
        List<Coord> body = new ArrayList<>(length);
        body.add(head);
        // Body trails behind the head, so step opposite the facing direction.
        for (int i = 1; i < length; i++) {
            Coord previous = body.get(i - 1);
            body.add(previous.translate(-direction.getDx(), -direction.getDy()));
        }
        return body;
    }

    /** @return the head coordinate (front-most tile) */
    public Coord getHead() {
        return segments.get(0);
    }

    /** @return the current facing direction */
    public Direction getDirection() {
        return direction;
    }

    /** @return the number of tiles the character occupies */
    public int getLength() {
        return length;
    }

    /** @return true if the given coordinate is the head tile */
    public boolean isHead(Coord c) {
        return getHead().equals(c);
    }

    /**
     * Returns the ordered tiles occupied by the character, head first.
     *
     * @return an unmodifiable view of the occupied coordinates
     */
    public List<Coord> getSegments() {
        return Collections.unmodifiableList(segments);
    }

    /** @return true if the character occupies the given coordinate */
    public boolean occupies(Coord c) {
        return segments.contains(c);
    }
}

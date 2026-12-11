import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SnakeCharacter class
 * Backend model for the player-controlled character. The character occupies
 * a number of grid tiles (two by default), with a distinct head and a trailing
 * body that follows the head's movement. The length grows by one tile each time
 * the character consumes an apple (see {@link #grow()}) and returns to the
 * default length when {@link #reset()} restores it after, for example, a wall
 * collision.
 *
 * The initial character starts at head coordinate (4,8) facing RIGHT with the
 * origin (0,0) in the top-left corner of the grid.
 *
 * Movement rules enforced here:
 *  - The character may only turn left or right; a 180-degree reversal is
 *    rejected so the head can never fold back onto its own body.
 *  - Advancing moves the head one tile in the facing direction and shifts each
 *    body tile onto the position of the tile in front of it (classic follow).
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
    // Number of tiles the character spans (mutable so reset can restore size)
    private int length;
    // Current facing direction
    private Direction direction;
    // The configuration reset() restores to. Defaults to the classic (4,8) RIGHT
    // start so every existing test is unaffected; the multi-level game sets a
    // grid-appropriate origin so smaller boards still spawn the snake in bounds.
    private Coord spawnHead = new Coord(DEFAULT_HEAD_X, DEFAULT_HEAD_Y);
    // The length reset() restores to (DEFAULT_LENGTH unless a level overrides it).
    private int spawnLength = DEFAULT_LENGTH;
    // The facing direction reset() restores to (RIGHT unless a level overrides it).
    private Direction spawnDirection = DEFAULT_DIRECTION;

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

    /**
     * Determines whether moving the head to a projected coordinate would cause
     * the character to run into its own body. Every currently occupied tile is
     * lethal EXCEPT the tail (the last segment), because {@link #advance()}
     * slides the tail off that tile during the very same movement, leaving it
     * free to be entered. This exception still correctly reports a collision in
     * the rare case where the tail tile is doubled up (e.g. right after a
     * {@link #grow()}), since the duplicate tail coordinate is then also present
     * at the second-to-last index and stays occupied after the advance.
     *
     * @param projectedHead the head coordinate about to be entered
     * @return true when that tile is occupied by a non-vacating body segment
     */
    public boolean collidesWithBody(Coord projectedHead) {
        // Stop one short of the tail: the last segment moves away this step.
        for (int i = 0; i < segments.size() - 1; i++) {
            if (segments.get(i).equals(projectedHead)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Computes the head coordinate the character would move into on the next
     * advance, without mutating state. Callers use this to test whether the
     * next step stays on the grid.
     *
     * @return the projected head position for the current facing direction
     */
    public Coord peekNextHead() {
        return getHead().translate(direction.getDx(), direction.getDy());
    }

    /**
     * Attempts to turn the character to a new direction. Left and right turns
     * are accepted; a 180-degree reversal of the current direction is rejected.
     * Requesting the current direction is treated as a no-op success.
     *
     * @param requested the direction to turn toward
     * @return true if the turn was applied (or was already facing that way),
     *         false if it was rejected as an illegal 180-degree reversal
     */
    public boolean turn(Direction requested) {
        if (requested == null) {
            return false;
        }
        if (direction.isOpposite(requested)) {
            // Never allow folding straight back onto the body.
            return false;
        }
        this.direction = requested;
        return true;
    }

    /**
     * Directly overwrites the tile at the given segment index. Used by the
     * portal teleportation logic to move a body segment to the exit portal's
     * coordinate when that segment reaches the entry portal.
     *
     * @param index   the segment index (0 = head, last = tail)
     * @param position the new coordinate for that segment
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public void setSegment(int index, Coord position) {
        segments.set(index, position);
    }

    /**
     * Advances the character exactly one tile in its facing direction. The head
     * steps forward and every body tile slides onto the position of the tile
     * directly in front of it, so the body follows the head's movement.
     *
     * Bounds are NOT checked here; callers should confirm the projected head
     * (see {@link #peekNextHead()}) is legal before advancing.
     */
    public void advance() {
        // Move each body tile onto the previous tile's position, tail first so
        // the source positions are still intact when read.
        for (int i = segments.size() - 1; i > 0; i--) {
            segments.set(i, segments.get(i - 1));
        }
        // Then move the head forward one tile in the facing direction.
        segments.set(0, peekNextHead());
    }

    /**
     * Grows the character by exactly one tile, measured from the back (tail).
     * A copy of the current tail tile is appended to the segment list so that
     * the length increases by one and, on the next {@link #advance()}, the body
     * slides forward and the new tail settles onto the position the old tail
     * occupied. The added tile is never off-grid because it duplicates an
     * already-valid position. Used when the character consumes an apple.
     */
    public void grow() {
        length++;
        // Append a copy of the current tail so the follow-on advance() leaves the
        // extra tile trailing the body instead of requiring an off-grid step.
        segments.add(segments.get(segments.size() - 1));
    }

    /**
     * Restores the character to its original starting configuration: default
     * length, head at ({@value #DEFAULT_HEAD_X},{@value #DEFAULT_HEAD_Y}),
     * facing {@link #DEFAULT_DIRECTION}. Used when the character must be put
     * back to its initial state (for example after hitting a wall). The reset
     * is independent of where the character currently is or which way it faces.
     */
    public void reset() {
        this.length = spawnLength;
        this.direction = spawnDirection;
        // Rebuild the starting body and copy it into the existing (final) list
        // so any external unmodifiable views stay backed by this same list.
        List<Coord> fresh = buildBody(spawnHead, length, direction);
        segments.clear();
        segments.addAll(fresh);
    }

    /**
     * Overrides the configuration that {@link #reset()} restores to: a specific
     * head tile, length, and facing direction. The snake is also moved to that
     * configuration immediately so a fresh level begins in the right place. This
     * is used to place the starting snake appropriately on boards whose grid size
     * differs from the default, leaving the classic (4,8)/RIGHT default untouched
     * for callers that never invoke it.
     *
     * @param headX     starting head column
     * @param headY     starting head row
     * @param length    number of tiles the character occupies (>= 1)
     * @param direction the starting facing direction
     * @throws IllegalArgumentException if length is less than 1
     * @throws NullPointerException     if direction is null
     */
    public void setSpawn(int headX, int headY, int length, Direction direction) {
        if (length < 1) {
            throw new IllegalArgumentException("length must be at least 1");
        }
        if (direction == null) {
            throw new NullPointerException("direction must not be null");
        }
        this.spawnHead = new Coord(headX, headY);
        this.spawnLength = length;
        this.spawnDirection = direction;
        // Apply the new configuration right away so the level starts there.
        reset();
    }
}

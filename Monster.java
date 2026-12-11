import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Monster class
 * Pure backend model for the autonomous opponent ("the monster"). The monster
 * occupies a single grid tile and patrols the perimeter of a FIXED square whose
 * corners are {@code (3,3)}, {@code (12,3)}, {@code (12,12)} and {@code (3,12)}.
 * That perimeter loop is a constant of the game: the route is identical no
 * matter where the monster spawns. The monster moves one tile per monster step
 * and wraps back to the start so the patrol repeats forever.
 *
 * Spawn rules (enforced by {@link #spawnRandom}): the monster may start on any
 * tile of the loop that is strictly more than {@value #MIN_SPAWN_DISTANCE}
 * Chebyshev squares from every snake segment and is not sitting on a food tile.
 * On each snake death the controller re-spawns the monster at a new random
 * valid loop tile.
 *
 * Because the patrol square is fixed and fully on-screen, the monster can never
 * leave the grid on its own. Touching any part of the snake is lethal to the
 * snake, but that collision rule lives in {@link MovementController}; this class
 * only models the monster's position along the fixed loop.
 *
 * Speed is intentionally NOT tracked here. The monster's cadence (when it
 * actually steps) is governed by {@link MovementController} so it stays
 * independent of both the snake's speed and the Swing timer.
 *
 * This type uses no java.awt dependencies so its path and spawn rules can be
 * unit tested without the GUI.
 *
 * @author Purdue CS
 * @version December 9, 2026
 */
public class Monster {
    // Fixed patrol square corners: x and y each range over [CORNER_MIN, CORNER_MAX]
    public static final int CORNER_MIN = 3;
    public static final int CORNER_MAX = 12;

    // Default milliseconds between monster steps (slower than the snake's 200ms
    // default, and independent of it).
    public static final int DEFAULT_MONSTER_TICK_MILLIS = 260;

    // The monster must spawn strictly further than this many tiles (Chebyshev)
    // from every snake segment.
    public static final int MIN_SPAWN_DISTANCE = 3;

    // The constant perimeter loop for the default 15x15 board, shared by every
    // monster built with the no-arg constructor (and by all existing tests).
    private static final List<Coord> LOOP = buildLoop(CORNER_MIN, CORNER_MAX);

    // The perimeter loop THIS instance patrols. It is LOOP for the default
    // monster, but a per-level monster may carry a smaller inset square so the
    // route still fits inside a shrunken grid.
    private final List<Coord> loop;

    // Index of the monster's current tile within the loop
    private int index;

    /**
     * Creates a monster at the start of the loop (the {@code (3,3)} corner).
     * Tests use this deterministic placement and then call {@link #advance()}
     * to walk the fixed route; the game uses {@link #spawnRandom} to begin
     * elsewhere on the loop.
     */
    public Monster() {
        this(LOOP);
    }

    /*
     * Internal constructor for a monster on an explicit perimeter loop (used by
     * the grid-aware factory so smaller levels patrol a smaller square).
     */
    private Monster(List<Coord> loop) {
        this.loop = loop;
        this.index = 0;
    }

    /*
     * Builds the clockwise perimeter of the fixed default square. Delegates to
     * the general (min,max) form so the default 15-grid loop is identical.
     */
    private static List<Coord> buildLoop() {
        return buildLoop(CORNER_MIN, CORNER_MAX);
    }

    /**
     * Builds a new monster whose patrol square is inset for a given grid size, so
     * the whole loop stays inside the board on smaller levels. The route keeps the
     * same shape as the default (a border one cell inside a fixed margin) but
     * scaled to fit. {@code cornerMin} >= 1 and {@code cornerMax} <= gridSize - 2
     * are assumed by the caller.
     *
     * @param cornerMin inclusive low bound of the patrol square on each axis
     * @param cornerMax inclusive high bound of the patrol square on each axis
     * @return a monster parked at the start of the requested loop
     * @throws IllegalArgumentException if the square is degenerate
     */
    public static Monster createForSquare(int cornerMin, int cornerMax) {
        if (cornerMax - cornerMin < 1) {
            throw new IllegalArgumentException("patrol square must span at least 2 tiles");
        }
        return new Monster(buildLoop(cornerMin, cornerMax));
    }

    /*
     * Builds the clockwise perimeter of the square spanning [min,max] on both
     * axes, starting at the top-left corner: across the top, down the right edge,
     * back across the bottom, then up the left edge. Corners appear exactly once.
     */
    private static List<Coord> buildLoop(int min, int max) {
        List<Coord> path = new ArrayList<>();
        // Top edge: left to right (includes top-left and top-right corners).
        for (int x = min; x <= max; x++) {
            path.add(new Coord(x, min));
        }
        // Right edge: below the top-right corner, down to the bottom-right.
        for (int y = min + 1; y <= max; y++) {
            path.add(new Coord(max, y));
        }
        // Bottom edge: right to left, up to but excluding the bottom-left corner.
        for (int x = max - 1; x >= min; x--) {
            path.add(new Coord(x, max));
        }
        // Left edge: up, excluding the two corners already added.
        for (int y = max - 1; y >= min + 1; y--) {
            path.add(new Coord(min, y));
        }
        return Collections.unmodifiableList(path);
    }

    /** @return an unmodifiable view of the constant perimeter loop */
    public static List<Coord> getLoop() {
        return LOOP;
    }

    /** @return the current tile the monster occupies */
    public Coord getPosition() {
        return loop.get(index);
    }

    /** @return the current index of the monster within the loop */
    public int getIndex() {
        return index;
    }

    /**
     * Advances the monster exactly one tile along its loop, wrapping from
     * the last tile back to the first so the patrol repeats indefinitely.
     */
    public void advance() {
        index = (index + 1) % loop.size();
    }

    /*
     * Chebyshev (king-move) distance between two tiles: the larger of the
     * horizontal and vertical separations. "N squares away" on a grid maps
     * naturally to this measure.
     */
    private static int chebyshev(Coord a, Coord b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /*
     * Collects the loop indices that are legal spawn tiles: strictly further
     * than minDistance from every snake segment and not on any food tile. The
     * classic callers pass MIN_SPAWN_DISTANCE; smaller levels may pass a
     * reduced distance so the loop, which has fewer tiles, still admits valid
     * positions.
     */
    private List<Integer> validIndices(List<Coord> snake, Set<Coord> food, int minDistance) {
        List<Integer> valid = new ArrayList<>();
        for (int i = 0; i < loop.size(); i++) {
            Coord tile = loop.get(i);
            boolean farFromSnake = true;
            for (Coord seg : snake) {
                if (chebyshev(tile, seg) <= minDistance) {
                    farFromSnake = false;
                    break;
                }
            }
            if (farFromSnake && !food.contains(tile)) {
                valid.add(i);
            }
        }
        return valid;
    }

    /**
     * Picks a new random valid loop tile for this monster, leaving the fixed
     * patrol route untouched.
     *
     * @param snake  tiles currently occupied by the snake
     * @param food   tiles currently occupied by apples/pineapple
     * @param random source of randomness for the chosen tile
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public void respawn(List<Coord> snake, Set<Coord> food, Random random) {
        respawn(snake, food, random, MIN_SPAWN_DISTANCE);
    }

    /**
     * Grid-aware respawn with an explicit minimum distance from the snake.
     * Smaller boards need a tighter distance to guarantee at least one valid
     * tile on the (also smaller) loop; the classic overload keeps
     * {@value #MIN_SPAWN_DISTANCE} for backward compatibility.
     *
     * @param snake       tiles currently occupied by the snake
     * @param food        tiles currently occupied by apples/pineapple
     * @param random      source of randomness for the chosen tile
     * @param minDistance required Chebyshev distance to keep from the snake
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public void respawn(List<Coord> snake, Set<Coord> food, Random random, int minDistance) {
        if (snake == null || food == null || random == null) {
            throw new NullPointerException("snake, food, and random must not be null");
        }
        List<Integer> valid = validIndices(snake, food, minDistance);
        if (valid.isEmpty()) {
            throw new IllegalStateException("no valid monster spawn available");
        }
        this.index = valid.get(random.nextInt(valid.size()));
    }

    /**
     * Convenience overload that builds the food set from the board.
     *
     * @param snake  the snake whose segments must be avoided
     * @param board  the food board whose tiles must be avoided
     * @param random source of randomness for the chosen tile
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public void respawn(SnakeCharacter snake, FoodBoard board, Random random) {
        respawn(snake, board, random, MIN_SPAWN_DISTANCE);
    }

    /**
     * Convenience overload that builds the food set from the board and lets the
     * caller tune the required Chebyshev distance from the snake. Smaller grids
     * use a tighter distance to guarantee at least one valid loop tile after a
     * death.
     *
     * @param snake       the snake whose segments must be avoided
     * @param board       the food board whose tiles must be avoided
     * @param random      source of randomness for the chosen tile
     * @param minDistance required Chebyshev distance from the snake
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public void respawn(SnakeCharacter snake, FoodBoard board, Random random,
                        int minDistance) {
        if (board == null) {
            throw new NullPointerException("board must not be null");
        }
        Set<Coord> food = new HashSet<>(board.getApples());
        food.add(board.getPineapple());
        respawn(snake.getSegments(), food, random, minDistance);
    }

    /**
     * Creates a fresh monster and places it on a random valid loop tile.
     *
     * @param snake  the snake whose segments must be avoided
     * @param board  the food board whose tiles must be avoided
     * @param random source of randomness for the chosen tile
     * @return a newly spawned monster
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public static Monster spawnRandom(SnakeCharacter snake, FoodBoard board, Random random) {
        Monster monster = new Monster();
        monster.respawn(snake, board, random);
        return monster;
    }

    /**
     * Grid-aware factory that builds a monster on an inset patrol square and
     * spawns it using the supplied distance. Used by the multi-level game so
     * every level's monster patrols a square that fully fits inside the smaller
     * board.
     *
     * @param cornerMin   inclusive low bound of the patrol square (each axis)
     * @param cornerMax   inclusive high bound of the patrol square (each axis)
     * @param snake       the snake whose segments must be avoided
     * @param board       the food board whose tiles must be avoided
     * @param random      source of randomness for the chosen tile
     * @param minDistance required Chebyshev distance from the snake
     * @return a newly spawned monster on the requested square
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if no valid spawn exists
     */
    public static Monster spawnRandom(int cornerMin, int cornerMax,
                                      SnakeCharacter snake, FoodBoard board,
                                      Random random, int minDistance) {
        Monster monster = createForSquare(cornerMin, cornerMax);
        monster.respawn(snake, board, random, minDistance);
        return monster;
    }
}

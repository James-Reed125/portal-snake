/**
 * LevelConfig class
 * Pure backend description of the multi-level game: for each level, the square
 * grid size, the apples the snake must collect to advance, and the base tick
 * intervals (in milliseconds) for the snake, the patrolling monster, and the
 * chasing monster. Smaller grids and shorter tick intervals encode higher
 * difficulty; a level 3 apple goal of {@code Integer.MAX_VALUE} means "keep
 * playing" until a future win condition is added.
 *
 * Every value here is a tunable constant or array element: adjusting difficulty
 * never requires touching engine or GUI code. The default (single-level) values
 * are preserved on level 1 for backward compatibility with the original
 * movement, monster, and food rules, so the existing JUnit tests continue to
 * describe a 15x15 grid with the original speed semantics.
 *
 * @author Purdue CS
 * @version December 11, 2026
 */
public class LevelConfig {
    // Total number of levels in the game (must match the array sizes below).
    public static final int TOTAL_LEVELS = 3;

    // Grid size (columns == rows) for each level, indexed 0..TOTAL_LEVELS - 1.
    // Deliberately decreasing so difficulty rises with each stage.
    public static final int[] GRID_SIZES = {15, 13, 11};

    // The number of apples collected on the final level (level 3) required to win
    // the run and show the victory screen. Single tunable constant for the win
    // condition so the GUI never hard-codes it. Declared before the per-level
    // goals below because the final level's goal references it.
    public static final int WIN_APPLES = 10;

    // Apples required to advance. Levels 1 and 2 send the snake to the next
    // level; on the FINAL level reaching the goal wins the game instead. Each
    // entry is a distinct, adjustable constant (see above). The final level's
    // goal equals WIN_APPLES, the documented win condition.
    public static final int APPLES_TO_NEXT_LEVEL_1 = 10;
    public static final int APPLES_TO_NEXT_LEVEL_2 = 10;
    public static final int APPLES_TO_NEXT_LEVEL_3 = WIN_APPLES;

    // The apples array is derived from the named per-level constants above so
    // editing any single value updates only that level.
    public static final int[] APPLES_GOAL = {
            APPLES_TO_NEXT_LEVEL_1, APPLES_TO_NEXT_LEVEL_2, APPLES_TO_NEXT_LEVEL_3
    };

    // Snake tick interval per level (lower = faster). Chosen so level 1 is a
    // touch slower than the original 200 ms default, giving the player an easy
    // introduction; later levels accelerate the snake as the grid shrinks.
    public static final int[] SNAKE_TICK_MILLIS = {240, 210, 180};

    // Patrolling monster tick interval per level. Kept slower than the snake so
    // a fixed loop is dodgeable, but faster at higher levels.
    public static final int[] MONSTER_TICK_MILLIS = {320, 290, 260};

    // Chasing (dynamic) monster tick interval per level. Each entry is the
    // snake's tick divided by 0.4, i.e. the chaser moves at 40% of the snake's
    // speed (interval = snakeTick / 0.4 = snakeTick * 2.5), which keeps it
    // easily dodgeable. The level 1 slot is never used at runtime because the
    // chaser is absent on level 1 (it only hunts on levels 2 and 3).
    public static final int[] DYNAMIC_TICK_MILLIS = {600, 525, 450};

    // Chebyshev spawn distance the patrolling monster keeps from the snake on
    // each level. On tiny grids this shrinks so the (also smaller) loop still
    // admits valid spawn tiles after every death.
    public static final int[] MONSTER_SPAWN_DISTANCE = {3, 3, 2};

    // Chebyshev spawn distance the chasing monster keeps from the snake per
    // level (same rationale as the patrolling monster).
    public static final int[] DYNAMIC_SPAWN_DISTANCE = {3, 3, 2};

    // Snake body length when a level starts (kept short so smaller boards are
    // navigable); reset() returns to this value on every death.
    public static final int[] STARTING_LENGTH = {2, 2, 3};

    // Default grid size for the very first level (mirrors the historical
    // single-board 15x15 grid so legacy calls keep working).
    public static final int FIRST_LEVEL_GRID_SIZE = GRID_SIZES[0];

    /*
     * Validates every index argument before reading from the parallel arrays so
     * a mistaken level number is reported early rather than silently reading
     * past the end.
     */
    private static void requireLevel(int level) {
        if (level < 1 || level > TOTAL_LEVELS) {
            throw new IllegalArgumentException(
                    "level must be between 1 and " + TOTAL_LEVELS + ", was " + level);
        }
    }

    /** @return the grid size for the given 1-based level number */
    public static int gridSize(int level) {
        requireLevel(level);
        return GRID_SIZES[level - 1];
    }

    /** @return apples required to leave the given level */
    public static int applesGoal(int level) {
        requireLevel(level);
        return APPLES_GOAL[level - 1];
    }

    /** @return snake tick interval in milliseconds for the given level */
    public static int snakeTick(int level) {
        requireLevel(level);
        return SNAKE_TICK_MILLIS[level - 1];
    }

    /** @return patrolling monster tick interval for the given level */
    public static int monsterTick(int level) {
        requireLevel(level);
        return MONSTER_TICK_MILLIS[level - 1];
    }

    /** @return chasing monster tick interval for the given level */
    public static int dynamicTick(int level) {
        requireLevel(level);
        return DYNAMIC_TICK_MILLIS[level - 1];
    }

    /** @return patrolling-monster spawn distance for the given level */
    public static int monsterSpawnDistance(int level) {
        requireLevel(level);
        return MONSTER_SPAWN_DISTANCE[level - 1];
    }

    /** @return chasing-monster spawn distance for the given level */
    public static int dynamicSpawnDistance(int level) {
        requireLevel(level);
        return DYNAMIC_SPAWN_DISTANCE[level - 1];
    }

    /** @return starting snake length for the given level */
    public static int startingLength(int level) {
        requireLevel(level);
        return STARTING_LENGTH[level - 1];
    }

    /**
     * Returns the snake's starting head coordinate for the given level: placed
     * a few columns back from the middle row so the initial RIGHT-facing body
     * always fits fully on-grid, whatever the level's grid size.
     *
     * @param level the 1-based level number
     * @return an (x, y) coord safe for the level's grid
     */
    public static Coord snakeSpawn(int level) {
        requireLevel(level);
        int size = GRID_SIZES[level - 1];
        // Anchor slightly left of the middle row so the two/three-tile body can
        // trail behind (opposite of RIGHT) without crossing the left edge.
        int headX = size / 2 - 1;
        int headY = size / 2;
        return new Coord(Math.max(2, headX), headY);
    }

    /**
     * Returns the (min, max) bounds of the patrolling monster's patrol square
     * for the given level. Chosen to leave at least one clear tile between the
     * border loop and the edge of the grid on every level so the patrol is well
     * inside the board.
     *
     * @param level the 1-based level number
     * @return a two-element array {min, max}
     */
    public static int[] monsterSquareBounds(int level) {
        requireLevel(level);
        int size = GRID_SIZES[level - 1];
        int min = 2;
        int max = size - 3;
        return new int[] {min, max};
    }
}

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * FoodBoard class
 * Pure backend model of the edible objects that live on the grid: a fixed
 * number of apples (two by default) and a single pineapple, plus the running
 * count of apples the player has consumed.
 *
 * Placement rule (enforced everywhere): a food item may never occupy a tile
 * that holds any part of the snake or another food item. Relocation after an
 * item is eaten therefore re-rolls among the still-free tiles.
 *
 * Eating semantics:
 *  - Eating an apple ({@link #eatApple(Coord)}) increments the consumed counter
 *    and re-spawns just that apple on a different free tile, so the board always
 *    holds the same number of apples.
 *  - Eating the pineapple ({@link #eatPineapple(Coord)}) re-spawns the pineapple
 *    on a different free tile. The timed speed boost it grants is a movement
 *    concern and is handled by {@link MovementController}, not here.
 *
 * A {@link Random} can be seeded so tests get deterministic spawns while the
 * game uses an unpredictable layout. This type uses no java.awt dependencies so
 * the rules can be unit tested without the GUI.
 *
 * @author Purdue CS
 * @version December 8, 2026
 */
public class FoodBoard {
    // Number of apples kept on the board at all times
    public static final int DEFAULT_APPLE_COUNT = 2;

    // Square grid dimension this board is placed on
    private final int gridSize;
    // The snake whose tiles food must avoid when (re)spawning
    private final SnakeCharacter snake;
    // Source of randomness for spawn locations (seedable for tests)
    private final Random random;
    // Current apple positions; size is kept at appleCount
    private final List<Coord> apples;
    // Number of apples the board maintains
    private final int appleCount;
    // Current pineapple position
    private Coord pineapple;
    // How many apples the player has eaten since the last reset
    private int applesConsumed;
    // Tiles occupied by portals; food must never re-spawn on these.
    // Updated externally by MovementController before food resolution.
    private Set<Coord> portalTiles = Collections.emptySet();

    /**
     * Creates a board that randomly scatters its apples and pineapple around the
     * given snake using a fresh (unseeded) random source.
     *
     * @param gridSize number of columns and rows (>= 1)
     * @param snake    the snake whose occupied tiles are avoided
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if snake is null
     */
    public FoodBoard(int gridSize, SnakeCharacter snake) {
        this(gridSize, snake, new Random());
    }

    /**
     * Creates a board that randomly scatters its food using a seeded random
     * source so spawns are reproducible.
     *
     * @param gridSize number of columns and rows (>= 1)
     * @param snake    the snake whose occupied tiles are avoided
     * @param seed     the random seed
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if snake is null
     */
    public FoodBoard(int gridSize, SnakeCharacter snake, long seed) {
        this(gridSize, snake, new Random(seed));
    }

    /*
     * Shared construction used by the random-seeding constructors. Validates the
     * grid, then scatters DEFAULT_APPLE_COUNT apples and one pineapple.
     */
    private FoodBoard(int gridSize, SnakeCharacter snake, Random random) {
        this(gridSize, snake, DEFAULT_APPLE_COUNT, random, null, null);
        spawnInitial();
    }

    /**
     * Creates a board with an explicit, fixed starting layout. Intended for
     * tests that need deterministic positions; the supplied food is used verbatim
     * (the placement-vs-snake rule is NOT re-checked here) and the {@code seed}
     * still controls where items land after they are later eaten and relocated.
     *
     * @param gridSize      number of columns and rows (>= 1)
     * @param snake         the snake whose occupied tiles are avoided on relocate
     * @param apples        the initial apple positions
     * @param pineapple     the initial pineapple position
     * @param seed          the random seed used for re-spawning eaten items
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if snake, apples, or pineapple is null
     */
    public FoodBoard(int gridSize, SnakeCharacter snake, List<Coord> apples,
                     Coord pineapple, long seed) {
        this(gridSize, snake, apples.size(), new Random(seed),
                new ArrayList<>(apples), pineapple);
    }

    /*
     * Common field initialization. When the caller supplies an initial layout it
     * is stored directly; when null, the random-seeding constructor calls
     * spawnInitial() afterwards.
     */
    private FoodBoard(int gridSize, SnakeCharacter snake, int appleCount,
                      Random random, List<Coord> initialApples, Coord initialPineapple) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize must be at least 1");
        }
        if (snake == null) {
            throw new NullPointerException("snake must not be null");
        }
        this.gridSize = gridSize;
        this.snake = snake;
        this.random = random;
        this.appleCount = appleCount;
        this.apples = initialApples != null ? initialApples : new ArrayList<>(appleCount);
        this.pineapple = initialPineapple;
        this.applesConsumed = 0;
    }

    /**
     * Scatters all apples and the pineapple onto fresh random free tiles. Used
     * at construction and whenever the board must be reset (for example after a
     * wall collision restores the snake to its starting tiles).
     */
    public void spawnInitial() {
        apples.clear();
        Set<Coord> blocked = blockedTiles();
        for (int i = 0; i < appleCount; i++) {
            Coord free = randomFreeTile(blocked);
            apples.add(free);
            blocked.add(free);
        }
        pineapple = randomFreeTile(blocked);
    }

    /**
     * If the head lands on an apple, increments the consumed counter and
     * re-spawns that apple on a different free tile.
     *
     * @param head the snake's current head coordinate
     * @return true when an apple was eaten on this call
     */
    public boolean eatApple(Coord head) {
        int index = apples.indexOf(head);
        if (index < 0) {
            return false;
        }
        applesConsumed++;
        // Re-roll just the eaten apple onto a free tile; the other apples stay
        // put. The new tile must avoid the snake, the pineapple, and the
        // remaining apples.
        apples.remove(index);
        Set<Coord> blocked = new HashSet<>(snake.getSegments());
        blocked.addAll(apples);
        blocked.add(pineapple);
        blocked.addAll(portalTiles);
        apples.add(index, randomFreeTile(blocked));
        return true;
    }

    /**
     * If the head lands on the pineapple, re-spawns the pineapple on a different
     * free tile. The granted speed boost is applied by the caller.
     *
     * @param head the snake's current head coordinate
     * @return true when the pineapple was eaten on this call
     */
    public boolean eatPineapple(Coord head) {
        if (!pineapple.equals(head)) {
            return false;
        }
        pineapple = randomFreeTile(blockedTiles());
        return true;
    }

    /*
     * Every tile that is currently occupied and must not receive new food: all
     * snake segments, every apple, and the pineapple.
     */
    private Set<Coord> blockedTiles() {
        Set<Coord> blocked = new HashSet<>(snake.getSegments());
        blocked.addAll(apples);
        blocked.add(pineapple);
        blocked.addAll(portalTiles);
        return blocked;
    }

    /*
     * Chooses uniformly among tiles that are inside the grid and not in the
     * blocked set.
     *
     * @param blocked tiles that must be skipped
     * @return a random unoccupied tile
     * @throws IllegalStateException if no free tile exists
     */
    private Coord randomFreeTile(Set<Coord> blocked) {
        List<Coord> free = new ArrayList<>();
        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                Coord c = new Coord(x, y);
                if (!blocked.contains(c)) {
                    free.add(c);
                }
            }
        }
        if (free.isEmpty()) {
            throw new IllegalStateException("no free tile available for food");
        }
        return free.get(random.nextInt(free.size()));
    }

    /**
     * Resets the consumed counter to zero and re-scatters all food so nothing
     * overlaps the (likely just-reset) snake. Used after a wall collision.
     */
    public void reset() {
        applesConsumed = 0;
        spawnInitial();
    }

    /** @return the number of columns and rows of the underlying grid */
    public int getGridSize() {
        return gridSize;
    }

    /** @return an unmodifiable view of the current apple positions */
    public List<Coord> getApples() {
        return Collections.unmodifiableList(apples);
    }

    /** @return the current pineapple position */
    public Coord getPineapple() {
        return pineapple;
    }

    /** @return how many apples the player has consumed since the last reset */
    public int getApplesConsumed() {
        return applesConsumed;
    }

    /**
     * Updates the set of portal tiles that food must avoid when re-spawning.
     * Pass an empty set (or null) to clear the constraint.
     *
     * @param tiles the current portal positions, or null/empty for none
     */
    public void setPortalTiles(Set<Coord> tiles) {
        this.portalTiles = (tiles == null) ? Collections.emptySet() : tiles;
    }
}

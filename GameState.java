/**
 * GameState class
 * Pure backend model of the current game world. It owns the square grid
 * dimension, the player character, and the {@link FoodBoard} of apples and the
 * pineapple, and exposes grid-space queries used by both the renderer and
 * future tests.
 *
 * The grid is square: a single size variable defines both the number of
 * columns and rows. The default board is 15x15 with coordinates starting at
 * (0,0) in the top-left corner.
 *
 * No java.awt dependencies are used so the rules can be unit tested without
 * launching the GUI.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public class GameState {
    // Default square grid dimension (15 columns by 15 rows)
    public static final int DEFAULT_GRID_SIZE = 15;

    // Number of columns and rows on the (square) grid. Mutable so a level
    // transition can re-target an already-running state without breaking the
    // controllers and tests that hold a reference to it.
    private int gridSize;
    // The single player character on the board
    private final SnakeCharacter character;
    // The apples and pineapple scattered across the grid. Mutable so a level
    // transition can swap in a fresh, correctly-sized board without rebuilding
    // the controller or the surrounding GUI.
    private FoodBoard food;
    // The optional patrolling opponent. Null when no monster is in play so the
    // existing tests (which never add one) keep their original behavior.
    private Monster monster;
    // The optional chasing opponent. Null when no dynamic monster is in play so
    // the existing tests (which never add one) keep their original behavior.
    private DynamicMonster dynamicMonster;
    // The three teleport portals. Null until spawned so existing tests that
    // never install one keep their original behavior.
    private PortalManager portals;

    /**
     * Creates the default game state: a 15x15 grid with the starting character
     * and a randomly placed set of apples and one pineapple.
     */
    public GameState() {
        this(DEFAULT_GRID_SIZE, new SnakeCharacter());
    }

    /**
     * Creates a game state with a specific grid size and character, then
     * scatters a default food board (apples and pineapple) around the character.
     *
     * @param gridSize  number of columns and rows (>= 1)
     * @param character the player character
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if character is null
     */
    public GameState(int gridSize, SnakeCharacter character) {
        this(gridSize, character, new FoodBoard(gridSize, character));
    }

    /**
     * Creates a game state with an explicit food board. Used by tests that need
     * deterministic apple/pineapple positions.
     *
     * @param gridSize  number of columns and rows (>= 1)
     * @param character the player character
     * @param food      the board of apples and the pineapple
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if character or food is null
     */
    public GameState(int gridSize, SnakeCharacter character, FoodBoard food) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize must be at least 1");
        }
        if (character == null) {
            throw new NullPointerException("character must not be null");
        }
        if (food == null) {
            throw new NullPointerException("food must not be null");
        }
        this.gridSize = gridSize;
        this.character = character;
        this.food = food;
    }

    /** @return the number of columns and rows on the square grid */
    public int getGridSize() {
        return gridSize;
    }

    /**
     * Re-targets this state to a new grid dimension. Used by the multi-level
     * game when the board shrinks between levels, without rebuilding the state
     * (and thus without disturbing the controllers that already reference it).
     *
     * @param gridSize number of columns and rows (>= 1)
     * @throws IllegalArgumentException if gridSize is less than 1
     */
    public void setGridSize(int gridSize) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize must be at least 1");
        }
        this.gridSize = gridSize;
    }

    /**
     * Swaps in a new food board (for example, a freshly scattered board sized to
     * the current level's grid). Callers are responsible for building a board
     * that already avoids the current snake.
     *
     * @param food the new board of apples and the pineapple
     * @throws NullPointerException if food is null
     */
    public void setFood(FoodBoard food) {
        if (food == null) {
            throw new NullPointerException("food must not be null");
        }
        this.food = food;
    }

    /** @return the player character */
    public SnakeCharacter getCharacter() {
        return character;
    }

    /** @return the board of apples and the pineapple */
    public FoodBoard getFood() {
        return food;
    }

    /** @return the patrolling monster, or null when no monster is in play */
    public Monster getMonster() {
        return monster;
    }

    /**
     * Installs (or removes) the patrolling monster on the board. Passing null
     * disables the opponent.
     *
     * @param monster the monster to place, or null for none
     */
    public void setMonster(Monster monster) {
        this.monster = monster;
    }

    /** @return the chasing dynamic monster, or null when none is in play */
    public DynamicMonster getDynamicMonster() {
        return dynamicMonster;
    }

    /**
     * Installs (or removes) the chasing dynamic monster on the board. Passing
     * null disables the opponent.
     *
     * @param dynamicMonster the dynamic monster to place, or null for none
     */
    public void setDynamicMonster(DynamicMonster dynamicMonster) {
        this.dynamicMonster = dynamicMonster;
    }

    /** @return the portal manager, or null when no portals are in play */
    public PortalManager getPortals() {
        return portals;
    }

    /**
     * Installs (or removes) the portal manager on the board. Passing null
     * disables portals.
     *
     * @param portals the portal manager to place, or null for none
     */
    public void setPortals(PortalManager portals) {
        this.portals = portals;
    }

    /**
     * Reports whether a coordinate lies inside the playable grid.
     *
     * @param c the coordinate to test
     * @return true when 0 <= x < gridSize and 0 <= y < gridSize
     */
    public boolean isWithinBounds(Coord c) {
        return c.getX() >= 0 && c.getX() < gridSize
                && c.getY() >= 0 && c.getY() < gridSize;
    }

    /**
     * Determines whether the checker pattern treats this tile as the "light"
     * shade. Using the parity of (x + y) yields a standard checkerboard.
     *
     * @param c the tile coordinate
     * @return true for the light tile, false for the dark tile
     */
    public boolean isLightTile(Coord c) {
        return ((c.getX() + c.getY()) % 2) == 0;
    }
}

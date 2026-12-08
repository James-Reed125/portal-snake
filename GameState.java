/**
 * GameState class
 * Pure backend model of the current game world. It owns the square grid
 * dimension and the player character, and exposes grid-space queries used by
 * both the renderer and future tests.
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

    // Number of columns and rows on the (square) grid
    private final int gridSize;
    // The single player character on the board
    private final SnakeCharacter character;

    /**
     * Creates the default game state: a 15x15 grid with the starting character.
     */
    public GameState() {
        this(DEFAULT_GRID_SIZE, new SnakeCharacter());
    }

    /**
     * Creates a game state with a specific grid size and character.
     *
     * @param gridSize  number of columns and rows (>= 1)
     * @param character the player character
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if character is null
     */
    public GameState(int gridSize, SnakeCharacter character) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize must be at least 1");
        }
        if (character == null) {
            throw new NullPointerException("character must not be null");
        }
        this.gridSize = gridSize;
        this.character = character;
    }

    /** @return the number of columns and rows on the square grid */
    public int getGridSize() {
        return gridSize;
    }

    /** @return the player character */
    public SnakeCharacter getCharacter() {
        return character;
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

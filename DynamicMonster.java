import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * DynamicMonster class
 * Pure backend model for a second, chasing opponent ("the dynamic monster").
 * Unlike the patrolling {@link Monster}, which follows a fixed perimeter loop,
 * this monster hunts the player: on every step it re-targets the tile that lies
 * {@value #TARGET_AHEAD} squares directly ahead of the snake's head along the
 * head's current facing {@link Direction}, then closes the gap by exactly one
 * tile. Movement is always strictly vertical or horizontal (never diagonal), so
 * the monster advances along a Manhattan path toward its moving target.
 *
 * Predicted-target bounds: because the snake can face a wall, the tile three
 * squares ahead can fall outside the grid. The target is therefore clamped into
 * {@code [0, gridSize - 1]} on both axes before it is used, so the monster always
 * steers toward a legal tile. The monster never leaves the grid on its own step
 * either: a step that would cross a boundary is skipped on that axis.
 *
 * Spawn rules (enforced by {@link #respawn}): the monster may start on any tile
 * that is strictly more than {@value #MIN_SPAWN_DISTANCE} Chebyshev squares from
 * every snake segment, is not sitting on a food tile, is not on top of the other
 * (patrolling) monster, and is inside the grid. A brand-new random valid tile is
 * chosen after every death (see {@link MovementController}).
 *
 * Speed is intentionally NOT tracked here, mirroring {@link Monster}. This type's
 * {@code DEFAULT_DYNAMIC_TICK_MILLIS} constant is exposed so {@link MovementController}
 * can run the chase on its own cadence, slower than the snake, independent of the
 * Swing timer. Touching any part of the snake is lethal to the snake, but that
 * collision rule lives in {@link MovementController}; this class only models the
 * monster's position and its greedy chase toward the predicted head tile.
 *
 * This type uses no java.awt dependencies so its path and spawn rules can be
 * unit tested without the GUI.
 *
 * @author Purdue CS
 * @version December 9, 2026
 */
public class DynamicMonster {
    // How many tiles ahead of the snake's head the monster aims to reach.
    public static final int TARGET_AHEAD = 3;

    // Default milliseconds between this monster's steps. Chosen to be exactly
    // 2.5x the snake's {@value MovementController#DEFAULT_TICK_INTERVAL_MILLIS} ms
    // default (independent of it), i.e. the chaser moves at 40% of the snake's
    // speed so it stays dodgeable.
    public static final int DEFAULT_DYNAMIC_TICK_MILLIS = 500;

    // The monster must spawn strictly further than this many tiles (Chebyshev)
    // from every snake segment.
    public static final int MIN_SPAWN_DISTANCE = 3;

    // Number of columns and rows on the square grid this monster lives on.
    private final int gridSize;

    // The tile the monster currently occupies.
    private Coord position;

    /**
     * Creates a dynamic monster on the 15x15 default grid.
     */
    public DynamicMonster() {
        this(GameState.DEFAULT_GRID_SIZE);
    }

    /**
     * Creates a dynamic monster on a grid of the given size, initially parked at
     * the top-left corner {@code (0,0)} so callers (or {@link #respawn}) can place
     * it. Tests commonly construct this way and then move it explicitly.
     *
     * @param gridSize number of columns and rows (>= 1)
     * @throws IllegalArgumentException if gridSize is less than 1
     */
    public DynamicMonster(int gridSize) {
        if (gridSize < 1) {
            throw new IllegalArgumentException("gridSize must be at least 1");
        }
        this.gridSize = gridSize;
        this.position = new Coord(0, 0);
    }

    /**
     * Creates a dynamic monster already standing on a specific tile of a grid.
     *
     * @param gridSize number of columns and rows (>= 1)
     * @param position the starting tile
     * @throws IllegalArgumentException if gridSize is less than 1
     * @throws NullPointerException     if position is null
     */
    public DynamicMonster(int gridSize, Coord position) {
        this(gridSize);
        if (position == null) {
            throw new NullPointerException("position must not be null");
        }
        this.position = position;
    }

    /** @return the number of columns and rows of the underlying grid */
    public int getGridSize() {
        return gridSize;
    }

    /** @return the current tile the monster occupies */
    public Coord getPosition() {
        return position;
    }

    /**
     * Places the monster directly on a specific tile. Used by tests and by
     * {@link #respawn} after a valid tile has been selected.
     *
     * @param position the tile to occupy
     * @throws NullPointerException if position is null
     */
    public void setPosition(Coord position) {
        if (position == null) {
            throw new NullPointerException("position must not be null");
        }
        this.position = position;
    }

    /**
     * Computes the tile the monster is currently hunting: the head's location
     * projected {@value #TARGET_AHEAD} squares along its facing direction, then
     * clamped into the grid so a predicted off-board target still resolves to a
     * legal on-board tile. Exposed for testing and for {@link #advance}.
     *
     * @param head      the snake's current head coordinate
     * @param direction the snake's current facing direction
     * @return the clamped predicted target tile, always inside the grid
     * @throws NullPointerException if any argument is null
     */
    public Coord predictedTarget(Coord head, Direction direction) {
        if (head == null || direction == null) {
            throw new NullPointerException("head and direction must not be null");
        }
        int rawX = head.getX() + direction.getDx() * TARGET_AHEAD;
        int rawY = head.getY() + direction.getDy() * TARGET_AHEAD;
        // Clamp so a target aimed past a wall still lands on a legal tile.
        return new Coord(clamp(rawX), clamp(rawY));
    }

    /**
     * Advances the monster exactly one orthogonal tile toward the tile three
     * squares ahead of the snake's head. The target is recomputed on every call
     * from the snake's current head and facing direction, so the monster tracks a
     * moving target. The chosen step reduces the Manhattan distance to the target
     * along a single axis (preferring the larger axis gap, with a deterministic
     * tie-break on x). If the monster is already standing on the target, or is
     * blocked by a grid boundary on its only closing axis, it stays put for this
     * step rather than moving diagonally or off-board.
     *
     * @param head      the snake's current head coordinate
     * @param direction the snake's current facing direction
     * @throws NullPointerException if any argument is null
     */
    public void advance(Coord head, Direction direction) {
        if (head == null || direction == null) {
            throw new NullPointerException("head and direction must not be null");
        }
        Coord target = predictedTarget(head, direction);
        int dx = target.getX() - position.getX();
        int dy = target.getY() - position.getY();

        // Already on the target tile: hold position (no diagonal, no wasted step).
        if (dx == 0 && dy == 0) {
            return;
        }

        // Prefer the axis with the greater remaining gap; tie-break on x. Both the
        // axis choice and the sign are derived only from the target, and the step
        // is a single unit on exactly one axis, guaranteeing orthogonal movement.
        // After the early return above, at least one of dx/dy is non-zero, so
        // exactly one of these two branches runs.
        if (dx != 0 && Math.abs(dx) >= Math.abs(dy)) {
            stepX(Integer.signum(dx));
        } else {
            stepY(Integer.signum(dy));
        }
    }

    /*
     * Moves one tile horizontally if that stays inside the grid; otherwise the
     * step is skipped (the monster will re-evaluate on its next move).
     */
    private void stepX(int sign) {
        int nx = position.getX() + sign;
        if (nx >= 0 && nx < gridSize) {
            position = new Coord(nx, position.getY());
        }
    }

    /*
     * Moves one tile vertically if that stays inside the grid; otherwise the step
     * is skipped (the monster will re-evaluate on its next move).
     */
    private void stepY(int sign) {
        int ny = position.getY() + sign;
        if (ny >= 0 && ny < gridSize) {
            position = new Coord(position.getX(), ny);
        }
    }

    /*
     * Clamps a coordinate index into [0, gridSize - 1].
     */
    private int clamp(int value) {
        return Math.max(0, Math.min(gridSize - 1, value));
    }

    /*
     * Chebyshev (king-move) distance between two tiles: the larger of the
     * horizontal and vertical separations. Matches Monster's spawn-distance rule.
     */
    private static int chebyshev(Coord a, Coord b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /**
     * Picks a new random valid spawn tile for this monster. A tile is valid when
     * it is inside the grid, strictly further than {@value #MIN_SPAWN_DISTANCE}
     * Chebyshev squares from every snake segment, not occupied by any food tile,
     * and not occupied by the other (patrolling) monster.
     *
     * @param snake         tiles currently occupied by the snake
     * @param food          tiles currently occupied by apples/pineapple
     * @param otherMonster  the tile held by the patrolling monster, or {@code null}
     *                      when no such monster is in play
     * @param random        source of randomness for the chosen tile
     * @throws NullPointerException  if snake, food, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public void respawn(List<Coord> snake, Set<Coord> food, Coord otherMonster,
                        Random random) {
        respawn(snake, food, otherMonster, random, MIN_SPAWN_DISTANCE);
    }

    /**
     * Distance-aware respawn used by smaller levels: the required Chebyshev
     * distance from the snake is supplied by the caller so a tight board still
     * admits at least one valid spawn tile.
     *
     * @param snake        tiles currently occupied by the snake
     * @param food         tiles currently occupied by apples/pineapple
     * @param otherMonster the tile held by the patrolling monster, or {@code null}
     * @param random       source of randomness for the chosen tile
     * @param minDistance  required Chebyshev distance to keep from the snake
     * @throws NullPointerException  if snake, food, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public void respawn(List<Coord> snake, Set<Coord> food, Coord otherMonster,
                        Random random, int minDistance) {
        if (snake == null || food == null || random == null) {
            throw new NullPointerException("snake, food, and random must not be null");
        }
        List<Coord> valid = validSpawnTiles(snake, food, otherMonster, minDistance);
        if (valid.isEmpty()) {
            throw new IllegalStateException("no valid dynamic monster spawn available");
        }
        this.position = valid.get(random.nextInt(valid.size()));
    }

    /**
     * Convenience overload that builds the food set from the board and reads the
     * other monster's tile, so callers do not have to assemble the blocked set.
     *
     * @param snake         the snake whose segments must be avoided
     * @param board         the food board whose tiles must be avoided
     * @param otherMonster  the patrolling monster to avoid, or {@code null}
     * @param random        source of randomness for the chosen tile
     * @throws NullPointerException  if snake, board, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public void respawn(SnakeCharacter snake, FoodBoard board, Monster otherMonster,
                        Random random) {
        respawn(snake, board, otherMonster, random, MIN_SPAWN_DISTANCE);
    }

    /**
     * Convenience overload that lets the caller tune the required Chebyshev
     * distance from the snake; used on smaller grids.
     *
     * @param snake         the snake whose segments must be avoided
     * @param board         the food board whose tiles must be avoided
     * @param otherMonster  the patrolling monster to avoid, or {@code null}
     * @param random        source of randomness for the chosen tile
     * @param minDistance   required Chebyshev distance from the snake
     * @throws NullPointerException  if snake, board, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public void respawn(SnakeCharacter snake, FoodBoard board, Monster otherMonster,
                        Random random, int minDistance) {
        if (snake == null || board == null) {
            throw new NullPointerException("snake and board must not be null");
        }
        Set<Coord> food = new HashSet<>(board.getApples());
        food.add(board.getPineapple());
        Coord otherPos = (otherMonster != null) ? otherMonster.getPosition() : null;
        respawn(snake.getSegments(), food, otherPos, random, minDistance);
    }

    /*
     * Collects every grid tile that satisfies the spawn rules: in-bounds, far
     * enough from the snake, off every food tile, and off the other monster.
     */
    private List<Coord> validSpawnTiles(List<Coord> snake, Set<Coord> food,
                                        Coord otherMonster, int minDistance) {
        List<Coord> valid = new ArrayList<>();
        for (int y = 0; y < gridSize; y++) {
            for (int x = 0; x < gridSize; x++) {
                Coord tile = new Coord(x, y);
                if (food.contains(tile)) {
                    continue;
                }
                if (otherMonster != null && otherMonster.equals(tile)) {
                    continue;
                }
                boolean farFromSnake = true;
                for (Coord seg : snake) {
                    if (chebyshev(tile, seg) <= minDistance) {
                        farFromSnake = false;
                        break;
                    }
                }
                if (farFromSnake) {
                    valid.add(tile);
                }
            }
        }
        return valid;
    }

    /**
     * Creates a fresh dynamic monster on the given grid and places it on a random
     * valid tile.
     *
     * @param gridSize     number of columns and rows (>= 1)
     * @param snake        the snake whose segments must be avoided
     * @param board        the food board whose tiles must be avoided
     * @param otherMonster the patrolling monster to avoid, or {@code null}
     * @param random       source of randomness for the chosen tile
     * @return a newly spawned dynamic monster
     * @throws NullPointerException  if snake, board, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public static DynamicMonster spawnRandom(int gridSize, SnakeCharacter snake,
                                             FoodBoard board, Monster otherMonster,
                                             Random random) {
        return spawnRandom(gridSize, snake, board, otherMonster, random, MIN_SPAWN_DISTANCE);
    }

    /**
     * Grid-and-distance-aware factory used by the multi-level game so every
     * level's chasing monster is placed with a spawn distance tuned for that
     * level's board size.
     *
     * @param gridSize     number of columns and rows (>= 1)
     * @param snake        the snake whose segments must be avoided
     * @param board        the food board whose tiles must be avoided
     * @param otherMonster the patrolling monster to avoid, or {@code null}
     * @param random       source of randomness for the chosen tile
     * @param minDistance  required Chebyshev distance from the snake
     * @return a newly spawned dynamic monster
     * @throws NullPointerException  if snake, board, or random is null
     * @throws IllegalStateException if no valid spawn tile exists
     */
    public static DynamicMonster spawnRandom(int gridSize, SnakeCharacter snake,
                                             FoodBoard board, Monster otherMonster,
                                             Random random, int minDistance) {
        DynamicMonster monster = new DynamicMonster(gridSize);
        monster.respawn(snake, board, otherMonster, random, minDistance);
        return monster;
    }
}

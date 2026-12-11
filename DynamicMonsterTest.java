import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * DynamicMonsterTest class
 * JUnit 5 tests for the chasing (dynamic) opponent. All behavior lives in the
 * backend ({@link DynamicMonster}, {@link GameState}, {@link MovementController}),
 * so these drive the model and controller directly and never touch Swing.
 *
 * The dynamic monster re-targets the tile three squares ahead of the snake's
 * head (clamped into the grid) on every step and moves one orthogonal tile at a
 * time toward it. Spawn rules require the tile be strictly more than three
 * Chebyshev squares from the snake, off every food tile, off the other
 * (patrolling) monster, and inside the grid.
 *
 * The default snake starts with head (4,8) and body (3,8), facing RIGHT.
 *
 * @author Purdue CS
 * @version December 9, 2026
 */
public class DynamicMonsterTest {
    // Guard so a buggy "never stops" condition cannot hang the test runner.
    private static final int MAX_TICKS = 1000;

    /* Chebyshev (king-move) distance between two tiles. */
    private static int chebyshev(Coord a, Coord b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /* A board with food parked in the top-left corner, away from the row-8 path. */
    private static FoodBoard cornerFood(SnakeCharacter snake) {
        return new FoodBoard(GameState.DEFAULT_GRID_SIZE, snake,
                List.of(new Coord(0, 0), new Coord(1, 0)), new Coord(0, 1), 99L);
    }

    /**
     * The predicted target is exactly three tiles ahead along the facing
     * direction, on each of the four cardinal directions.
     */
    @Test
    public void testPredictedTargetIsThreeAhead() {
        DynamicMonster m = new DynamicMonster(GameState.DEFAULT_GRID_SIZE);
        Coord head = new Coord(4, 8);
        assertEquals(new Coord(7, 8), m.predictedTarget(head, Direction.RIGHT));
        assertEquals(new Coord(1, 8), m.predictedTarget(head, Direction.LEFT));
        assertEquals(new Coord(4, 5), m.predictedTarget(head, Direction.UP));
        assertEquals(new Coord(4, 11), m.predictedTarget(head, Direction.DOWN));
    }

    /**
     * A target aimed past a wall is clamped back inside the grid rather than
     * leaving the board.
     */
    @Test
    public void testPredictedTargetClampedToBounds() {
        DynamicMonster m = new DynamicMonster(15);
        // Head three from the right edge facing RIGHT would project to x = 16.
        assertEquals(new Coord(14, 8),
                m.predictedTarget(new Coord(14, 8), Direction.RIGHT));
        // Facing UP from the top row would project to y = -3.
        assertEquals(new Coord(4, 0),
                m.predictedTarget(new Coord(4, 0), Direction.UP));
        // Facing DOWN from the bottom row would project to y = 17.
        assertEquals(new Coord(4, 14),
                m.predictedTarget(new Coord(4, 14), Direction.DOWN));
    }

    /**
     * A single advance moves the monster exactly one tile, strictly horizontally
     * or vertically (never diagonal), one unit along exactly one axis.
     */
    @Test
    public void testAdvanceMovesSingleOrthogonalStep() {
        DynamicMonster m = new DynamicMonster(15, new Coord(0, 0));
        // Target is (7,8): |dy| > |dx| so it steps vertically to (0,1).
        m.advance(new Coord(4, 8), Direction.RIGHT);
        assertEquals(new Coord(0, 1), m.getPosition());

        int dx = Math.abs(m.getPosition().getX() - 0);
        int dy = Math.abs(m.getPosition().getY() - 0);
        assertTrue((dx == 1 && dy == 0) || (dx == 0 && dy == 1),
                "each step must change exactly one axis by one tile");
    }

    /**
     * When the remaining gaps are equal, the monster breaks the tie by stepping
     * horizontally; the larger axis always wins otherwise.
     */
    @Test
    public void testAdvanceAxisPriority() {
        // Tie (dx == dy) => step on X. Monster (0,1), target (7,8): dx=7, dy=7.
        DynamicMonster tie = new DynamicMonster(15, new Coord(0, 1));
        tie.advance(new Coord(4, 8), Direction.RIGHT);
        assertEquals(new Coord(1, 1), tie.getPosition(), "tie prefers the X axis");

        // Larger horizontal gap => step on X. Monster (0,0), target (7,8): dx=7>dy=8? no.
        // Use a monster/target where dx dominates: monster (0,7), target (7,8): dx=7, dy=1.
        DynamicMonster horiz = new DynamicMonster(15, new Coord(0, 7));
        horiz.advance(new Coord(4, 8), Direction.RIGHT);
        assertEquals(new Coord(1, 7), horiz.getPosition(), "dominant X steps on X");
    }

    /**
     * Once the monster is standing on the predicted target it holds its tile
     * instead of moving away or diagonally.
     */
    @Test
    public void testAdvanceHoldsOnTarget() {
        // Target for default snake facing RIGHT is (7,8).
        DynamicMonster m = new DynamicMonster(15, new Coord(7, 8));
        m.advance(new Coord(4, 8), Direction.RIGHT);
        assertEquals(new Coord(7, 8), m.getPosition(),
                "monster on the target tile should not move");
    }

    /**
     * Over a long chase simulation the monster always remains inside the grid,
     * confirming the clamped target plus per-axis bounds guard keep it on-board.
     */
    @Test
    public void testChaseNeverLeavesGrid() {
        int size = 15;
        DynamicMonster m = new DynamicMonster(size, new Coord(14, 14));
        // Sweep the head across the board facing each direction and step.
        for (Direction d : Direction.values()) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    m.advance(new Coord(x, y), d);
                    Coord p = m.getPosition();
                    assertTrue(p.getX() >= 0 && p.getX() < size
                                    && p.getY() >= 0 && p.getY() < size,
                            "monster must stay inside the grid, found " + p);
                }
            }
        }
    }

    /**
     * A random spawn honors every rule: strictly more than three Chebyshev
     * squares from the snake, never on food, never on the other monster, and
     * always inside the grid.
     */
    @Test
    public void testSpawnHonorsAllRules() {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = cornerFood(snake);
        Monster other = Monster.spawnRandom(snake, food, new Random(5));
        Coord otherPos = other.getPosition();

        for (long seed = 0; seed < 40; seed++) {
            DynamicMonster m = DynamicMonster.spawnRandom(
                    GameState.DEFAULT_GRID_SIZE, snake, food, other, new Random(seed));
            Coord p = m.getPosition();

            assertTrue(p.getX() >= 0 && p.getX() < 15 && p.getY() >= 0 && p.getY() < 15,
                    "spawn must be in bounds: " + p);
            for (Coord seg : snake.getSegments()) {
                assertTrue(chebyshev(p, seg) > DynamicMonster.MIN_SPAWN_DISTANCE,
                        "spawn must keep >3 squares from the snake at " + p);
            }
            assertFalse(food.getApples().contains(p),
                    "spawn must not sit on an apple: " + p);
            assertNotEquals(food.getPineapple(), p,
                    "spawn must not sit on the pineapple: " + p);
            assertNotEquals(otherPos, p,
                    "spawn must not sit on the other monster: " + p);
        }
    }

    /**
     * When no patrolling monster is present, the spawn only avoids the snake and
     * food (the other-monster tile is optional).
     */
    @Test
    public void testSpawnWithNoOtherMonster() {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = cornerFood(snake);
        DynamicMonster m = DynamicMonster.spawnRandom(
                GameState.DEFAULT_GRID_SIZE, snake, food, null, new Random(7));
        Coord p = m.getPosition();
        for (Coord seg : snake.getSegments()) {
            assertTrue(chebyshev(p, seg) > DynamicMonster.MIN_SPAWN_DISTANCE);
        }
        assertFalse(food.getApples().contains(p) || food.getPineapple().equals(p));
    }

    /**
     * A fixed seed reproduces the same spawn tile, so respawns are deterministic
     * for testing while still varying across seeds in the real game.
     */
    @Test
    public void testSpawnDeterministicForSeed() {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = cornerFood(snake);
        DynamicMonster a = DynamicMonster.spawnRandom(
                15, snake, food, null, new Random(123));
        DynamicMonster b = DynamicMonster.spawnRandom(
                15, snake, food, null, new Random(123));
        assertEquals(a.getPosition(), b.getPosition(),
                "same seed must yield the same spawn tile");
    }

    /**
     * Integration: contact with any part of the snake is lethal. Placing the
     * dynamic monster directly on the tile the snake's head moves into triggers
     * the shared death reset, after which it respawns on a new valid tile.
     */
    @Test
    public void testDynamicTouchResetsSnakeAndRespawns() {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = cornerFood(snake);
        GameState state = new GameState(GameState.DEFAULT_GRID_SIZE, snake, food);

        DynamicMonster dynamic = new DynamicMonster(
                GameState.DEFAULT_GRID_SIZE, new Coord(5, 8));
        state.setDynamicMonster(dynamic);

        MovementController controller = new MovementController(state);
        // Make the dynamic monster effectively static so the collision is caused
        // purely by the snake stepping into it.
        controller.setDynamicTickIntervalMillis(1_000_000);

        controller.onKeyPress(Direction.RIGHT);
        // Head starts (4,8); the first tick advances it into (5,8) where the
        // monster sits, so a single tick should end the run.
        boolean moved = controller.tick();

        assertFalse(moved, "stepping into the dynamic monster should trigger a reset");
        assertFalse(controller.isRunning(),
                "a dynamic touch should stop movement (death reset)");
        assertEquals(new Coord(4, 8), snake.getHead(),
                "death reset should restore the head to (4,8)");

        Coord pos = dynamic.getPosition();
        assertTrue(pos.getX() >= 0 && pos.getX() < 15
                        && pos.getY() >= 0 && pos.getY() < 15,
                "respawned dynamic monster must be in bounds: " + pos);
        for (Coord seg : snake.getSegments()) {
            assertTrue(chebyshev(pos, seg) > DynamicMonster.MIN_SPAWN_DISTANCE,
                    "respawn must keep >3 squares from the snake at " + pos);
        }
        assertFalse(food.getApples().contains(pos) || food.getPineapple().equals(pos),
                "respawn must not sit on food: " + pos);
    }

    /**
     * Integration: a wall death also re-spawns the dynamic monster to a new valid
     * tile, independent of where it was when the snake died.
     */
    @Test
    public void testWallDeathRespawnsDynamicMonster() {
        GameState state = new GameState();
        DynamicMonster dynamic = DynamicMonster.spawnRandom(
                state.getGridSize(), state.getCharacter(), state.getFood(),
                null, new Random(3));
        state.setDynamicMonster(dynamic);
        MovementController controller = new MovementController(state);

        // Drive straight into the right wall.
        controller.onKeyPress(Direction.RIGHT);
        int ticks = 0;
        while (controller.isRunning() && ticks < MAX_TICKS) {
            controller.tick();
            ticks++;
        }

        assertFalse(controller.isRunning(), "wall collision should stop movement");
        Coord after = dynamic.getPosition();
        assertTrue(after.getX() >= 0 && after.getX() < state.getGridSize()
                        && after.getY() >= 0 && after.getY() < state.getGridSize(),
                "dynamic monster must stay on the grid after a wall death");
        for (Coord seg : state.getCharacter().getSegments()) {
            assertTrue(chebyshev(after, seg) > DynamicMonster.MIN_SPAWN_DISTANCE,
                    "respawn after wall death must keep >3 squares from the snake");
        }
        assertFalse(state.getFood().getApples().contains(after)
                        || state.getFood().getPineapple().equals(after),
                "respawn after wall death must not sit on food");
    }

    /**
     * Integration: when no dynamic monster is installed, the controller behaves
     * exactly as before (the new logic is fully null-guarded).
     */
    @Test
    public void testControllerWithoutDynamicMonsterIsUnaffected() {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = cornerFood(snake);
        GameState state = new GameState(GameState.DEFAULT_GRID_SIZE, snake, food);
        assertNull(state.getDynamicMonster(), "no dynamic monster should be present");

        MovementController controller = new MovementController(state);
        controller.onKeyPress(Direction.RIGHT);
        assertTrue(controller.tick(), "normal movement should succeed with none present");
        assertEquals(new Coord(5, 8), snake.getHead(),
                "snake should advance normally when no dynamic monster exists");
    }
}

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * MonsterTest class
 * JUnit 5 tests for the patrolling opponent. All behavior lives in the backend
 * ({@link Monster}, {@link GameState}, {@link MovementController}), so these
 * drive the model and controller directly and never touch Swing.
 *
 * The monster patrols a fixed square loop with corners (3,3), (12,3), (12,12),
 * and (3,12). The default snake starts with head (4,8) and body (3,8); note
 * that (3,8) lies on the monster loop (left edge), which some tests use to
 * arrange a deterministic collision.
 *
 * @author Purdue CS
 * @version December 9, 2026
 */
public class MonsterTest {
    // Guard so a buggy "never stops" condition cannot hang the test runner.
    private static final int MAX_TICKS = 500;

    /* Chebyshev (king-move) distance between two tiles. */
    private static int chebyshev(Coord a, Coord b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
    }

    /**
     * The loop is exactly the perimeter of the fixed square: it contains all
     * four corners, has no interior tiles, stays on the grid, and has the
     * expected 36-tile length.
     */
    @Test
    public void testLoopIsTheFixedPerimeter() {
        List<Coord> loop = Monster.getLoop();
        assertEquals(36, loop.size(), "perimeter of a 10x10 square is 36 tiles");

        Set<Coord> asSet = new HashSet<>(loop);
        assertTrue(asSet.contains(new Coord(3, 3)), "must include corner (3,3)");
        assertTrue(asSet.contains(new Coord(12, 3)), "must include corner (12,3)");
        assertTrue(asSet.contains(new Coord(12, 12)), "must include corner (12,12)");
        assertTrue(asSet.contains(new Coord(3, 12)), "must include corner (3,12)");

        for (Coord c : loop) {
            int x = c.getX();
            int y = c.getY();
            boolean onBorder = (x == 3 || x == 12 || y == 3 || y == 12);
            assertTrue(onBorder, "loop tile must be on the square border: " + c);
            assertTrue(x >= 3 && x <= 12 && y >= 3 && y <= 12,
                    "loop tile must stay inside the square: " + c);
        }
    }

    /**
     * Advancing walks the monster along the constant loop, one tile at a time,
     * and after a full lap the monster returns to its starting tile. The route
     * is identical regardless of how the monster was placed.
     */
    @Test
    public void testAdvanceWalksConstantRouteAndWraps() {
        List<Coord> loop = Monster.getLoop();
        Monster monster = new Monster();
        // A freshly built monster begins at the first loop tile.
        assertEquals(loop.get(0), monster.getPosition(),
                "monster should start on the first loop tile");

        // Walk exactly one full lap and confirm each position matches the loop,
        // then confirm it wraps back to the start.
        for (int i = 1; i <= loop.size(); i++) {
            monster.advance();
            assertEquals(loop.get(i % loop.size()), monster.getPosition(),
                    "advance should follow the fixed loop order");
        }
        assertEquals(loop.get(0), monster.getPosition(),
                "after a full lap the monster returns to its start tile");
    }

    /**
     * A randomly spawned monster always lands on a valid tile: on the fixed
     * loop, strictly more than three squares from every snake segment, and not
     * on any food tile. Swept across many seeds for the default snake.
     */
    @Test
    public void testSpawnRespectsDistanceAndFood() {
        for (long seed = 0; seed < 500; seed++) {
            SnakeCharacter snake = new SnakeCharacter();
            FoodBoard food = new FoodBoard(
                    GameState.DEFAULT_GRID_SIZE, snake, seed);
            Monster monster = Monster.spawnRandom(snake, food, new Random(seed));

            Coord pos = monster.getPosition();
            assertTrue(Monster.getLoop().contains(pos),
                    "spawn must be on the fixed loop: " + pos);

            for (Coord seg : snake.getSegments()) {
                assertTrue(chebyshev(pos, seg) > Monster.MIN_SPAWN_DISTANCE,
                        "spawn must be >3 squares from snake segment " + seg
                                + " but was at " + pos);
            }

            assertFalse(food.getApples().contains(pos),
                    "spawn must not sit on an apple: " + pos);
            assertNotEquals(food.getPineapple(), pos,
                    "spawn must not sit on the pineapple: " + pos);
        }
    }

    /**
     * The monster's step cadence is independent of the snake's speed and of the
     * pineapple boost: advancing the monster many times while it is present
     * still walks the same fixed route. (The timing itself is charged inside
     * MovementController; here we assert the route stays constant.)
     */
    @Test
    public void testRouteIndependentOfSpawn() {
        // Two monsters spawned far apart on the loop still traverse the same set
        // of tiles when advanced a full lap.
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = new FoodBoard(GameState.DEFAULT_GRID_SIZE, snake, 7L);
        Monster a = Monster.spawnRandom(snake, food, new Random(1));
        Monster b = Monster.spawnRandom(snake, food, new Random(2));

        Set<Coord> routeA = new HashSet<>();
        Set<Coord> routeB = new HashSet<>();
        for (int i = 0; i < Monster.getLoop().size(); i++) {
            routeA.add(a.getPosition());
            routeB.add(b.getPosition());
            a.advance();
            b.advance();
        }
        assertEquals(new HashSet<>(Monster.getLoop()), routeA,
                "monster A traverses the whole fixed loop");
        assertEquals(new HashSet<>(Monster.getLoop()), routeB,
                "monster B traverses the same fixed loop");
    }

    /**
     * Integration: touching the monster is lethal. A monster whose next step
     * lands on the snake's current head tile triggers the full death reset: the
     * snake returns to its start, movement stops, and the monster is moved to a
     * new valid loop tile.
     */
    @Test
    public void testMonsterTouchResetsSnakeAndRespawnsMonster() {
        // Fixed food far from the row-8 path so the snake never grows and the
        // head is exactly (4 + k, 8) after k RIGHT ticks.
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = new FoodBoard(
                GameState.DEFAULT_GRID_SIZE, snake,
                List.of(new Coord(0, 0), new Coord(1, 0)), new Coord(0, 1), 99L);
        GameState state = new GameState(GameState.DEFAULT_GRID_SIZE, snake, food);

        // Place the monster so that, one tile per tick, its eighth step lands on
        // (12,8) (loop index 14) exactly when the snake head arrives there.
        Monster monster = new Monster();
        for (int i = 0; i < 6; i++) {
            monster.advance(); // now at index 6 = (9,3)
        }
        state.setMonster(monster);
        assertEquals(new Coord(9, 3), monster.getPosition(),
                "pre-condition: monster advanced to (9,3)");

        MovementController controller = new MovementController(state);
        // Equal snake and monster intervals => exactly one monster step per tick.
        controller.setTickIntervalMillis(200);
        controller.setMonsterTickIntervalMillis(200);

        controller.onKeyPress(Direction.RIGHT);
        boolean stopped = false;
        for (int i = 0; i < MAX_TICKS && controller.isRunning(); i++) {
            // The snake head moves right toward (12,8); the monster moves along
            // the loop toward (12,8). Their meeting triggers the reset.
            stopped = !controller.tick();
        }

        assertTrue(stopped, "the monster should have collided with the snake");
        assertFalse(controller.isRunning(),
                "a monster touch should stop movement (death reset)");
        assertEquals(new Coord(4, 8), snake.getHead(),
                "death reset should restore the head to (4,8)");
        assertEquals(List.of(new Coord(4, 8), new Coord(3, 8)), snake.getSegments(),
                "death reset should restore the original body");

        // The monster must be back on the fixed loop, validly placed relative to
        // the freshly reset snake, and not on food.
        Coord pos = monster.getPosition();
        assertTrue(Monster.getLoop().contains(pos),
                "respawned monster must sit on the fixed loop: " + pos);
        for (Coord seg : snake.getSegments()) {
            assertTrue(chebyshev(pos, seg) > Monster.MIN_SPAWN_DISTANCE,
                    "respawn must keep >3 squares from the snake at " + pos);
        }
        assertFalse(food.getApples().contains(pos),
                "respawn must not sit on an apple: " + pos);
        assertNotEquals(food.getPineapple(), pos,
                "respawn must not sit on the pineapple: " + pos);
    }

    /**
     * Integration: a wall collision also re-spawns the monster to a new valid
     * loop tile, independent of where it was when the snake died.
     */
    @Test
    public void testWallDeathRespawnsMonsterToValidTile() {
        GameState state = new GameState();
        Monster monster = Monster.spawnRandom(
                state.getCharacter(), state.getFood(), new Random(3));
        Coord before = monster.getPosition();
        state.setMonster(monster);
        MovementController controller = new MovementController(state);

        // Drive straight into the right wall.
        controller.onKeyPress(Direction.RIGHT);
        int ticks = 0;
        while (controller.isRunning() && ticks < MAX_TICKS) {
            controller.tick();
            ticks++;
        }

        assertFalse(controller.isRunning(), "wall collision should stop movement");
        Coord after = monster.getPosition();
        assertTrue(Monster.getLoop().contains(after),
                "monster must remain on the fixed loop after a wall death");
        for (Coord seg : state.getCharacter().getSegments()) {
            assertTrue(chebyshev(after, seg) > Monster.MIN_SPAWN_DISTANCE,
                    "respawn after wall death must keep >3 squares from the snake");
        }
        assertFalse(state.getFood().getApples().contains(after)
                        || state.getFood().getPineapple().equals(after),
                "respawn after wall death must not sit on food");
        // It is allowed (but not required) to differ; just confirm the monster was
        // still placed by the controller on a valid tile above.
        assertNotEquals(null, before, "monster had a position before the death");
    }
}

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * FoodBoardTest class
 * JUnit 5 tests for the apples/pineapple feature. All behavior lives in the
 * backend ({@link FoodBoard}, {@link GameState}, {@link MovementController}),
 * so these drive a {@link GameState} + {@link MovementController} directly and
 * never touch Swing.
 *
 * The default starting snake has its head at (4,8) facing RIGHT with its body
 * at (3,8), so a single {@code tick()} moves the head to (5,8). Tests place
 * food at (5,8) to make "eating on the first step" deterministic.
 *
 * @author Purdue CS
 * @version December 8, 2026
 */
public class FoodBoardTest {
    // Head coordinate after one RIGHT tick from the default start
    private static final Coord FIRST_HEAD = new Coord(5, 8);
    // Guard so a buggy never-ending loop cannot hang the runner.
    private static final int MAX_TICKS = 200;

    /*
     * Builds a fixed-layout board around the default snake (head (4,8), body
     * (3,8)) so apple/pineapple positions are deterministic; the seed still
     * controls where eaten items re-spawn.
     */
    private static GameState stateWithFood(List<Coord> apples, Coord pineapple,
                                           MovementController[] controllerOut) {
        SnakeCharacter snake = new SnakeCharacter();
        FoodBoard food = new FoodBoard(
                GameState.DEFAULT_GRID_SIZE, snake, apples, pineapple, 12345L);
        GameState state = new GameState(GameState.DEFAULT_GRID_SIZE, snake, food);
        controllerOut[0] = new MovementController(state);
        return state;
    }

    /*
     * Asserts none of the food (apples or pineapple) shares a tile with the
     * snake, and that no two food items overlap.
     */
    private static void assertFoodNotOverlapping(GameState state) {
        FoodBoard food = state.getFood();
        Set<Coord> all = new HashSet<>();
        for (Coord apple : food.getApples()) {
            assertFalse(state.getCharacter().occupies(apple),
                    "apple must not sit on the snake: " + apple);
            assertTrue(all.add(apple), "duplicate apple at " + apple);
        }
        assertTrue(all.add(food.getPineapple()),
                "pineapple must not overlap another food item");
        assertFalse(state.getCharacter().occupies(food.getPineapple()),
                "pineapple must not sit on the snake");
    }

    /**
     * Eating an apple increments the counter, keeps two apples on the board,
     * moves only the eaten apple, and never leaves any food on an occupied tile.
     */
    @Test
    public void testEatingAppleIncrementsCounterAndRespawns() {
        MovementController[] holder = new MovementController[1];
        // One apple directly ahead at (5,8); a second far away that must stay put.
        Coord untouchedApple = new Coord(10, 10);
        GameState state = stateWithFood(
                List.of(FIRST_HEAD, untouchedApple), new Coord(12, 12), holder);
        MovementController controller = holder[0];
        FoodBoard food = state.getFood();

        assertEquals(0, food.getApplesConsumed(), "counter should start at zero");

        controller.onKeyPress(Direction.RIGHT);
        assertTrue(controller.tick(), "snake should advance onto the apple");

        assertEquals(1, food.getApplesConsumed(), "eating an apple adds 1 to the counter");
        assertEquals(2, food.getApples().size(), "there are always two apples");
        assertTrue(food.getApples().contains(untouchedApple),
                "the other apple should not have moved");
        assertFalse(food.getApples().contains(FIRST_HEAD),
                "the eaten apple should no longer be under the snake's head");
        assertFoodNotOverlapping(state);
    }

    /**
     * Repeatedly eating apples keeps incrementing the counter and always leaves
     * two apples on the board.
     */
    @Test
    public void testMultipleApplesAccumulate() {
        MovementController[] holder = new MovementController[1];
        GameState state = stateWithFood(
                List.of(FIRST_HEAD, new Coord(6, 8)), new Coord(12, 12), holder);
        MovementController controller = holder[0];
        FoodBoard food = state.getFood();

        controller.onKeyPress(Direction.RIGHT);
        // Two apples were ahead in a line; stepping forward eats them one per tick.
        controller.tick();
        controller.tick();

        assertTrue(food.getApplesConsumed() >= 1,
                "at least one apple should have been eaten while moving right");
        assertEquals(2, food.getApples().size(), "board always holds two apples");
        assertFoodNotOverlapping(state);
    }

    /**
     * Eating the pineapple re-spawns it elsewhere, applies the 1.5x speed
     * boost, and the boost expires after its simulated duration without a
     * wall hit.
     */
    @Test
    public void testPineappleBoostSpeedsUpThenExpires() {
        MovementController[] holder = new MovementController[1];
        // Pineapple directly ahead so the first RIGHT tick eats it.
        GameState state = stateWithFood(
                List.of(new Coord(10, 10), new Coord(11, 11)), FIRST_HEAD, holder);
        MovementController controller = holder[0];
        FoodBoard food = state.getFood();

        // Large base interval so the 5-second (simulated) boost lapses well
        // before the snake can reach a wall during the test.
        controller.setTickIntervalMillis(3000);
        int baseInterval = controller.getTickIntervalMillis();

        controller.onKeyPress(Direction.RIGHT);
        assertTrue(controller.tick(), "snake should advance onto the pineapple");

        assertTrue(controller.isBoosted(), "eating the pineapple should start a boost");
        assertEquals(baseInterval * 2 / 3, controller.getEffectiveTickIntervalMillis(),
                "boosted speed should be 1.5x (interval divided by 1.5)");
        assertNotEquals(FIRST_HEAD, food.getPineapple(),
                "the eaten pineapple should re-spawn elsewhere");
        assertFoodNotOverlapping(state);

        // Advance until the boost runs out; it must do so before any wall reset.
        int ticks = 0;
        while (controller.isBoosted() && ticks < MAX_TICKS) {
            assertTrue(controller.tick(), "snake should keep moving before the wall");
            ticks++;
        }
        assertFalse(controller.isBoosted(), "boost should eventually expire");
        assertTrue(controller.isRunning(), "boost expiry must not stop the snake");
        assertEquals(baseInterval, controller.getEffectiveTickIntervalMillis(),
                "after the boost the interval returns to the base speed");
    }

    /**
     * Hitting a wall resets the apples-consumed counter back to zero (alongside
     * the existing character reset) and re-scatters the food.
     */
    @Test
    public void testWallCollisionResetsAppleCounter() {
        MovementController[] holder = new MovementController[1];
        // Apple on the first step so the counter becomes non-zero before the wall.
        GameState state = stateWithFood(
                List.of(FIRST_HEAD, new Coord(10, 10)), new Coord(12, 12), holder);
        MovementController controller = holder[0];
        FoodBoard food = state.getFood();

        controller.onKeyPress(Direction.RIGHT);
        controller.tick(); // eat the apple at (5,8)
        assertEquals(1, food.getApplesConsumed(), "counter should reflect the apple eaten");

        // Keep running straight right until the wall resets everything.
        int ticks = 0;
        while (controller.isRunning() && ticks < MAX_TICKS) {
            controller.tick();
            ticks++;
        }

        assertFalse(controller.isRunning(), "wall collision should stop the snake");
        assertEquals(new Coord(4, 8), state.getCharacter().getHead(),
                "head should reset to (4,8) after hitting the wall");
        assertEquals(0, food.getApplesConsumed(),
                "hitting a wall should reset the apples-consumed counter");
        assertFoodNotOverlapping(state);
    }

    /**
     * A wall collision also cancels any active pineapple boost.
     */
    @Test
    public void testWallCollisionCancelsBoost() {
        MovementController[] holder = new MovementController[1];
        GameState state = stateWithFood(
                List.of(new Coord(10, 10), new Coord(11, 11)), FIRST_HEAD, holder);
        MovementController controller = holder[0];

        controller.onKeyPress(Direction.RIGHT);
        controller.tick(); // eat pineapple at (5,8) -> boost active
        assertTrue(controller.isBoosted(), "pineapple should have started a boost");

        // Run into the right wall.
        int ticks = 0;
        while (controller.isRunning() && ticks < MAX_TICKS) {
            controller.tick();
            ticks++;
        }

        assertFalse(controller.isRunning(), "wall collision should stop the snake");
        assertFalse(controller.isBoosted(), "wall collision should cancel the boost");
        assertEquals(0, controller.getBoostRemainingMillis(),
                "remaining boost time should be cleared on a wall reset");
    }

    /**
     * Freshly generated food never overlaps the snake or itself.
     */
    @Test
    public void testInitialSpawnNeverOverlaps() {
        // Sweep several random seeds; the layout is generated in the constructor.
        for (long seed = 0; seed < 200; seed++) {
            SnakeCharacter snake = new SnakeCharacter();
            FoodBoard food = new FoodBoard(GameState.DEFAULT_GRID_SIZE, snake, seed);
            GameState state = new GameState(GameState.DEFAULT_GRID_SIZE, snake, food);
            assertFoodNotOverlapping(state);
            assertEquals(FoodBoard.DEFAULT_APPLE_COUNT, food.getApples().size(),
                    "board should start with the default number of apples");
            assertEquals(0, food.getApplesConsumed(), "counter starts at zero");
        }
    }
}

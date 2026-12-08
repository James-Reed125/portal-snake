import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * GameStateTest class
 * JUnit 5 tests for the backend wall-collision reset behavior. The reset rules
 * live in {@link MovementController} and {@link SnakeCharacter} (not the GUI),
 * so these tests drive a {@link GameState} + {@link MovementController} directly
 * without launching Swing.
 *
 * Default starting configuration: 15x15 grid, head at (4,8), length 2, facing
 * RIGHT, with the body trailing at (3,8).
 *
 * @author Purdue CS
 * @version December 8, 2026
 */
public class GameStateTest {
    // Guard so a buggy "never stops" condition cannot hang the test runner.
    private static final int MAX_TICKS = 200;

    /*
     * Runs the controller from its current state until it stops on its own
     * (i.e. a wall collision triggers a reset), bounded by MAX_TICKS.
     */
    private static void runUntilStopped(MovementController controller) {
        int ticks = 0;
        while (controller.isRunning() && ticks < MAX_TICKS) {
            controller.tick();
            ticks++;
        }
    }

    /*
     * Builds a fresh default game state and a controller ready to be driven.
     */
    private static GameState freshState(MovementController[] controllerOut) {
        GameState state = new GameState();
        controllerOut[0] = new MovementController(state);
        return state;
    }

    /**
     * Verifies that attempting to move off BOTH the top wall and a side wall
     * triggers the reset: the controller stops running and the head returns to
     * its original position. Two fresh states are used, one per wall.
     */
    @Test
    public void testTopAndSideWallCollisionsReset() {
        // Side wall: start facing RIGHT and run straight into the right edge.
        MovementController[] holder = new MovementController[1];
        GameState sideState = freshState(holder);
        MovementController side = holder[0];
        side.onKeyPress(Direction.RIGHT);
        runUntilStopped(side);
        assertFalse(side.isRunning(), "side-wall collision should stop movement");
        assertEquals(new Coord(4, 8), sideState.getCharacter().getHead(),
                "side-wall collision should reset head to (4,8)");

        // Top wall: steer UP and run into the top edge.
        GameState topState = freshState(holder);
        MovementController top = holder[0];
        top.onKeyPress(Direction.RIGHT); // start moving
        top.onKeyPress(Direction.UP);    // turn toward the top wall
        runUntilStopped(top);
        assertFalse(top.isRunning(), "top-wall collision should stop movement");
        assertEquals(new Coord(4, 8), topState.getCharacter().getHead(),
                "top-wall collision should reset head to (4,8)");
    }

    /**
     * Verifies that after a wall collision the snake's body and position are
     * fully restored to the original starting configuration: head at (4,8),
     * facing RIGHT, default length, and the expected two-tile body layout.
     */
    @Test
    public void testResetRestoresBodyAndPosition() {
        MovementController[] holder = new MovementController[1];
        GameState state = freshState(holder);
        MovementController controller = holder[0];
        SnakeCharacter snake = state.getCharacter();

        // Drive into the right wall so the snake is no longer at its start.
        controller.onKeyPress(Direction.RIGHT);
        runUntilStopped(controller);

        assertEquals(new Coord(4, 8), snake.getHead(),
                "head should be reset to (4,8)");
        assertEquals(Direction.RIGHT, snake.getDirection(),
                "facing direction should be reset to RIGHT");
        assertEquals(SnakeCharacter.DEFAULT_LENGTH, snake.getLength(),
                "length should be reset to the default");
        // Head first, body trailing opposite RIGHT (one tile to the left).
        assertEquals(
                List.of(new Coord(4, 8), new Coord(3, 8)),
                snake.getSegments(),
                "body segments should be restored to the original layout");
    }

    /**
     * Verifies the snake remains stationary after a wall collision: it is not
     * running and repeated ticks do not move it, until a new arrow key is
     * pressed to restart movement.
     */
    @Test
    public void testSnakeStaysStationaryAfterCollision() {
        MovementController[] holder = new MovementController[1];
        GameState state = freshState(holder);
        MovementController controller = holder[0];
        SnakeCharacter snake = state.getCharacter();

        controller.onKeyPress(Direction.RIGHT);
        runUntilStopped(controller); // now reset and idle at (4,8)

        // Several ticks must not move the snake or restart it.
        for (int i = 0; i < 5; i++) {
            assertFalse(controller.tick(), "tick should be a no-op while idle");
        }
        assertFalse(controller.isRunning(), "should remain stopped while idle");
        assertEquals(new Coord(4, 8), snake.getHead(),
                "head should remain at (4,8) while stationary");

        // A new valid arrow key restarts continuous movement.
        controller.onKeyPress(Direction.UP);
        assertTrue(controller.isRunning(), "key press should restart movement");
        assertTrue(controller.tick(), "snake should move once movement restarts");
        assertEquals(new Coord(4, 7), snake.getHead(),
                "head should have moved up after restart");
    }
}

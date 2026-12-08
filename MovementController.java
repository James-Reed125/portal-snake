/**
 * MovementController class
 * Pure backend engine that applies the movement rules to a {@link GameState}.
 * It decides WHEN and WHETHER the character moves; the GUI only forwards key
 * events and calls {@link #tick()} on a timer, so all logic stays testable
 * without Swing.
 *
 * Rules implemented here:
 *  - The character is idle until the first arrow-key press, then keeps moving
 *    one tile per tick (continuous) until stopped (see {@link #stop()}).
 *  - The character can only turn left or right, never a 180-degree reversal
 *    (delegated to {@link SnakeCharacter#turn(Direction)}).
 *  - The character cannot leave the grid: if a step would move its head outside
 *    the board, the character is reset to its original size, position, and
 *    facing direction, and movement stops so it stays idle until the next
 *    arrow-key press. (This is a stand-in for a future death screen.)
 *  - Speed is adjustable via the tick interval so callers can tune how many
 *    milliseconds elapse between automatic steps.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public class MovementController {
    // Default milliseconds between automatic steps (lower = faster)
    public static final int DEFAULT_TICK_INTERVAL_MILLIS = 200;
    // Minimum allowed interval to guard against a runaway timer
    public static final int MIN_TICK_INTERVAL_MILLIS = 16;

    // The backend state being driven
    private final GameState state;
    // True once the first key press has started continuous movement
    private boolean running;
    // Milliseconds between automatic steps (adjustable speed)
    private int tickIntervalMillis;

    /**
     * Creates a controller for the given state, initially idle.
     *
     * @param state the game state whose character will be driven
     * @throws NullPointerException if state is null
     */
    public MovementController(GameState state) {
        if (state == null) {
            throw new NullPointerException("state must not be null");
        }
        this.state = state;
        this.running = false;
        this.tickIntervalMillis = DEFAULT_TICK_INTERVAL_MILLIS;
    }

    /** @return the game state this controller drives */
    public GameState getState() {
        return state;
    }

    /** @return true when the character is moving continuously */
    public boolean isRunning() {
        return running;
    }

    /** @return the current number of milliseconds between steps */
    public int getTickIntervalMillis() {
        return tickIntervalMillis;
    }

    /**
     * Adjusts the movement speed. Invalid values are clamped to the minimum
     * interval so the timer never runs too fast to observe.
     *
     * @param millis desired milliseconds between steps
     */
    public void setTickIntervalMillis(int millis) {
        this.tickIntervalMillis = Math.max(MIN_TICK_INTERVAL_MILLIS, millis);
    }

    /**
     * Handles an arrow-key press. The press is applied as a turn (left/right
     * only; 180-degree reversals are ignored) and, on the very first press,
     * starts continuous movement. Turning into a wall is allowed; the block is
     * applied on the next {@link #tick()}.
     *
     * @param requested the direction the player pressed
     * @return true if the direction changed and/or movement was started
     */
    public boolean onKeyPress(Direction requested) {
        SnakeCharacter character = state.getCharacter();
        // First press always starts the game, even if the turn is illegal.
        if (!running) {
            running = true;
        }
        // Ignore 180-degree reversals; accept left/right and same-direction.
        return character.turn(requested);
    }

    /**
     * Advances the simulation by exactly one step if the character is running.
     * This is what the GUI timer calls at a fixed rate to produce continuous,
     * tile-by-tile movement.
     *
     * Wall collision: when the next step would move the head outside the grid,
     * the character is reset to its original size, position, and facing
     * direction and movement is stopped, so it remains idle until the next
     * arrow-key press. The reset is performed regardless of which wall was hit.
     *
     * @return true if the character actually moved on this tick (false when
     *         idle or when this tick triggered a wall-collision reset)
     */
    public boolean tick() {
        if (!running) {
            return false;
        }
        SnakeCharacter character = state.getCharacter();
        // Wall collision: put the character back to its start and stop moving.
        if (!state.isWithinBounds(character.peekNextHead())) {
            character.reset();
            running = false;
            return false;
        }
        character.advance();
        return true;
    }

    /**
     * Stops continuous movement. The character holds its current position and
     * facing direction until the next key press restarts it.
     */
    public void stop() {
        running = false;
    }
}

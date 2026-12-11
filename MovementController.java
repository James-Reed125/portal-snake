import java.util.Random;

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
 *    facing direction, the apples-consumed counter is reset, and movement stops
 *    so it stays idle until the next arrow-key press. (This is a stand-in for a
 *    future death screen.)
 *  - The character cannot run into its own body: if a step would move its head
 *    onto a tile occupied by a body segment, the same full reset described above
 *    is applied. The single exception is the tile currently held by the tail,
 *    because the tail slides off that tile during the same advance (see
 *    {@link SnakeCharacter#collidesWithBody(Coord)}).
 *  - Stepping onto an apple is consumed by the {@link FoodBoard} (counter + 1,
 *    apple re-spawns) and grows the character by one tile at its back (see
 *    {@link SnakeCharacter#grow()}); stepping onto the pineapple re-spawns it and
 *    doubles the snake's speed for {@value #BOOST_DURATION_MILLIS} ms.
 *  - Speed is adjustable via the tick interval; while a pineapple boost is
 *    active the effective interval is halved so the snake moves twice as fast.
 *    The boost is measured in simulated time (the interval charged per tick),
 *    which keeps it deterministic and unit-testable without a real clock.
 *
 * @author Purdue CS
 * @version December 8, 2026
 */
public class MovementController {
    // Default milliseconds between automatic steps (lower = faster)
    public static final int DEFAULT_TICK_INTERVAL_MILLIS = 200;
    // Minimum allowed interval to guard against a runaway timer
    public static final int MIN_TICK_INTERVAL_MILLIS = 16;
    // How long (in milliseconds) a pineapple speed boost lasts
    public static final int BOOST_DURATION_MILLIS = 5000;

    // The backend state being driven
    private final GameState state;
    // True once the first key press has started continuous movement
    private boolean running;
    // Milliseconds between automatic steps at normal speed (adjustable)
    private int tickIntervalMillis;
    // Remaining boost time in ms; 0 (or less) means no active boost
    private int boostRemainingMillis;
    // Milliseconds between monster steps (adjustable; independent of the snake)
    private int monsterTickIntervalMillis;
    // Accumulated simulated time charged toward the monster's next step
    private int monsterElapsedMillis;
    // Source of randomness for choosing the monster's respawn tile
    private final Random monsterRandom;
    // Milliseconds between dynamic (chasing) monster steps (independent of the
    // snake and the patrolling monster's cadence)
    private int dynamicTickIntervalMillis;
    // Accumulated simulated time charged toward the dynamic monster's next step
    private int dynamicElapsedMillis;
    // Source of randomness for choosing the dynamic monster's respawn tile
    private final Random dynamicMonsterRandom;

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
        this.monsterTickIntervalMillis = Monster.DEFAULT_MONSTER_TICK_MILLIS;
        this.monsterElapsedMillis = 0;
        this.monsterRandom = new Random();
        this.dynamicTickIntervalMillis = DynamicMonster.DEFAULT_DYNAMIC_TICK_MILLIS;
        this.dynamicElapsedMillis = 0;
        this.dynamicMonsterRandom = new Random();
    }

    /** @return the game state this controller drives */
    public GameState getState() {
        return state;
    }

    /** @return true when the character is moving continuously */
    public boolean isRunning() {
        return running;
    }

    /** @return the base number of milliseconds between steps (ignoring boost) */
    public int getTickIntervalMillis() {
        return tickIntervalMillis;
    }

    /**
     * Returns the number of milliseconds the GUI should actually wait between
     * steps right now. This is the base interval halved while a pineapple boost
     * is active (so the snake visibly moves twice as fast), clamped to the
     * minimum interval.
     *
     * @return the effective, boost-aware step interval in milliseconds
     */
    public int getEffectiveTickIntervalMillis() {
        int interval = isBoosted() ? tickIntervalMillis / 2 : tickIntervalMillis;
        return Math.max(MIN_TICK_INTERVAL_MILLIS, interval);
    }

    /** @return true while a pineapple speed boost is currently active */
    public boolean isBoosted() {
        return boostRemainingMillis > 0;
    }

    /** @return the remaining boost time in milliseconds (0 when not boosted) */
    public int getBoostRemainingMillis() {
        return Math.max(0, boostRemainingMillis);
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

    /** @return the base number of milliseconds between monster steps */
    public int getMonsterTickIntervalMillis() {
        return monsterTickIntervalMillis;
    }

    /**
     * Adjusts the monster's speed. The monster's cadence is tracked in simulated
     * time independently of the snake, so changing the snake's speed or triggering
     * a pineapple boost never alters how fast the monster patrols.
     *
     * @param millis desired milliseconds between monster steps
     */
    public void setMonsterTickIntervalMillis(int millis) {
        this.monsterTickIntervalMillis = Math.max(MIN_TICK_INTERVAL_MILLIS, millis);
    }

    /** @return the base number of milliseconds between dynamic monster steps */
    public int getDynamicTickIntervalMillis() {
        return dynamicTickIntervalMillis;
    }

    /**
     * Adjusts the chasing (dynamic) monster's speed. Its cadence is tracked in
     * simulated time independently of the snake and the patrolling monster, so
     * neither the snake's speed nor a pineapple boost alters how fast it chases.
     *
     * @param millis desired milliseconds between dynamic monster steps
     */
    public void setDynamicTickIntervalMillis(int millis) {
        this.dynamicTickIntervalMillis = Math.max(MIN_TICK_INTERVAL_MILLIS, millis);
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
     * direction, the apples-consumed counter and food layout are reset, any
     * active boost is cancelled, and movement is stopped, so the character
     * remains idle until the next arrow-key press. The reset is performed
     * regardless of which wall was hit.
     *
     * Self collision: when the next step would move the head onto one of the
     * character's own body tiles, the exact same full reset is applied. Stepping
     * onto the tile currently held by the tail is allowed, since the tail vacates
     * it during the advance.
     *
     * Food: after a successful advance, an apple under the new head is eaten
     * (counter + 1, the apple re-spawns elsewhere, and the character grows by one
     * tile at its back), and a pineapple under the new head starts a
     * {@value #BOOST_DURATION_MILLIS} ms double-speed boost and re-spawns the
     * pineapple elsewhere.
     *
     * Monster: when a {@link Monster} is present, it first patrols its fixed
     * square route according to its own independent speed (its step cadence is
     * unaffected by the snake's speed or a pineapple boost). If the monster then
     * touches any tile of the snake, the same full reset as a wall/self collision
     * is applied, after which the monster selects a new random valid spawn tile.
     *
     * @return true if the character actually moved on this tick (false when
     *         idle or when this tick triggered a wall-, self-, or monster-collision
     *         reset)
     */
    public boolean tick() {
        if (!running) {
            return false;
        }
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        // Wall collision: reset character, food counter, boost, and stop moving.
        if (!state.isWithinBounds(character.peekNextHead())) {
            triggerDeathReset();
            return false;
        }
        // Self collision: running into the body triggers the same full reset. The
        // tail tile is allowed because advance() vacates it on this same step.
        if (character.collidesWithBody(character.peekNextHead())) {
            triggerDeathReset();
            return false;
        }
        character.advance();
        // Resolve food under the snake's new head.
        Coord head = character.getHead();
        // Eating an apple grows the character by one tile at its back.
        if (food.eatApple(head)) {
            character.grow();
        }
        if (food.eatPineapple(head)) {
            boostRemainingMillis = BOOST_DURATION_MILLIS;
        }
        // Charge this step's elapsed (effective) time against any active boost.
        // The same real-time interval is charged to the monster's accumulator, so
        // the monster keeps a steady pace regardless of the snake's speed or boost.
        int elapsed = getEffectiveTickIntervalMillis();
        if (boostRemainingMillis > 0) {
            boostRemainingMillis -= elapsed;
        }
        // Update the optional patrolling monster and test for a lethal touch.
        Monster monster = state.getMonster();
        if (monster != null) {
            monsterElapsedMillis += elapsed;
            // The monster's square route is constant; it steps whenever enough
            // simulated time has passed. Subtracting (not zeroing) preserves the
            // remainder so long-term cadence stays accurate.
            while (monsterElapsedMillis >= monsterTickIntervalMillis) {
                monsterElapsedMillis -= monsterTickIntervalMillis;
                monster.advance();
            }
            // Touching any part of the snake (head or body) is lethal: the same
            // full reset as a wall/self collision, plus a fresh monster spawn.
            if (character.occupies(monster.getPosition())) {
                triggerDeathReset();
                return false;
            }
        }
        // Update the optional chasing (dynamic) monster and test for a lethal
        // touch. Its cadence is tracked in simulated time independently of the
        // snake, the boost, and the patrolling monster.
        DynamicMonster dynamic = state.getDynamicMonster();
        if (dynamic != null) {
            dynamicElapsedMillis += elapsed;
            // On every step the target is recomputed from the snake's CURRENT
            // head and facing direction (three tiles ahead, clamped in-bounds).
            // Subtracting (not zeroing) preserves the remainder so the long-term
            // chase pace stays accurate.
            while (dynamicElapsedMillis >= dynamicTickIntervalMillis) {
                dynamicElapsedMillis -= dynamicTickIntervalMillis;
                dynamic.advance(character.getHead(), character.getDirection());
            }
            // Touching any point of the snake is lethal: the same full reset,
            // after which the dynamic monster selects a new random spawn tile.
            if (character.occupies(dynamic.getPosition())) {
                triggerDeathReset();
                return false;
            }
        }
        return true;
    }

    /**
     * Stops continuous movement. The character holds its current position and
     * facing direction until the next key press restarts it. Any active boost
     * is left to run down naturally on subsequent ticks.
     */
    public void stop() {
        running = false;
    }

    /*
     * Shared handling for a fatal collision (wall, self, or monster): restores
     * the character to its starting configuration, clears the apples-consumed
     * counter and food layout, cancels any active speed boost, and stops
     * continuous movement so the game idles until the next arrow-key press.
     * When a monster is in play it also selects a new random valid spawn tile
     * along its fixed patrol route and resets its step accumulator.
     */
    private void triggerDeathReset() {
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        character.reset();
        food.reset();
        boostRemainingMillis = 0;
        running = false;
        Monster monster = state.getMonster();
        if (monster != null) {
            // Respawn measured from the just-reset snake and freshly scattered
            // food so the new tile honors all spawn restrictions.
            monster.respawn(character, food, monsterRandom);
            monsterElapsedMillis = 0;
        }
        DynamicMonster dynamic = state.getDynamicMonster();
        if (dynamic != null) {
            // Respawn after the patrolling monster so the chosen tile also avoids
            // the other monster's new position, plus the just-reset snake and food.
            dynamic.respawn(character, food, monster, dynamicMonsterRandom);
            dynamicElapsedMillis = 0;
        }
    }
}

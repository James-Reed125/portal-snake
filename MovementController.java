import java.util.HashSet;
import java.util.Random;
import java.util.Set;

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
 *    boosts the snake's speed 1.5&times; for {@value #BOOST_DURATION_MILLIS} ms.
 *  - Speed is adjustable via the tick interval; while a pineapple boost is
 *    active the effective interval is divided by 1.5 so the snake moves 50%
 *    faster.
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
    // Current level (1-based). Starts at 1; a completed apple goal advances it via
    // levelUp() while the snake is alive. The 1-based number maps directly onto the
    // LevelConfig accessors, so tuning difficulty never touches this class.
    private int currentLevel = 1;
    // True once the snake has eaten this level's apple goal. The actual transition
    // is deferred to the end of a fully survived tick so a lethal collision on the
    // very same step can never trigger a level-up.
    private boolean pendingLevelUp;
    // True once the snake has met the FINAL level's apple goal. Like pendingLevelUp
    // the actual win is deferred to the end of a fully survived tick so a lethal
    // collision on the same step can never be mistaken for a victory.
    private boolean pendingWin;
    // High-level outcome of the current run. PLAYING while the game is live; WON
    // once the final-level apple goal is met; LOST whenever the snake dies. This is
    // pure backend state so win/lose conditions stay independent of the GUI.
    private Status status = Status.PLAYING;
    // A one-shot signal holding the terminal event (WON or LOST) that just happened,
    // or null when there is nothing new to report. The GUI consumes it exactly once
    // via consumeEndEvent(); crucially it is NOT cleared by onKeyPress, so a stray
    // key press between the fatal tick and the GUI's poll can never swallow the end.
    private Status pendingEndEvent;
    // Apples eaten across the WHOLE run (every level), preserved through the
    // per-level counter resets so the win/lose screens can report a run total.
    private int totalApples;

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
     * steps right now. This is the base interval divided by 1.5 while a
     * pineapple boost is active (so the snake visibly moves 50% faster),
     * clamped to the minimum interval.
     *
     * @return the effective, boost-aware step interval in milliseconds
     */
    public int getEffectiveTickIntervalMillis() {
        int interval = isBoosted() ? tickIntervalMillis * 2 / 3 : tickIntervalMillis;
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
        // NOTE: onKeyPress deliberately does NOT inspect {@link #status}. After a
        // fatal collision the controller stays resumable (a fresh key press restarts
        // movement) because that is the documented backend contract the existing
        // JUnit tests rely on. The GUI freezes the run instead: on the one-shot end
        // event it stops the tick timer and swaps to the win/lose card, so no
        // further ticks or key handling reach the board.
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
     * {@value #BOOST_DURATION_MILLIS} ms 1.5&times; speed boost and re-spawns
     * the pineapple elsewhere.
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
        // Portal teleportation: if the head landed on a portal, move it to a
        // randomly chosen other portal. Only the head triggers teleportation;
        // body segments passing over portals have no effect. The body follows
        // the head one tile per tick via the standard advance() mechanism on
        // subsequent ticks, so it "emerges" from the exit portal gradually.
        // The exit portal cannot re-trigger because the head moves away from
        // it on the very next advance (the check runs on the NEW head position
        // after advance, not the position the head was teleported to).
        PortalManager portals = state.getPortals();
        if (portals != null && portals.isSpawned()) {
            int entryIdx = portals.getPortalIndex(character.getHead());
            if (entryIdx >= 0) {
                int exitIdx = portals.randomOtherPortal(entryIdx);
                character.setSegment(0, portals.getPortal(exitIdx));
                portals.markEntryPortal(entryIdx);
            }
            // Once the snake's body has fully left the entry portal tile,
            // relocate that portal to a new valid position. The exit portal
            // remains where it is.
            if (portals.hasPendingRespawn()
                    && !portals.isEntryPortalOccupied(character.getSegments())) {
                Set<Coord> blocked = buildPortalBlockedSet();
                portals.respawnEntryPortal(state.getGridSize(), blocked);
            }
        }
        // Keep the food board's portal-avoidance set in sync with the (possibly
        // just relocated) portals so re-spawned food never lands on a portal.
        syncPortalTiles();
        // Resolve food under the snake's new head.
        Coord head = character.getHead();
        // Eating an apple grows the character by one tile at its back and, when it
        // reaches the level's goal, flags a deferred level-up (applied only if this
        // tick survives every collision check below).
        if (food.eatApple(head)) {
            character.grow();
            // Tally the apple toward the whole-run total (kept across per-level
            // resets) so the win/lose screens can report apples collected.
            totalApples++;
            if (food.getApplesConsumed() >= LevelConfig.applesGoal(currentLevel)) {
                if (isFinalLevel()) {
                    // On the final level the apple goal IS the win target, so flag
                    // a deferred win instead of a level transition.
                    pendingWin = true;
                }
                else {
                    pendingLevelUp = true;
                }
            }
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
        // This tick survived every collision. If the final-level apple goal was
        // just met, win now (instead of, or after, nothing else). Otherwise, if a
        // regular apple goal was met, advance the level. Both are deferred to this
        // point so a lethal collision on the same step can never trigger them.
        if (pendingWin) {
            triggerWin();
            return true;
        }
        if (pendingLevelUp) {
            levelUp();
        }
        return true;
    }

    /*
     * Declares the victory: the snake collected the final level's apple goal. The
     * run stops (movement halted, status set to WON) and a one-shot WON end event
     * is armed for the GUI to consume. The board and counters are left intact so
     * the win screen can read the run's apples total and level.
     */
    private void triggerWin() {
        pendingWin = false;
        pendingLevelUp = false;
        running = false;
        boostRemainingMillis = 0;
        status = Status.WON;
        pendingEndEvent = Status.WON;
    }

    /** @return the current 1-based level number */
    public int getCurrentLevel() {
        return currentLevel;
    }

    /** @return apples eaten so far on the current level (0 after a death reset) */
    public int getApplesThisLevel() {
        return state.getFood().getApplesConsumed();
    }

    /** @return apples required to leave the current level (Integer.MAX_VALUE on the
     *         final level, where play continues until a future win condition). */
    public int getApplesGoal() {
        return LevelConfig.applesGoal(currentLevel);
    }

    /** @return true when the snake is on the last level (no further advancement). */
    public boolean isFinalLevel() {
        return currentLevel >= LevelConfig.TOTAL_LEVELS;
    }

    /**
     * Test convenience: immediately advances to the next level, bypassing the
     * apple goal. It runs the same transition as a normal level-up (smaller grid,
     * re-spawned snake, regenerated food and monsters, faster cadence) and keeps
     * the game running so the elapsed clock is preserved. On the final level
     * there is no next level to move to, so skipping instead completes the run
     * and triggers the win (arming the same one-shot end event as collecting
     * the final level's apple goal).
     *
     * @return true if a level was skipped (or the final level completed),
     *         false if the run had already ended
     */
    public boolean skipToNextLevel() {
        if (isFinalLevel()) {
            triggerWin();
            return true;
        }
        levelUp();
        return true;
    }

    /*
     * Advances to the next level: rebuilds the board for the smaller grid,
     * re-spawns the snake at a grid-appropriate origin, regenerates the food and
     * both monsters for the new grid (using the per-level spawn distances and
     * patrol square), and re-tunes every movement cadence to the new level. The
     * apples-consumed counter restarts at zero because a fresh {@link FoodBoard}
     * is installed, so the HUD shows progress toward the next level's goal (the
     * run-total apple counter is deliberately preserved). Movement is PAUSED
     * (running=false) so the new level waits for the player's first arrow key
     * before the snake starts sliding again.
     */
    private void levelUp() {
        currentLevel++;
        pendingLevelUp = false;
        boolean chaserActive = hasChaser(currentLevel);
        int size = LevelConfig.gridSize(currentLevel);
        // Idle at the new level's spawn until the player presses an arrow key.
        running = false;

        // Re-target the shared state to the new grid before rebuilding anything.
        state.setGridSize(size);

        // Re-place the snake so its spawn (and future reset()) fit the new grid.
        SnakeCharacter character = state.getCharacter();
        Coord spawn = LevelConfig.snakeSpawn(currentLevel);
        character.setSpawn(spawn.getX(), spawn.getY(),
                LevelConfig.startingLength(currentLevel),
                SnakeCharacter.DEFAULT_DIRECTION);

        // Scatter a fresh board sized to the new grid, avoiding the re-spawned snake.
        FoodBoard food = new FoodBoard(size, character);
        state.setFood(food);

        // Rebuild the patrolling monster on this level's inset patrol square.
        int[] bounds = LevelConfig.monsterSquareBounds(currentLevel);
        Monster monster = Monster.spawnRandom(bounds[0], bounds[1], character, food,
                monsterRandom, LevelConfig.monsterSpawnDistance(currentLevel));
        state.setMonster(monster);

        // The chasing monster only hunts on levels 2 and 3; it is absent on
        // level 1. Rebuild it last so its tile also avoids the new patroller.
        if (chaserActive) {
            DynamicMonster dynamic = DynamicMonster.spawnRandom(size, character, food,
                    monster, dynamicMonsterRandom,
                    LevelConfig.dynamicSpawnDistance(currentLevel));
            state.setDynamicMonster(dynamic);
        }
        else {
            state.setDynamicMonster(null);
        }

        // Re-tune speeds for the new (harder) level and clear step accumulators and
        // any lingering boost so the next level starts on a clean cadence.
        tickIntervalMillis = LevelConfig.snakeTick(currentLevel);
        monsterTickIntervalMillis = LevelConfig.monsterTick(currentLevel);
        dynamicTickIntervalMillis = LevelConfig.dynamicTick(currentLevel);
        monsterElapsedMillis = 0;
        dynamicElapsedMillis = 0;
        boostRemainingMillis = 0;

        // Spawn fresh portals for the new grid.
        spawnPortals();
        syncPortalTiles();
    }

    /**
     * Stops continuous movement. The character holds its current position and
     * facing direction until the next key press restarts it. Any active boost
     * is left to run down naturally on subsequent ticks.
     */
    public void stop() {
        running = false;
    }

    /**
     * True when the chasing (dynamic) monster is in play on the given level:
     * it only hunts on levels 2 and 3, so level 1 runs without it.
     */
    private static boolean hasChaser(int level) {
        return level >= 2;
    }

    /**
     * Restarts the whole run from the very beginning: level 1 with the default
     * grid, the snake's original start, default speeds, and freshly spawned
     * monsters. This mirrors exactly how {@code Main} builds the initial game, so
     * "Play Again" always returns to level 1 with all default speeds and
     * locations. The run-total apple counter and any pending end event are
     * cleared and the status returns to PLAYING. The snake starts idle; it will
     * not move until the player's first valid arrow-key press.
     */
    public void restart() {
        currentLevel = 1;
        pendingLevelUp = false;
        pendingWin = false;
        status = Status.PLAYING;
        pendingEndEvent = null;
        totalApples = 0;
        running = false;

        // Restore the original 15x15 board and the snake's default (4,8) start,
        // exactly as Main builds the initial game.
        state.setGridSize(LevelConfig.FIRST_LEVEL_GRID_SIZE);
        SnakeCharacter character = state.getCharacter();
        character.setSpawn(SnakeCharacter.DEFAULT_HEAD_X, SnakeCharacter.DEFAULT_HEAD_Y,
                SnakeCharacter.DEFAULT_LENGTH, SnakeCharacter.DEFAULT_DIRECTION);

        FoodBoard food = new FoodBoard(state.getGridSize(), character);
        state.setFood(food);
        // Default (constructor-equivalent) patroller placement, mirroring Main's
        // initial 3-arg spawn. The chasing monster is absent on level 1 (it only
        // hunts on levels 2 and 3), so restart removes it from the board.
        Monster monster = Monster.spawnRandom(character, food, monsterRandom);
        state.setMonster(monster);
        state.setDynamicMonster(null);

        // Spawn fresh portals for the new run, after all monsters are placed
        // so the blocked set includes their tiles.
        spawnPortals();
        syncPortalTiles();

        // Level 1 speeds (from LevelConfig) and cleared step accumulators.
        tickIntervalMillis = LevelConfig.snakeTick(1);
        monsterTickIntervalMillis = LevelConfig.monsterTick(1);
        dynamicTickIntervalMillis = LevelConfig.dynamicTick(1);
        monsterElapsedMillis = 0;
        dynamicElapsedMillis = 0;
        boostRemainingMillis = 0;
    }

    /**
     * @return the current run outcome (PLAYING, WON, or LOST). Pure backend state
     *         so win/lose conditions stay independent of the GUI.
     */
    public Status getStatus() {
        return status;
    }

    /**
     * Returns and clears the one-shot terminal event that just happened, or null
     * when there is nothing new. The GUI calls this exactly once per end to
     * decide which end screen to show; it is intentionally NOT cleared by
     * {@link #onKeyPress} so a stray key press cannot swallow the event.
     *
     * @return the terminal {@link Status} (WON or LOST) if not yet consumed, else
     *         null
     */
    public Status consumeEndEvent() {
        Status event = pendingEndEvent;
        pendingEndEvent = null;
        return event;
    }

    /**
     * @return the total number of apples collected across the whole run (all
     *         levels), preserved through the per-level counter resets so the
     *         win/lose screens can report a run total
     */
    public int getTotalApples() {
        return totalApples;
    }

    /*
     * Shared handling for a fatal collision (wall, self, or monster): restores
     * the character to its starting configuration, clears the apples-consumed
     * counter and food layout, cancels any active speed boost, and stops
     * continuous movement. In addition it marks the run LOST and arms a one-shot
     * LOST end event so the GUI can pause gameplay, freeze the timer, and show
     * the lose screen. The run-total apple counter is deliberately preserved so
     * the screen can report how many apples were collected before the death.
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
        status = Status.LOST;
        pendingEndEvent = Status.LOST;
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
        // Spawn fresh portals after all entities are placed so the blocked set
        // includes monster tiles.
        spawnPortals();
        syncPortalTiles();
    }

    /*
     * Refreshes the food board's set of portal tiles so apples and the
     * pineapple never re-spawn on top of a portal. Mirrors the reverse
     * direction of buildPortalBlockedSet() (portals avoid food).
     */
    private void syncPortalTiles() {
        PortalManager portals = state.getPortals();
        if (portals != null && portals.isSpawned()) {
            state.getFood().setPortalTiles(new HashSet<>(portals.getPortals()));
        }
        else {
            state.getFood().setPortalTiles(null);
        }
    }

    /*
     * Spawns three new portals on the current grid, avoiding all snake segments,
     * food tiles, and monster positions. Does nothing if no PortalManager is
     * installed on the state.
     */
    private void spawnPortals() {
        PortalManager portals = state.getPortals();
        if (portals == null) {
            return;
        }
        portals.spawn(state.getGridSize(), buildPortalBlockedSet());
    }

    /*
     * Builds the set of tiles that must not receive a portal: all snake segments,
     * all apples, the pineapple, and the current positions of both monsters (if
     * present). Used by both full portal spawns and single-portal respawns.
     */
    private Set<Coord> buildPortalBlockedSet() {
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        Set<Coord> blocked = new HashSet<>(character.getSegments());
        blocked.addAll(food.getApples());
        blocked.add(food.getPineapple());
        Monster monster = state.getMonster();
        if (monster != null) {
            blocked.add(monster.getPosition());
        }
        DynamicMonster dynamic = state.getDynamicMonster();
        if (dynamic != null) {
            blocked.add(dynamic.getPosition());
        }
        return blocked;
    }
}

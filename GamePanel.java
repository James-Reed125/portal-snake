import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * GamePanel class
 * Frontend rendering and input surface. It extends JPanel and is responsible
 * ONLY for presentation concerns:
 *  - painting the square checkerboard grid and the player character from a
 *    {@link GameState}, and
 *  - translating keyboard arrow keys into {@link MovementController} calls,
 *    plus scheduling the controller's periodic {@code tick()}.
 *
 * None of the movement rules live here; they all live in the backend
 * ({@link MovementController}, {@link SnakeCharacter}, {@link GameState}),
 * keeping the GUI separate so the logic can be unit tested without rendering.
 *
 * Gameplay is gated behind {@link #startGame()}: until the player leaves the
 * title screen, the tick timer is stopped and the arrow keys are unbound, so
 * the snake, monsters, and the elapsed timer all stay frozen. The elapsed
 * clock accumulates only while the snake is moving (idling across level
 * transitions) and freezes for good when the run ends with a win or a loss,
 * at which point the owner is notified via {@link EndListener} so it can
 * show the end screen.
 *
 * @author Purdue CS
 * @version December 10, 2026
 */
class GamePanel extends JPanel {
    // The backend state to render
    private final GameState state;
    // The backend engine that owns all movement rules
    private final MovementController controller;
    // Swing timer used purely as a scheduler that drives controller.tick()
    private final Timer tickTimer;
    // Fast paint-only timer that drives the continuous sprite animation
    // (head bob, tongue flick, portal swirl) independent of game logic.
    private final Timer animTimer;
    // Monster facing is derived from the delta between consecutive tiles and
    // LATCHED, so a monster keeps facing the direction it last traveled while
    // it sits on a tile between moves (the backend exposes no facing
    // direction of its own). The latches reset at the start of each run.
    private Coord lastMonsterTile = null;
    private Coord lastDynamicTile = null;
    private Direction monsterFacing = Direction.RIGHT;
    private Direction dynamicFacing = Direction.UP;
    // True once the player has left the title screen (startGame() was called).
    // Until then the tick timer is stopped and the arrow keys are unbound, so
    // the snake, monsters, and elapsed clock all stay frozen behind the title.
    private boolean started = false;
    // Elapsed-time model for the current run. `accumulatedNanos` banks time from
    // completed movement segments; `segmentStartNanos` marks the in-progress
    // segment (0 while idle). Together they count only the time the snake is
    // actually moving, and they persist across level transitions (so the total
    // elapsed time for a whole run accumulates level by level). `frozen` locks
    // the clock in place the instant the run ends (win or lose) so the end screen
    // can read a stable total and the timer no longer advances.
    private long accumulatedNanos = 0L;
    private long segmentStartNanos = 0L;
    private boolean frozen = false;
    // Notified exactly once when the run ends, so the owner (Main) can swap to the
    // appropriate win/lose card with the final stats.
    private EndListener endListener;

    // Two slightly different shades of green for the checkerboard
    private static final Color LIGHT_GREEN = Color.decode("#4c9a45");
    private static final Color DARK_GREEN = Color.decode("#438a3d");

    // All sprite artwork (snake, food, monsters, portals) is drawn by the
    // shared Art class so the board matches the title legend and end screens.

    // HUD text colors for the apples-consumed counter.
    private static final Color TEXT_COLOR = Color.WHITE;
    private static final Color TEXT_SHADOW_COLOR = new Color(0, 0, 0, 160);

    /**
     * Creates a panel bound to the given backend state and movement controller.
     *
     * @param state      the game state to render
     * @param controller the backend movement engine driving the character
     */
    public GamePanel(GameState state, MovementController controller) {
        this.state = state;
        this.controller = controller;
        setFocusable(true);
        setBackground(DARK_GREEN);

        // Schedule one tick per controller interval and repaint. The interval is
        // re-read each tick so a pineapple speed boost (halved interval) takes
        // effect immediately without reconstructing the timer. The timer is
        // reached via the event's source to avoid referencing the field inside
        // its own initializer.
        tickTimer = new Timer(controller.getEffectiveTickIntervalMillis(), e -> {
            controller.tick();
            // If this tick ended the run (win or loss) the backend arms a one-shot
            // end event. Freeze the clock, stop the simulation, and hand the final
            // stats to the owner so it can show the win/lose screen.
            Status end = controller.consumeEndEvent();
            if (end != null) {
                onRunEnded(end);
                return;
            }
            ((Timer) e.getSource()).setDelay(controller.getEffectiveTickIntervalMillis());
            // Re-bank/continue the elapsed clock so it accumulates only while the
            // snake moves and survives level transitions intact.
            updateClockState();
            repaint();
        });
        // ~25 fps repaint for the time-based sprite animation. Purely visual;
        // it never calls controller.tick().
        animTimer = new Timer(40, e -> repaint());
        // NOTE: the tick timer is deliberately NOT started here and the arrow keys
        // are NOT yet bound. Gameplay (snake, monsters, and the elapsed clock) must
        // stay frozen until the player leaves the title screen via startGame().
    }

    /**
     * Leaves the title screen and begins gameplay: installs the arrow-key
     * bindings (once) and starts the simulation tick timer. The snake still
     * does not move until the first arrow-key press (the controller idles
     * until then); this only makes the board live and the clock capable of
     * running. It may be called again for a new run (e.g. Play Again), which
     * resets the accumulated clock and restarts the tick timer.
     */
    public void startGame() {
        if (!started) {
            started = true;
            installKeyBindings();
        }
        resetClock();
        lastMonsterTile = null;
        lastDynamicTile = null;
        monsterFacing = Direction.RIGHT;
        dynamicFacing = Direction.UP;
        // Sync the snake/monster cadences to the current level (e.g. Play
        // Again returns to level 1 speeds) before the first tick.
        controller.setTickIntervalMillis(LevelConfig.snakeTick(controller.getCurrentLevel()));
        controller.setMonsterTickIntervalMillis(LevelConfig.monsterTick(controller.getCurrentLevel()));
        controller.setDynamicTickIntervalMillis(LevelConfig.dynamicTick(controller.getCurrentLevel()));
        tickTimer.setDelay(controller.getEffectiveTickIntervalMillis());
        tickTimer.start();
        animTimer.start();
        // Pull focus onto the board so the arrows respond immediately, even
        // though focus was on the Start button a moment earlier.
        requestFocusInWindow();
    }

    /*
     * Binds the four arrow keys through the input/action maps (key bindings)
     * instead of a raw KeyListener. Bindings registered on
     * WHEN_IN_FOCUSED_WINDOW fire whenever this panel is showing in the focused
     * window, so the arrows work the instant Start reveals the board -- even
     * though keyboard focus was on the Start button moments earlier. They are
     * installed only at game start, so the title screen keeps ignoring the
     * arrow keys.
     */
    private void installKeyBindings() {
        InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();
        bindArrow(im, am, KeyEvent.VK_UP);
        bindArrow(im, am, KeyEvent.VK_DOWN);
        bindArrow(im, am, KeyEvent.VK_LEFT);
        bindArrow(im, am, KeyEvent.VK_RIGHT);

        // Testing convenience: pressing N instantly skips to the next level so the
        // smaller grids and faster cadence can be reached without collecting apples.
        // Mirrors the arrow bindings (window-focused, gated by 'started') so it works
        // the moment the board is shown and is ignored on the title screen.
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, 0, false), "skip-level");
        am.put("skip-level", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (started && !frozen) {
                    controller.skipToNextLevel();
                    // Skipping the final level completes the run, so the backend
                    // arms the win end event immediately; handle it right away
                    // rather than waiting for the next tick.
                    Status end = controller.consumeEndEvent();
                    if (end != null) {
                        onRunEnded(end);
                        return;
                    }
                    repaint();
                }
            }
        });
    }

    /*
     * Maps one arrow key code to the same handleKey path the old KeyListener
     * used, guarded by 'started' so stray events can never run the game before
     * the title screen is dismissed.
     */
    private void bindArrow(InputMap im, ActionMap am, int keyCode) {
        final int code = keyCode;
        String actionKey = "arrow-" + code;
        im.put(KeyStroke.getKeyStroke(code, 0, false), actionKey);
        am.put(actionKey, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (started && !frozen) {
                    handleKey(code);
                }
            }
        });
    }

    /** @return the backend controller so callers can adjust speed, etc. */
    public MovementController getController() {
        return controller;
    }

    /*
     * Maps a Swing key code to a backend Direction and forwards it to the
     * controller. Unknown keys are ignored.
     */
    private void handleKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_UP:
                controller.onKeyPress(Direction.UP);
                break;
            case KeyEvent.VK_DOWN:
                controller.onKeyPress(Direction.DOWN);
                break;
            case KeyEvent.VK_LEFT:
                controller.onKeyPress(Direction.LEFT);
                break;
            case KeyEvent.VK_RIGHT:
                controller.onKeyPress(Direction.RIGHT);
                break;
            default:
                // Ignore non-arrow keys.
                return;
        }
        // A key press may have started continuous movement; reflect the elapsed
        // clock and any immediate turn/heading change without waiting for a tick.
        updateClockState();
        repaint();
    }

    /**
     * Re-reads the controller's (boost-aware) speed and reschedules the timer
     * accordingly. Call this after changing the backend speed to make the GUI
     * match.
     */
    public void syncSpeed() {
        tickTimer.setDelay(controller.getEffectiveTickIntervalMillis());
    }

    /*
     * Keeps the elapsed clock aligned with the controller's running state. The
     * clock counts only while the snake is actually moving: when the snake
     * starts a new movement segment (e.g. the first arrow key after an idle gap
     * across a level transition) a fresh segment start is recorded; when it
     * becomes idle the in-progress segment is folded into the accumulated
     * total. Because the total persists while idle, elapsed time survives level
     * transitions, accumulating a true whole-run time. A frozen clock is left
     * untouched entirely.
     */
    private void updateClockState() {
        if (frozen) {
            return;
        }
        if (started && controller.isRunning()) {
            if (segmentStartNanos == 0L) {
                segmentStartNanos = System.nanoTime();
            }
        } else {
            if (segmentStartNanos != 0L) {
                accumulatedNanos += System.nanoTime() - segmentStartNanos;
                segmentStartNanos = 0L;
            }
        }
    }

    /*
     * Zeros the elapsed clock and unfreezes it, preparing it for a fresh run.
     * Called by startGame() at the start of every run (first start and Play
     * Again).
     */
    private void resetClock() {
        accumulatedNanos = 0L;
        segmentStartNanos = 0L;
        frozen = false;
    }

    /*
     * Locks the clock in place at the instant the run ends (win or loss): any
     * in-progress movement segment is banked into the total, then further
     * updates are ignored so the end screen can read a stable elapsed time.
     */
    private void freezeClock() {
        if (frozen) {
            return;
        }
        if (segmentStartNanos != 0L) {
            accumulatedNanos += System.nanoTime() - segmentStartNanos;
            segmentStartNanos = 0L;
        }
        frozen = true;
    }

    /*
     * Handles the backend's one-shot end-of-run signal (win or loss): stops the
     * simulation tick timer, freezes the clock, and hands the final stats to
     * the owner (if one was registered) so it can swap to the end screen.
     */
    private void onRunEnded(Status end) {
        tickTimer.stop();
        animTimer.stop();
        freezeClock();
        repaint();
        if (endListener != null) {
            endListener.ended(end, controller.getCurrentLevel(),
                    controller.getTotalApples(), elapsedMillis());
        }
    }

    /*
     * The total elapsed time of the current (possibly frozen) run, in whole
     * milliseconds, including any in-progress movement segment.
     */
    private long elapsedMillis() {
        long total = accumulatedNanos;
        if (!frozen && segmentStartNanos != 0L) {
            total += System.nanoTime() - segmentStartNanos;
        }
        return total / 1_000_000L;
    }

    /**
     * Called exactly once when the current run ends (win or loss), so the owner
     * (Main) can present the appropriate end screen with the run's final stats.
     */
    public interface EndListener {
        /**
         * @param status        whether the run ended in a win or a loss
         * @param level         the level reached at run end
         * @param apples        the total apples collected across the whole run
         * @param elapsedMillis the total elapsed run time in milliseconds
         */
        void ended(Status status, int level, int apples, long elapsedMillis);
    }

    /**
     * Registers the callback invoked when the run ends (win or loss).
     *
     * @param listener the end-of-run callback, or null to clear it
     */
    public void setOnEnd(EndListener listener) {
        this.endListener = listener;
    }

    /**
     * Paints the checkerboard grid and then the character on top of it.
     *
     * @param g the graphics context provided by Swing
     */
    @Override
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        int gridSize = state.getGridSize();
        // Keep the board square and fit it within the smaller panel dimension
        int cellSize = Math.max(1, Math.min(getWidth(), getHeight()) / gridSize);
        int boardPixels = cellSize * gridSize;
        // Center the square board inside the panel
        int originX = (getWidth() - boardPixels) / 2;
        int originY = (getHeight() - boardPixels) / 2;
        // Real-time clock that phases every animated sprite (bob, flick, swirl).
        long timeMs = System.currentTimeMillis();

        drawGrid(g2, originX, originY, cellSize);
        drawPortals(g2, originX, originY, cellSize, timeMs);
        drawFood(g2, originX, originY, cellSize);
        drawMonster(g2, originX, originY, cellSize, timeMs);
        drawDynamicMonster(g2, originX, originY, cellSize, timeMs);
        drawCharacter(g2, originX, originY, cellSize, timeMs);
        drawCounter(g2);
        drawClock(g2);
        drawSkipHint(g2);
    }

    /*
     * Derives the facing direction from the move between the previous tile and
     * the current one. Callers invoke this only when the tile actually changed
     * and latch the result, so a monster keeps facing the direction it last
     * traveled while it sits still between moves. A diagonal delta (for
     * example a respawn jump) resolves to its larger axis; the fallback covers
     * the degenerate zero-delta case.
     */
    private static Direction facingDelta(Coord prev, Coord cur, Direction fallback) {
        if (prev == null || prev.equals(cur)) {
            return fallback;
        }
        int dx = cur.getX() - prev.getX();
        int dy = cur.getY() - prev.getY();
        if (dx != 0 && Math.abs(dx) >= Math.abs(dy)) {
            return dx > 0 ? Direction.RIGHT : Direction.LEFT;
        }
        if (dy != 0) {
            return dy > 0 ? Direction.DOWN : Direction.UP;
        }
        return fallback;
    }

    /*
     * Draws a small testing reminder near the bottom-center of the board that the
     * N key skips to the next level. It is purely informational; the key binding
     * itself lives in installKeyBindings().
     */
    private void drawSkipHint(Graphics2D g2) {
        String text = "Press N to skip to the next level (testing)";
        Font font = getFont().deriveFont(Font.ITALIC, 16f);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int margin = 12;
        int x = (getWidth() - fm.stringWidth(text)) / 2;
        int y = getHeight() - margin;
        // Shadowed so it stays legible over any tile colour.
        g2.setColor(TEXT_SHADOW_COLOR);
        g2.drawString(text, x + 1, y + 1);
        g2.setColor(TEXT_COLOR);
        g2.drawString(text, x, y);
    }

    /*
     * Draws the three teleport portals as glowing teal vortex rings.
     */
    private void drawPortals(Graphics2D g2, int originX, int originY, int cellSize,
                             long timeMs) {
        PortalManager portals = state.getPortals();
        if (portals == null || !portals.isSpawned()) {
            return;
        }
        for (Coord c : portals.getPortals()) {
            int px = originX + c.getX() * cellSize;
            int py = originY + c.getY() * cellSize;
            Art.drawPortal(g2, px, py, cellSize, timeMs);
        }
    }

    /*
     * Draws the two-tone green checkerboard. The light/dark choice for each
     * tile is decided by the backend via GameState#isLightTile.
     */
    private void drawGrid(Graphics2D g2, int originX, int originY, int cellSize) {
        int gridSize = state.getGridSize();
        for (int row = 0; row < gridSize; row++) {
            for (int col = 0; col < gridSize; col++) {
                Coord c = new Coord(col, row);
                g2.setColor(state.isLightTile(c) ? LIGHT_GREEN : DARK_GREEN);
                g2.fillRect(originX + col * cellSize,
                        originY + row * cellSize, cellSize, cellSize);
            }
        }
    }

    /*
     * Draws the apples and the pineapple using the shared Art artwork. Each
     * sprite paints inside its tile with its own built-in margins, so the
     * checkerboard border stays visible behind it.
     */
    private void drawFood(Graphics2D g2, int originX, int originY, int cellSize) {
        FoodBoard food = state.getFood();
        for (Coord c : food.getApples()) {
            int px = originX + c.getX() * cellSize;
            int py = originY + c.getY() * cellSize;
            Art.drawApple(g2, px, py, cellSize);
        }

        Coord pine = food.getPineapple();
        int px = originX + pine.getX() * cellSize;
        int py = originY + pine.getY() * cellSize;
        Art.drawPineapple(g2, px, py, cellSize);
    }

    /*
     * Draws the patrolling monster (if present) as a blue horned blob. Its
     * facing is latched to the direction of its last tile-to-tile move, so the
     * face correctly points down the patrol loop across direction changes and
     * stays put on the frames where it is not moving.
     */
    private void drawMonster(Graphics2D g2, int originX, int originY, int cellSize,
                             long timeMs) {
        Monster monster = state.getMonster();
        if (monster == null) {
            return;
        }
        Coord c = monster.getPosition();
        if (lastMonsterTile == null || !lastMonsterTile.equals(c)) {
            monsterFacing = facingDelta(lastMonsterTile, c, monsterFacing);
            lastMonsterTile = c;
        }
        int px = originX + c.getX() * cellSize;
        int py = originY + c.getY() * cellSize;
        Art.drawPatrolMonster(g2, px, py, cellSize, monsterFacing, timeMs);
    }

    /*
     * Draws the chasing (dynamic) monster (if present) as an orange spiky star
     * that faces the tile it is chasing toward. Like the patrol monster, its
     * facing is latched from the last actual move.
     */
    private void drawDynamicMonster(Graphics2D g2, int originX, int originY, int cellSize,
                                    long timeMs) {
        DynamicMonster dynamic = state.getDynamicMonster();
        if (dynamic == null) {
            return;
        }
        Coord c = dynamic.getPosition();
        if (lastDynamicTile == null || !lastDynamicTile.equals(c)) {
            dynamicFacing = facingDelta(lastDynamicTile, c, dynamicFacing);
            lastDynamicTile = c;
        }
        int px = originX + c.getX() * cellSize;
        int py = originY + c.getY() * cellSize;
        Art.drawChaseMonster(g2, px, py, cellSize, dynamicFacing, timeMs);
    }

    /*
     * Draws the snake: matching purple body segments plus a rounded head whose
     * eyes and tongue face the current direction of travel. The tail is drawn
     * first and the head last so the head overlaps the segment behind it.
     */
    private void drawCharacter(Graphics2D g2, int originX, int originY, int cellSize,
                               long timeMs) {
        SnakeCharacter character = state.getCharacter();
        List<Coord> segments = character.getSegments();
        Direction facing = character.getDirection();
        for (int k = segments.size() - 1; k >= 0; k--) {
            Coord c = segments.get(k);
            int px = originX + c.getX() * cellSize;
            int py = originY + c.getY() * cellSize;
            if (k == 0) {
                Art.drawSnakeHead(g2, px, py, cellSize, facing, timeMs);
            } else {
                Art.drawSnakeBody(g2, px, py, cellSize, timeMs);
            }
        }
    }

    /*
     * Draws the level and per-level apple-progress chip in the top-left corner.
     * It is shown on every frame and reads the current level and the apples eaten
     * toward this level's goal from the backend, so it always matches the rules.
     * On the final level (whose goal is a sentinel) it just tallies apples without
     * a denominator, since play there continues until a future win condition. A
     * marker is appended while a pineapple speed boost is active.
     */
    private void drawCounter(Graphics2D g2) {
        int level = controller.getCurrentLevel();
        int apples = controller.getApplesThisLevel();
        int goal = controller.getApplesGoal();
        String progress = (goal == Integer.MAX_VALUE)
                ? "Apples: " + apples
                : "Apples: " + apples + " / " + goal;
        String text = "Level " + level + "    " + progress;
        if (controller.isBoosted()) {
            text = text + "   SPEED x1.5";
        }
        drawHudChip(g2, text, 10, 10);
    }

    /*
     * Draws the elapsed run timer in the top-right corner in MM:SS format. It
     * accumulates only the time the snake is actually moving, so it idles
     * across level transitions and freezes at its final value when the run
     * ends.
     */
    private void drawClock(Graphics2D g2) {
        String text = "Time " + formatElapsed();
        FontMetrics fm = g2.getFontMetrics(getFont().deriveFont(Font.BOLD, 20f));
        int margin = 10;
        int x = getWidth() - margin - fm.stringWidth(text);
        drawHudChip(g2, text, x, 10);
    }

    /*
     * Renders a HUD string (used by both the counter and the clock) in the same
     * bold style: a translucent rounded panel behind shadowed white text so it
     * stays readable over the tiles. The font is derived to a fixed size before
     * measuring, so the chip width matches the drawn text.
     */
    private void drawHudChip(Graphics2D g2, String text, int tx, int top) {
        Font font = getFont().deriveFont(Font.BOLD, 20f);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int ty = top + fm.getAscent();

        g2.setColor(TEXT_SHADOW_COLOR);
        g2.fillRoundRect(tx - 6, ty - fm.getAscent() - 4,
                fm.stringWidth(text) + 12, fm.getHeight() + 8, 8, 8);

        g2.setColor(TEXT_SHADOW_COLOR);
        g2.drawString(text, tx + 1, ty + 1);
        g2.setColor(TEXT_COLOR);
        g2.drawString(text, tx, ty);
    }

    /*
     * Formats the current run's elapsed time as MM:SS using the accumulated
     * (and possibly frozen) clock, so the HUD reads the true whole-run time.
     */
    private String formatElapsed() {
        long totalSeconds = elapsedMillis() / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format("%02d:%02d", minutes, seconds);
    }
}

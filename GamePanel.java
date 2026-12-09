import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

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
 * @author Purdue CS
 * @version December 7, 2026
 */
class GamePanel extends JPanel {
    // The backend state to render
    private final GameState state;
    // The backend engine that owns all movement rules
    private final MovementController controller;
    // Swing timer used purely as a scheduler that drives controller.tick()
    private final Timer tickTimer;

    // Two slightly different shades of green for the checkerboard
    private static final Color LIGHT_GREEN = Color.decode("#4c9a45");
    private static final Color DARK_GREEN = Color.decode("#438a3d");

    // Character colors: a purple head and a slightly darker purple body so the
    // two tiles are visually distinguishable.
    private static final Color HEAD_COLOR = Color.decode("#9b3fc4");
    private static final Color BODY_COLOR = Color.decode("#6e2b91");

    // Food colors: apples are red, the pineapple is yellow. (Placeholder fills;
    // sprite images are added later.)
    private static final Color APPLE_COLOR = Color.decode("#e23b3b");
    private static final Color PINEAPPLE_COLOR = Color.decode("#f4d03f");

    // The patrolling opponent is rendered blue (placeholder fill for now).
    private static final Color MONSTER_COLOR = Color.decode("#2f6fd0");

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
            ((Timer) e.getSource()).setDelay(controller.getEffectiveTickIntervalMillis());
            repaint();
        });
        tickTimer.start();

        // Route arrow keys to the backend controller.
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e.getKeyCode());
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
        // Reflect any immediate turn/heading change without waiting for a tick.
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

        drawGrid(g2, originX, originY, cellSize);
        drawFood(g2, originX, originY, cellSize);
        drawMonster(g2, originX, originY, cellSize);
        drawCharacter(g2, originX, originY, cellSize);
        drawCounter(g2);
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
     * Draws the apples (red) and the pineapple (yellow). Each is inset slightly
     * from its tile so the checkerboard border stays visible behind it.
     */
    private void drawFood(Graphics2D g2, int originX, int originY, int cellSize) {
        FoodBoard food = state.getFood();
        int inset = Math.max(1, cellSize / 6);
        int size = cellSize - 2 * inset;

        g2.setColor(APPLE_COLOR);
        for (Coord c : food.getApples()) {
            int px = originX + c.getX() * cellSize + inset;
            int py = originY + c.getY() * cellSize + inset;
            g2.fillOval(px, py, size, size);
        }

        g2.setColor(PINEAPPLE_COLOR);
        Coord pine = food.getPineapple();
        int px = originX + pine.getX() * cellSize + inset;
        int py = originY + pine.getY() * cellSize + inset;
        g2.fillRect(px, py, size, size);
    }

    /*
     * Draws the patrolling monster (if present) as a blue diamond inset from
     * the tile edges so it looks distinct from the square snake tiles.
     */
    private void drawMonster(Graphics2D g2, int originX, int originY, int cellSize) {
        Monster monster = state.getMonster();
        if (monster == null) {
            return;
        }
        Coord c = monster.getPosition();
        int inset = Math.max(1, cellSize / 5);
        int cx = originX + c.getX() * cellSize + cellSize / 2;
        int cy = originY + c.getY() * cellSize + cellSize / 2;
        int r = cellSize / 2 - inset;
        // Diamond shape (rotated square) centered in the tile.
        int[] xPoints = {cx, cx + r, cx, cx - r};
        int[] yPoints = {cy - r, cy, cy + r, cy};
        g2.setColor(MONSTER_COLOR);
        g2.fillPolygon(xPoints, yPoints, 4);
    }

    /*
     * Draws the character tiles. The head is colored differently from the
     * body so its two tiles are visually distinct.
     */
    private void drawCharacter(Graphics2D g2, int originX, int originY, int cellSize) {
        SnakeCharacter character = state.getCharacter();
        for (Coord c : character.getSegments()) {
            g2.setColor(character.isHead(c) ? HEAD_COLOR : BODY_COLOR);
            int px = originX + c.getX() * cellSize;
            int py = originY + c.getY() * cellSize;
            g2.fillRect(px, py, cellSize, cellSize);
        }
    }

    /*
     * Draws the apples-consumed counter in the top-left corner. It is shown on
     * every frame, and appends a marker while a pineapple speed boost is active.
     */
    private void drawCounter(Graphics2D g2) {
        FoodBoard food = state.getFood();
        String text = "Apples: " + food.getApplesConsumed();
        if (controller.isBoosted()) {
            text = text + "   SPEED x2";
        }

        Font font = getFont().deriveFont(Font.BOLD, 20f);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int tx = 10;
        int ty = 10 + fm.getAscent();

        // A translucent panel behind the text keeps it readable over the tiles.
        g2.setColor(TEXT_SHADOW_COLOR);
        g2.fillRoundRect(tx - 6, ty - fm.getAscent() - 4,
                fm.stringWidth(text) + 12, fm.getHeight() + 8, 8, 8);

        g2.setColor(TEXT_SHADOW_COLOR);
        g2.drawString(text, tx + 1, ty + 1);
        g2.setColor(TEXT_COLOR);
        g2.drawString(text, tx, ty);
    }
}

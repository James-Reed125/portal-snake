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

    // Character colors: a head that stands out from the green board and a
    // slightly different body shade so the two tiles are distinguishable.
    private static final Color HEAD_COLOR = Color.decode("#d94f2b");
    private static final Color BODY_COLOR = Color.decode("#9c371c");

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

        // Schedule one tick per controller interval and repaint. The interval
        // is read from the (adjustable) controller rather than hardcoded.
        tickTimer = new Timer(controller.getTickIntervalMillis(), e -> {
            controller.tick();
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
     * Re-reads the controller's speed and reschedules the timer accordingly.
     * Call this after changing {@link MovementController#setTickIntervalMillis}
     * to make the GUI match the backend speed.
     */
    public void syncSpeed() {
        tickTimer.setDelay(controller.getTickIntervalMillis());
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
        drawCharacter(g2, originX, originY, cellSize);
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
}

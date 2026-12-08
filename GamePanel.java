import javax.swing.*;
import java.awt.*;

/**
 * GamePanel class
 * Frontend rendering surface. It extends JPanel and is responsible ONLY for
 * drawing: it reads immutable state from a {@link GameState} and paints the
 * square checkerboard grid plus the player character.
 *
 * All game rules live in the backend classes (GameState, SnakeCharacter,
 * Coord, Direction), keeping this GUI layer separate so the logic can be
 * unit tested without rendering.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
class GamePanel extends JPanel {
    // The backend state to render
    private final GameState state;

    // Two slightly different shades of green for the checkerboard
    private static final Color LIGHT_GREEN = Color.decode("#4c9a45");
    private static final Color DARK_GREEN = Color.decode("#438a3d");

    // Character colors: a head that stands out from the green board and a
    // slightly different body shade so the two tiles are distinguishable.
    private static final Color HEAD_COLOR = Color.decode("#d94f2b");
    private static final Color BODY_COLOR = Color.decode("#9c371c");

    /**
     * Creates a panel bound to the given backend game state.
     *
     * @param state the game state to render
     */
    public GamePanel(GameState state) {
        this.state = state;
        setFocusable(true);
        setBackground(DARK_GREEN);

        // Refresh the display on a set interval
        new Timer(64, e -> repaint()).start();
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
        for (Coord c : state.getCharacter().getSegments()) {
            g2.setColor(state.getCharacter().isHead(c) ? HEAD_COLOR : BODY_COLOR);
            int px = originX + c.getX() * cellSize;
            int py = originY + c.getY() * cellSize;
            // Leave a one-pixel inset so adjacent tiles remain visible
            g2.fillRect(px, py, cellSize, cellSize);
        }
    }
}

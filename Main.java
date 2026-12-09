import javax.swing.*;

/**
 * Main class
 * Application entry point. It builds the backend {@link GameState} and hands
 * it to the frontend {@link GamePanel}. Keeping state construction here,
 * separate from rendering, preserves the backend/frontend split for tests.
 *
 * @author Purdue CS
 * @version December 7, 2026
 */
public class Main {

    // Default window size, chosen so a 15x15 board renders comfortably
    private static final int FRAME_SIZE = 600;

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Builds the backend game state, then wires it to the Swing JFrame and
     * GamePanel for rendering.
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize the backend game state (15x15 grid, starting character)
            GameState state = new GameState();

            // Place the patrolling monster on a random valid tile of its fixed
            // square route. Spawning happens after the food is scattered so the
            // chosen tile avoids both the snake (by the required distance) and
            // any apple/pineapple.
            Monster monster = Monster.spawnRandom(
                    state.getCharacter(), state.getFood(), new java.util.Random());
            state.setMonster(monster);

            // The backend engine owns all movement rules; the panel just feeds
            // it key events and repaints on its ticks.
            MovementController controller = new MovementController(state);

            // Initialize the JFrame
            JFrame frame = new JFrame("Portal Snake");

            // The GamePanel only renders and schedules; rules stay in backend
            GamePanel panel = new GamePanel(state, controller);

            // Set up the frame parameters and make visible
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(FRAME_SIZE, FRAME_SIZE);
            frame.setLocationRelativeTo(null);
            frame.add(panel);
            frame.setVisible(true);
        });
    }
}

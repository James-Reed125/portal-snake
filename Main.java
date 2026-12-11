import javax.swing.*;
import java.awt.*;

/**
 * Main class
 * Application entry point. It builds the backend {@link GameState} and hands
 * it to the frontend {@link GamePanel}, and presents a title screen first via a
 * {@link CardLayout} so the menu and the board share ONE JFrame. Keeping state
 * construction here, separate from rendering, preserves the backend/frontend
 * split for tests.
 *
 * Flow: the app opens on the title card ({@link TitlePanel}). Clicking Start
 * resets the backend to a fresh level-1 run, swaps to the game card, and
 * unpauses {@link GamePanel} (which begins the tick timer and binds the arrow
 * keys); the snake then stays idle until the player's first arrow-key press.
 * When the run ends (win or loss) the backend signals {@link GamePanel}, which
 * freezes the clock and hands the final stats to the end card
 * ({@link EndPanel}); from there Play Again restarts at level 1 with default
 * speeds and locations (idling until a valid arrow key) and Return to Title
 * goes back to the menu. Because all three cards live in the same frame, the
 * window is preserved across every transition.
 *
 * @author Purdue CS
 * @version December 10, 2026
 */
public class Main {

    // Default window size, chosen so a 15x15 board renders comfortably
    private static final int FRAME_SIZE = 600;

    // Card names for the three screens hosted by the shared frame.
    private static final String TITLE_CARD = "title";
    private static final String GAME_CARD = "game";
    private static final String END_CARD = "end";

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Declares the invokeLater()
     * Builds the backend game state, then wires it to the Swing JFrame that
     * hosts the title screen and the game board as two cards of one layout.
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            // Initialize the backend game state (15x15 grid, starting character)
            GameState state = new GameState();

            // Create and install the portal manager on the shared state.
            // Portals are spawned by MovementController on restart/levelUp/death.
            PortalManager portals = new PortalManager();
            state.setPortals(portals);

            // Place the patrolling monster on a random valid tile of its fixed
            // square route. Spawning happens after the food is scattered so the
            // chosen tile avoids both the snake (by the required distance) and
            // any apple/pineapple.
            Monster monster = Monster.spawnRandom(
                    state.getCharacter(), state.getFood(), new java.util.Random());
            state.setMonster(monster);

            // Place the chasing (dynamic) monster on a random valid tile. It is
            // spawned after the patrolling monster so its chosen tile also avoids
            // the other monster, in addition to the snake (by the required
            // distance) and every apple/pineapple.
            DynamicMonster dynamicMonster = DynamicMonster.spawnRandom(
                    state.getGridSize(), state.getCharacter(), state.getFood(),
                    monster, new java.util.Random());
            state.setDynamicMonster(dynamicMonster);

            // The backend engine owns all movement rules; the panel just feeds
            // it key events and repaints on its ticks.
            MovementController controller = new MovementController(state);

            // Initialize the JFrame
            JFrame frame = new JFrame("Portal Snake");

            // The GamePanel only renders and schedules; rules stay in backend.
            // Its tick timer and key bindings stay dormant until startGame().
            GamePanel panel = new GamePanel(state, controller);

            // The end-of-run (win/lose) screen. Play Again resets the backend to
            // a fresh level-1 run with default speeds/locations and returns to
            // the board (which idles until the player's first arrow key); Return
            // to Title simply swaps back to the title card. The tick timer is
            // already stopped when the run ends, so no extra pausing is needed.
            EndPanel endPanel = new EndPanel(
                    () -> {
                        controller.restart();
                        CardLayout cards =
                                (CardLayout) frame.getContentPane().getLayout();
                        cards.show(frame.getContentPane(), GAME_CARD);
                        panel.startGame();
                    },
                    () -> {
                        CardLayout cards =
                                (CardLayout) frame.getContentPane().getLayout();
                        cards.show(frame.getContentPane(), TITLE_CARD);
                    });

            // When the backend signals the run has ended (win or loss), hand the
            // final stats to the end screen and swap to that card.
            panel.setOnEnd((status, level, apples, elapsedMillis) -> {
                endPanel.present(status, level, apples, elapsedMillis);
                CardLayout cards = (CardLayout) frame.getContentPane().getLayout();
                cards.show(frame.getContentPane(), END_CARD);
            });

            // The title screen hands control back here when Start is pressed:
            // reset the backend to a clean level-1 run (also covers a fresh
            // start after returning here mid-game), reveal the board, and
            // unpause gameplay. The snake idles until the first arrow key.
            TitlePanel title = new TitlePanel(() -> {
                controller.restart();
                CardLayout cards = (CardLayout) frame.getContentPane().getLayout();
                cards.show(frame.getContentPane(), GAME_CARD);
                panel.startGame();
            });

            // Host all three screens in one content pane via CardLayout so
            // switching never opens a new window.
            JPanel root = new JPanel(new CardLayout());
            root.add(title, TITLE_CARD);
            root.add(panel, GAME_CARD);
            root.add(endPanel, END_CARD);

            // Set up the frame parameters and make visible, starting on the title
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(FRAME_SIZE, FRAME_SIZE);
            frame.setLocationRelativeTo(null);
            frame.setContentPane(root);
            frame.setVisible(true);

            // Launch fullscreen. This must happen AFTER the frame is visible. If the
            // display cannot go exclusive-fullscreen (some window managers/headless
            // setups), fall back to a maximized undecorated window so the board still
            // fills the screen.
            enterFullscreen(frame);
        });
    }

    /*
     * Attempts true exclusive-mode fullscreen on the system default screen device.
     * Falls back to a borderless, maximized window when fullscreen is unsupported,
     * so the game always occupies the whole display. The passed frame must already
     * be visible.
     */
    private static void enterFullscreen(JFrame frame) {
        GraphicsDevice device =
                GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (device.isFullScreenSupported()) {
            // Dispose first so the undecorated/full-screen transition takes cleanly
            // on platforms that require the native peer to be recreated.
            frame.dispose();
            frame.setUndecorated(true);
            try {
                device.setFullScreenWindow(frame);
            } catch (IllegalStateException | UnsupportedOperationException ex) {
                // Extremely rare: a device that claims support but rejects the call.
                maximizeFallback(frame);
            }
        } else {
            maximizeFallback(frame);
        }
        // Ensure the board re-lays out at the new (full-screen) size.
        frame.validate();
    }

    /*
     * Non-exclusive fallback: hide the window chrome and grow to fill the screen so
     * the game still looks fullscreen even when the device cannot enter exclusive
     * display mode.
     */
    private static void maximizeFallback(JFrame frame) {
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
    }
}

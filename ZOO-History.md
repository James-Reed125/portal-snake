Default question : 
"Read this project and explain how the pieces fit together: what does each class do, and what happens, step by step, when the program starts?"

    This is a small Java Swing graphics program that animates image sprites on a panel. There are two unrelated entry points: Hello.java (a trivial "Hello World" console program) and the actual project under home/ (Main, GamePanel, Sprite, PixelSprite).

    HOW THE PIECES FIT TOGETHER

    Sprite (home/Sprite.java:11) — the contract (interface)
    Defines the minimum behavior every drawable object must have:
    - draw(Graphics2D g, double x, double y, int frameW, int frameH) — render itself given a graphics context, position, and panel width/height.
    - getX() / getY() — let the panel ask where the sprite is.
    This is the key design move: GamePanel only stores ArrayList<Sprite>, so it never needs to know the concrete sprite type. Any new sprite just implements this interface.

    PixelSprite (home/PixelSprite.java:15) — concrete sprite (implements Sprite)
    Loads a PNG and gives it a simple looping "bob" animation.
    - Constructor PixelSprite(filename, x, y) (line 31): stores starting coordinates and uses ImageIO.read(new File(filename)) to load the image into a BufferedImage.
    - draw(...) (line 49): recomputes scale = frameW / 300 so the sprite sizes relative to the window, advances an animationStep counter, offsets the vertical position (py = y - animationStep * scale), calls g.drawImage(...), and resets the counter when it exceeds 3 * scale. Because it mutates animationStep on every paint, repeated repaints create motion.
    - getX()/getY() (line 74): return the stored position.

    GamePanel (home/GamePanel.java:14) — the canvas (extends JPanel)
    Holds the sprites and drives the animation loop.
    - Field ArrayList<Sprite> sprites (line 16): everything to draw.
    - Constructor GamePanel(Color) (line 18): sets background, makes panel focusable, and starts a Swing Timer(64, e -> repaint()) (line 24) firing ~every 64 ms (~15 fps) — this is what animates the scene.
    - addSprite(Sprite s) (line 30): appends a sprite.
    - paintComponent(Graphics g) (line 35): called automatically on each repaint(). After super.paintComponent(g) (clears/paints background), it loops over every sprite and calls s.draw(...) (line 40). This is the polymorphic heart of the program.

    Main (home/Main.java:13) — entry point / wiring
    Builds the window and glues everything together.

    WHAT HAPPENS STEP BY STEP AT STARTUP

    1. Main.main (line 16) runs and calls createGUI() (line 18).
    2. createGUI schedules its body with SwingUtilities.invokeLater(...) (line 27), putting GUI setup on the Event Dispatch Thread (EDT) — Swing's single thread that owns all UI updates (required for thread safety). main returns; the EDT runs the lambda shortly after.
    3. On the EDT, a JFrame titled "Sprite Example" is created (line 29), and a GamePanel is constructed with a dark-green background Color.decode("#2f7a30") (line 32). Inside that constructor, the empty sprite list is made and the 64 ms repaint Timer is started.
    4. Three PixelSprites are added via panel.addSprite(...) (lines 36-38): yellow_ducky.png at (200,200), horse_ducky.png at (400,400), train_character.png at (400,100). Each new PixelSprite(...) runs ImageIO.read, loading its PNG from disk. (The PNGs sit next to the sources in home/, so the program must be run with that folder as the working directory.)
    5. The frame is configured — EXIT_ON_CLOSE, setSize(800, 600), centered, panel added, then frame.setVisible(true) (lines 41-45). Showing the window triggers Swing to paint, calling paintComponent.
    6. The animation loop now runs forever: every 64 ms the Timer fires repaint(); Swing calls GamePanel.paintComponent(g) (line 35); it iterates the three sprites calling each one's draw(...) (line 40); each PixelSprite.draw advances animationStep, nudges the sprite up/down, and redraws its image; the cycle repeats until the window is closed (EXIT_ON_CLOSE terminates the JVM and stops the Timer).

    IN SHORT: Main builds the window and populates it; GamePanel is the canvas owning a list of Sprites and repainting them on a fixed timer; Sprite is the interface decoupling the panel from any particular sprite; PixelSprite is one implementation that loads a PNG and self-animates each frame. The standalone Hello.java is just an unrelated starter file.
--- 

Prompt 1 : Build grid and initial starting character
"Now I want you to implement the use of the keyboards arrow keys in order to move the snake character the body should follow the heads movement. The character should be continously moving( use a wy for this speed to be adjusted at a later stage) and not be able to leave the grid. the snake can also only turn to its left and right and never a 180 degree turn. Move exactly one tile at a time. the snake should only start moving once after the first key press but after then it keeps moving until stopped(this will be changed later so make it adjustable). Keep movement seperate from GUI for future tests."


    I've implemented the square, variable-sized grid with a checkered green pattern and a two-tile starting character, with a clean backend/frontend separation. The project compiles without errors (`javac` exit code 0).

    ## What changed

    **Backend (pure game logic, zero `java.awt` imports — fully unit-testable):**
    - [`GameState.java`](GameState.java:1) — owns the square board. A single `gridSize` variable defines both columns and rows, defaulting to `GameState.DEFAULT_GRID_SIZE = 15`. Also decides the checker parity via [`isLightTile(Coord)`](GameState.java:78) and bounds checking.
    - [`SnakeCharacter.java`](SnakeCharacter.java:1) — the player character, `DEFAULT_LENGTH = 2` tiles, head at `(4,8)`, facing `Direction.RIGHT`. The body tile automatically trails opposite the facing direction (so it sits at `(3,8)`).
    - [`Coord.java`](Coord.java:1) — immutable grid tile `(x, y)` with origin `(0,0)` top-left, plus `translate`.
    - [`Direction.java`](Direction.java:1) — cardinal directions with grid-space deltas (+x right, +y down).

    **Frontend (rendering only):**
    - [`GamePanel.java`](GamePanel.java:1) — now just paints a passed-in `GameState`. It draws the two slightly-different greens [`LIGHT_GREEN`](GamePanel.java:21) (`#4c9a45`) and [`DARK_GREEN`](GamePanel.java:22) (`#438a3d`) as a checkerboard, keeps the board square and centered, then draws the character with a distinct head color so its two tiles are distinguishable.
    - [`Main.java`](Main.java:1) — builds the backend `GameState` and hands it to the panel. Removed the `PixelSprite` duck/train sprite loading and the `addSprite` calls.

    ## Design notes
    - The sprite interface [`Sprite.java`](Sprite.java:1) and [`PixelSprite.java`](PixelSprite.java:1) are left untouched (no longer referenced) so you keep them for future use; they still compile fine.
    - To change board size, pass any dimension to `new GameState(n, character)` or adjust the `DEFAULT_GRID_SIZE` constant — the renderer scales automatically.

    To run: `javac *.java && java Main`.



    Implemented a square, variable-sized grid (default 15x15) rendered as a two-tone green checkerboard, plus a two-tile character whose head starts at (4,8) facing right, with the backend game state cleanly separated from the frontend GUI.

    Backend (no java.awt, testable): GameState.java (square grid size variable, default 15, checker parity + bounds), SnakeCharacter.java (length 2, head (4,8), direction RIGHT, body trails automatically), Coord.java, Direction.java.

    Frontend: GamePanel.java now only renders a passed-in GameState (two slightly-different greens #4c9a45 / #438a3d, square centered board, character with distinct head color). Main.java builds the backend state and removed the duck/train PixelSprites.

    Sprite.java and PixelSprite.java were left intact (unused) for future use. Verified the whole project compiles cleanly (javac exit 0). Run with: javac *.java && java Main.

---
Prompt 2: "Edit Main.java and GamePanel.java or make/edit any other files of your choosing to make a grid whos size is a square decided by a variable. make the initial grid size is 15x15. The grid should be a checkered pattern  with two different colors of green that are slighly different shades. Add a character who is two tiles long whos head starts on (4,8)  with cooridinates starting at (0,0). the character also always starts in that position looking to the right. remove the existing ducks and train. Keep backend game states seperate from frontendGUI for future tests."


    Zoo said

    Arrow-key movement is implemented, with all game rules kept in the backend, separate from the GUI. The project compiles cleanly and a headless verification confirmed every movement rule passes.

    What changed
    Backend (pure logic, no java.awt — fully testable):

    Direction.java — added isOpposite(Direction) to detect 180-degree reversals.
    SnakeCharacter.java — now mutable:
    turn(Direction) accepts left/right turns, rejects 180° reversals.
    advance() moves the head one tile and shifts each body tile onto the one in front, so the body follows the head.
    peekNextHead() exposes the projected head so bounds can be checked without moving.
    MovementController.java — the engine that owns the game-loop rules:
    Start on first key press: idle until onKeyPress is called once, then continuous.
    Move exactly one tile per tick().
    Wall blocking: a step whose next head leaves the grid is refused instead of performed.
    Adjustable speed: tickIntervalMillis (default 200, floor 16) via setTickIntervalMillis, plus stop() to halt.
    Frontend (input + rendering only):

    GamePanel.java — added a KeyListener mapping arrow keys to Direction calls on the controller, and a Swing Timer used purely as a scheduler that calls controller.tick() then repaints. It reads the interval from the controller and exposes syncSpeed() so a speed change is reflected. No rules live here.
    Main.java — builds the GameState, wraps it in a MovementController, and passes both to the panel.
    How the requirements map
    Arrow keys move the snake, body follows head → SnakeCharacter.advance().
    Continuously moving with adjustable speed → controller tickIntervalMillis + GUI timer; call controller.setTickIntervalMillis(...) then panel.syncSpeed().
    Can't leave the grid → wall block in MovementController.tick() using GameState.isWithinBounds.
    Only left/right turns, never 180° → SnakeCharacter.turn() + Direction.isOpposite().
    Exactly one tile per move → one advance() per tick.
    Starts only after first key press, then keeps going until stopped → running flag set on first onKeyPress, stop() to halt.
    Movement separate from GUI for tests → all rules in backend; verified headlessly (no Swing) in a temporary test that passed all 11 checks.
    To run: javac *.java && java Main. Use the arrow keys to begin moving.

    Note: one caveat worth flagging for later — when the snake is blocked by a wall, tick() keeps returning without moving, so it will sit at the edge. Since you mentioned stop/behavior will change later, I left the block as a simple hold rather than auto-reversing.


    Task Completed
    Implemented arrow-key movement with the body following the head, keeping all game logic in the backend separate from the GUI.

    Backend (no java.awt, testable):

    Direction.java: added isOpposite() for 180-degree detection.
    SnakeCharacter.java: mutable now — turn() allows only left/right (rejects 180° reversals), advance() moves head one tile and shifts the body to follow, peekNextHead() exposes the projected tile for bounds checks.
    MovementController.java (new): owns the game-loop rules — idle until the first key press then continuous, one tile per tick(), wall blocking via GameState.isWithinBounds, adjustable speed (tickIntervalMillis, default 200ms, floor 16) plus stop().
    Frontend (input + rendering only):

    GamePanel.java: added a KeyListener mapping arrow keys to controller.onKeyPress(), and a Swing Timer used purely as a scheduler calling controller.tick() then repaint(); reads interval from the controller and offers syncSpeed(). No rules live here.
    Main.java: builds GameState, wraps it in a MovementController, passes both to the panel.
    Verification: project compiles cleanly (javac exit 0) and a headless backend test confirmed all rules — start-on-first-key, one-tile body-follow movement, 180° rejection, perpendicular turns, and wall clamping (never leaves grid). Temporary test file was removed.

    To run: javac *.java && java Main, then use the arrow keys to start moving.

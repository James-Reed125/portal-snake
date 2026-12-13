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

---
Prompt 3: "I want you to implement the feature that if the snake attempts to move outside the grid then the game resets to the orginial position with the snake not moving until a valid arrow key is pressed. The snake should be rest to its orginal size, position and facing direction regardless of where it collided with the wall. This will later be adjusted to a death screen but for not just set it back to  its original position. keep collision and snake reseting seperate from the GUI for later testing."

Diff +118 -9



    I've implemented the wall-collision reset feature entirely in the backend, keeping it separate from the GUI as requested.

    ## Changes

    **[`SnakeCharacter.reset()`](SnakeCharacter.java:169)** — Restores the character to its original configuration (default length, head at `(4,8)`, facing `RIGHT`) regardless of its current position, size, or facing direction. It rebuilds the body in place (the `segments` list is `final`, so external unmodifiable views remain valid). The `length` field was changed from `final` to mutable to support this.

    **[`MovementController.tick()`](MovementController.java:100)** — Replaced the old wall-*blocking* rule with the wall-*reset* policy: when the next step would put the head outside the grid, it calls `character.reset()` and sets `running = false`. The class javadoc was updated to document the new behavior and note it's a stand-in for a future death screen.

    ## Why the GUI was untouched
    [`GamePanel`](GamePanel.java:53) already runs a `tick()` → `repaint()` loop, so the reset state renders automatically. Because `running` becomes `false`, the snake stays idle, and the existing [`onKeyPress`](MovementController.java:83) restarts movement on the next valid arrow key. No collision or reset logic lives in the GUI, preserving the backend/frontend split for later testing.

    ## Verification
    All sources compile cleanly (`javac`, exit 0). I ran a temporary headless test (no Swing) driving the controller into both the right and top walls, which confirmed all 15 checks passed:
    - Snake resets to head `(4,8)`, direction `RIGHT`, default length, correct body segments.
    - Movement stops and the snake stays idle after reset.
    - A subsequent arrow key restarts continuous movement.
    - Reset works identically for different walls.

    The temporary test file was removed afterward to keep the workspace clean.

    To later add a death screen, you can hook into the `!state.isWithinBounds(...)` branch in `tick()` — the reset policy is isolated to that single spot in the backend.   

    Implemented the wall-collision reset feature entirely in the backend, separate from the GUI as requested.

    Changes:
    - [`SnakeCharacter.reset()`](SnakeCharacter.java:169): Restores the character to its original configuration — default length, head at (4,8), facing RIGHT — regardless of where it currently is or which wall it hit. The `length` field was changed from `final` to mutable to support this, and the body is rebuilt in place so external unmodifiable segment views stay valid.
    - [`MovementController.tick()`](MovementController.java:100): Replaced the old wall-blocking rule with the reset policy. When the next step would move the head outside the grid, it calls `character.reset()` and sets `running = false`, so the snake stays idle until the next valid arrow key (which restarts movement via `onKeyPress`). Class javadoc updated and noted as a stand-in for a future death screen.

    Why the GUI was untouched:
    [`GamePanel`](GamePanel.java:53) already runs a `tick()` → `repaint()` loop, so the reset state renders automatically. Because `running` becomes false, the snake idles, and existing key handling restarts it. No collision or reset logic lives in the GUI, preserving the backend/frontend split for later testing.

    Verification:
    All sources compile cleanly (javac, exit 0). A temporary headless test (no Swing) drove the controller into both the right and top walls and passed all 15 checks: reset to head (4,8), direction RIGHT, default length and correct body segments; movement stops and stays idle after reset; a new arrow key restarts continuous movement; reset behaves identically for different walls. The temporary test file was removed afterward to keep the workspace clean.

    To later add a death screen, hook into the single `!state.isWithinBounds(...)` branch in `tick()` — the reset policy is isolated there in the backend.


___
Prompt 4: "I want you to add some objects now. (I will implement images for them later). Two apples will be on the grid at all times in randomly placed locations. when the head of the snake goes on the grid tile with an apple, the apple disappears and reaappears in another grid location. A count for apples consumed increments by 1. This counter is always displayed on screen. Additionally, a pinapple will be placed at a random location. When the head of the snake is on the same grid queare, the speed of the snake doubles for 5 seconds. a new pinapple appears on the grid aswell. The apple or pinapple should never spawn on a tile that already contains any part of the snake or another apple or pinapple. Hitting a wall should reset the apples consumed counter. Keep everything added independent of the GUI for JUnit testing. For now, make the snake purple, the apples red and the pinapple yellow"



    I now understand the architecture: a pure backend (`GameState`, `SnakeCharacter`, `MovementController`, `Coord`, `Direction`) with a Swing frontend (`GamePanel`, `Main`). I'll add a testable `FoodBoard` backend and wire consumption, the apple counter, the 5-second speed boost, and wall-reset into `MovementController`/`GameState`, then render (purple snake, red apples, yellow pineapple, counter) in `GamePanel`. Let me set up tracking and find the JUnit setup.


    I now understand the architecture: a pure backend (`GameState`, `SnakeCharacter`, `MovementController`, `Coord`, `Direction`) with a Swing frontend (`GamePanel`, `Main`). I'll add a testable `FoodBoard` backend and wire consumption, the apple counter, the 5-second speed boost, and wall-reset into `MovementController`/`GameState`, then render (purple snake, red apples, yellow pineapple, counter) in `GamePanel`. Let me set up tracking and find the JUnit setup.


    All the production code compiled and the original `GameStateTest` still passes. The 5 failures are a logic inversion in my **test helper** (not the game code): `all.add(pineapple)` returns `true` when the tile is fresh/non-overlapping, but I wrapped it in `assertFalse`, so the passing case failed. I'll fix the helper's assertion.


    All 9 tests pass (the 3 original GameStateTest tests plus 6 new FoodBoardTest tests), and the entire project — backend and GUI — compiles cleanly. Let me record this feature in DECISIONS.md following the project's established entry-log convention, using accurate line counts from git.

    true
    --- tracked diff stat ---
    GamePanel.java          | 88 ++++++++++++++++++++++++++++++++++++++++++-------
    GameState.java          | 36 +++++++++++++++++---
    MovementController.java | 76 +++++++++++++++++++++++++++++++++++-------
    3 files changed, 174 insertions(+), 26 deletions(-)
    --- untracked new file line counts ---
        248 FoodBoard.java
        230 FoodBoardTest.java
        478 total

---
Prompt 5: Diff +31 -8 "Please implement the feature that has the snake grow 1 tile in length everytime it consumes an apple. The added length should be added to the back of the snake. A wall collision restes the snakes size aswell as the other things you have already implemented. Dont modify existing features. This feature should be implemented independent of the GUI for future testing. Do not modify any existing JUnit tests"

    Plan:

    Add grow() to SnakeCharacter that appends a duplicate of the current tail tile and bumps length. On the next advance() the body shifts forward and the new tile takes the old tail's position — the standard, bounds-safe way to lengthen the snake.
    In MovementController.tick(), call character.grow() when food.eatApple(head) returns true.
    Wall-collision reset already calls character.reset(), which restores DEFAULT_LENGTH — so size resets for free, no GUI changes required.
    
    Implemented snake growth on apple consumption entirely in the backend, no GUI or existing-feature changes.

    Changes made:

    1. [`SnakeCharacter.grow()`](SnakeCharacter.java:168) — new method that increments `length` and appends a copy of the current tail tile to `segments`. Appending a duplicate of the existing tail is the standard lengthening technique: the new tile is always on-grid (it reuses a valid position), and on the next [`advance()`](SnakeCharacter.java:158) the body slides forward so the extra tile settles at the back. This is why it's "added to the back of the snake."

    2. [`MovementController.tick()`](MovementController.java:162) — after a successful advance, when [`food.eatApple(head)`](FoodBoard.java:153) returns `true` the controller now calls `character.grow()`. Apple-eating semantics (counter + 1, re-spawn) are unchanged; growth is purely additive.

    Wall-collision reset already calls [`character.reset()`](SnakeCharacter.java:175), which restores `DEFAULT_LENGTH` and rebuilds the default body — so the size reset required by the spec happens for free alongside the existing position/direction/food/boost resets.

    Independence from GUI: [`GamePanel.paintComponent`](GamePanel.java:194) already iterates `character.getSegments()` and colors head-vs-body, so the new tail tile renders automatically with no GUI edits.

    Verification (without touching any existing JUnit test):
    - Full existing suite passes: GameStateTest (3/3) and FoodBoardTest (6/6) = 9/9 green.
    - A throwaway standalone [`_tmp_Verify.java`](_tmp_Verify.java) drives the backend only and confirms: length 2→3 after one apple, length held at 3 on a plain step with correct head/body/tail positions, and length + head restored to default (2, (4,8)) after a wall collision. All checks passed.

---

Prompt 6:  Diff +54 -9 "I need you to implement collision with the snakes head an dits own body. If the snake runs into its own head, it dies just as it would if it ran into a wall(meaning a full reset). You can use the existing wall collision if that makes it easier. The snake is allowed to move onto a tile currently occupied by the end of its tail if the tail would move away during the same movement. Keep this collision detection independent of the GUI. Do not modify previously written JUnit tests."

    Implemented head-vs-body self-collision entirely in the backend, reusing the existing wall-collision reset path.

    Changes:

    1. [`SnakeCharacter.collidesWithBody(Coord)`](SnakeCharacter.java:121) — new pure-logic method that returns `true` when a projected head position lands on a body segment. It deliberately skips the final (tail) segment, because [`advance()`](SnakeCharacter.java:161) slides the tail off that tile during the same step, so moving onto the tail tile is allowed. (This also stays correct after a `grow()`, where the tail coordinate is duplicated: the duplicate at the second-to-last index still reports a collision.)

    2. [`MovementController.tick()`](MovementController.java:160) — after the existing bounds check, it now checks `character.collidesWithBody(character.peekNextHead())`. A hit triggers a reset identical to a wall collision (full character reset, food reset, boost cancelled, movement stopped until the next key press). Both the wall and self paths now call a shared [`triggerDeathReset()`](MovementController.java:209) helper, so the "dies just as it would running into a wall (full reset)" requirement is literally the same code.

    Design notes:
    - Kept independent of the GUI: all logic lives in `SnakeCharacter` and `MovementController`; `GamePanel` was not touched and needs no changes since it only forwards keys and repaints.
    - Updated the class/method Javadoc in `MovementController` to document the new rule.
    - No existing JUnit tests were modified.

    Verification:
    - A temporary standalone backend verifier confirmed: mid-body/head tiles collide, the tail tile does not, a length-5 snake that loops into a non-tail segment fully resets (head to (4,8), length to default, apple counter cleared, movement stopped), and a length-4 snake entering its own vacating tail tile keeps running. It then removed the temp file.
    - Recompiled the project and ran the existing JUnit suite: all 9 tests in `GameStateTest` and `FoodBoardTest` pass, so there are no regressions.


---

Prompt 7: Diff + 435"Create a new Dynamic Monster that targets three tiles ahead of the snake's head based on its current looking direcetion. Recalcalculate this target every time this monster moves. Make sure to handle cases where the predited target is outside of the grid. move one tile at a time, alwasy vertically or harizontally, never diagonal. Give it its own speed that is slower than the snakes moving speed. SPawn atelast 3 tiles away from the monster and never ontop of any fruit , the other monster or outside the grid. Select a new spawn location after every death. This monster should be orange. if it makes contact with any point of the snakes body then the snake dies and resets back to default. Keep logic seperate from the GUI. Do not odify existing movement or JUnit Tests."



The new Dynamic Monster is implemented, integrated, and fully tested. All 27 JUnit tests pass — the 15 pre-existing tests (untouched) plus 12 new ones.

    ## What was added

    **`DynamicMonster.java`** (new, pure backend — no `java.awt`)
    - **Target 3 tiles ahead of the head's facing direction**, recomputed on *every* move via [`predictedTarget(Coord, Direction)`](DynamicMonster.java:126).
    - **Out-of-bounds handling**: the raw projected tile is clamped into `[0, gridSize-1]` on both axes, so a target aimed past a wall resolves to a legal tile; per-axis bounds guards also stop the monster from ever stepping off the grid.
    - **One orthogonal tile per step** (never diagonal): it closes the larger Manhattan axis gap first with a deterministic tie-break on X ([`advance`](DynamicMonster.java:145)).
    - **Its own slower speed**: `DEFAULT_DYNAMIC_TICK_MILLIS = 280` vs the snake's `200`, driven independently in the controller.
    - **Spawn rules** ([`respawn`](DynamicMonster.java:223)): strictly >3 Chebyshev tiles from every snake segment, never on an apple/pineapple, never on the other (patrolling) monster, always inside the grid.

    **`GameState.java`** — added a null-guarded `dynamicMonster` field with [`getDynamicMonster()`](GameState.java:110)/[`setDynamicMonster(...)`](GameState.java:119), mirroring the existing optional-monster pattern.

    **`MovementController.java`** — added only new, isolated blocks: an independent cadence accumulator, the chase step + lethal-touch check inside [`tick()`](MovementController.java:194), and a respawn in [`triggerDeathReset()`](MovementController.java). Contact with **any** point of the snake triggers the shared full reset (snake back to default length/position/direction). No existing movement logic was changed, and the new code is fully null-guarded so behavior is identical when no dynamic monster is installed.

    **`GamePanel.java`** — renders it as an **orange** triangle ([`drawDynamicMonster`](GamePanel.java:214)), distinct from the blue patrolling monster.

    **`Main.java`** — spawns the dynamic monster after the patrolling one so its tile also avoids the other monster.

    **`DynamicMonsterTest.java`** — new tests covering 3-ahead targeting for all directions, bounds clamping, single orthogonal step, axis priority, hold-on-target, never-leaves-grid over a full sweep, spawn rule enforcement, determinism, controller death/respawn integration, and that an absent dynamic monster leaves normal movement untouched. No existing test files were modified.

    You can run it with `java -cp build Main` (after compiling the `.java` sources), or via your IDE's JUnit runner to see all 27 tests green.

    The new Dynamic (chasing) Monster is fully implemented, integrated, and verified.

    ## Summary of changes

    **New backend model — `DynamicMonster.java`** (no `java.awt`, fully unit-testable):
    - Hunts the tile **3 squares ahead of the snake's head along its current facing direction**, recomputed on **every** move ([`predictedTarget`](DynamicMonster.java:126) + [`advance`](DynamicMonster.java:145)).
    - **Out-of-bounds handling**: the projected target is clamped into `[0, gridSize-1]` on both axes, and per-axis bounds guards keep the monster itself on the grid at all times.
    - **One orthogonal tile per step, never diagonal** — closes the larger Manhattan axis gap first (deterministic tie-break on X).
    - **Its own speed slower than the snake**: `DEFAULT_DYNAMIC_TICK_MILLIS = 280` vs the snake's 200.
    - **Spawn rules** ([`respawn`](DynamicMonster.java:223)): strictly >3 Chebyshev tiles from every snake segment, never on an apple/pineapple, never on the other (patrolling) monster, always inside the grid; a new random valid tile is selected after every death.

    **`GameState.java`**: added a null-guarded `dynamicMonster` field with [`getDynamicMonster()`](GameState.java:110)/[`setDynamicMonster(...)`](GameState.java:119).

    **`MovementController.java`**: added only isolated, null-guarded blocks — independent cadence accumulator, chase step + lethal-touch collision (contact with any snake point triggers the shared full reset back to default), and respawn in [`triggerDeathReset()`](MovementController.java). Existing snake/patrolling-monster movement logic was not modified.

    **`GamePanel.java`**: renders it as an **orange** triangle ([`drawDynamicMonster`](GamePanel.java:214)).

    **`Main.java`**: spawns the dynamic monster after the patrolling one so its tile also avoids the other monster.

    **`DynamicMonsterTest.java`**: 12 new tests (3-ahead targeting for all directions, bounds clamping, single orthogonal step, axis priority, hold-on-target, never-leaves-grid sweep, spawn-rule enforcement, seed determinism, controller death/respawn integration, and unaffected behavior when absent). No existing test files were modified.

    ## Verification
    Compiled cleanly and ran the entire suite: **27/27 tests pass** — the 15 pre-existing tests plus the 12 new ones. Temporary build artifacts were removed.


---
Prompt 9: Diff +430 -52"Create a title screen for the snake game. The title should be called Portal Snake and include a start button that, when clicked, switches from title screen to game. Explain that the user needs to collect 20 apples to win(this is a variable that will change) for now, that text is juts a placeholder for future win conditions. Explain and display how to move using the arrow keys. Explain that the objective is to colllect apples while avaoiding the two monsters. explain that pinapple gives a 2x speed boost for 5 seconds. The game, snake or monster should not start running whilst the title screen is displying. Clicking Start should display the board, but gameplay should wait until the first valid arrow key is pressed. Make sure the arrow keys work right after the user clicks start. Use a colour scheme that complements the existing green game board. Preserve all existing gameplay mechanics and JUnit tests. Include a elapsed timer ( in MM:SS format) that starts when the user moves the snake. it should reset whenever the snake dies and start again when the snake begins to move. Keep the title screen separate from the gameplay screen so that adding win and loss screens later is straightforward. Keep the same window when transitioning from the title screen to gameplay, rather than opening a new one."



    `GamePanel.java` is rewritten with the gated start, focus-safe key bindings, and resettable MM:SS clock. Now I'll create `TitlePanel.java` — a self-contained title/how-to-play screen that complements the green board, uses the same shape/color vocabulary as the actual game (so the "two monsters," apple, and pineapple are explained visually), keeps the win target as a variable, and fires an `onStart` callback. It runs no timers and holds no game logic.



The Portal Snake title screen is implemented, everything compiles cleanly, and all 27 existing JUnit tests pass unchanged.

    ## What was built

    **New [`TitlePanel.java`](Portal-Snake/TitlePanel.java)** — a self-contained menu screen:
    - **"PORTAL SNAKE"** two-tone wordmark (green + purple, echoing the snake head).
    - **START** button whose click runs a callback to reveal the board.
    - **How to Play** card explaining the objective — collect apples, dodge the two monsters — plus the placeholder win target `APPLES_TO_WIN = 20` (a clearly-marked variable for future win conditions), and the **pineapple = 2× speed for 5 seconds** rule.
    - **On-screen arrow-key diagram** (↑ / ← ↓ → keycaps) with text explaining you steer with the arrow keys and can only turn, never reverse.
    - **Legend** card mapping each on-board color/shape (snake, apple, pineapple, chaser monster, patrol monster) to its meaning.
    - **Forest-green gradient** palette with green/purple accents chosen to complement the existing `#4c9a45`/`#438a3d` board.

    **[`Main.java`](Portal-Snake/Main.java)** — hosts the title and the game as two cards of a single `CardLayout` in **one `JFrame`**. Clicking Start calls `cards.show(..., GAME_CARD)` then `panel.startGame()`, so the window is preserved and win/loss screens can be added later as extra cards.

    **[`GamePanel.java`](Portal-Snake/GamePanel.java)** — gameplay is now gated:
    - The tick timer and arrow-key bindings are dormant until [`startGame()``](Portal-Snake/GamePanel.java:104); the snake, monsters, and clock are all frozen on the title screen.
    - Arrow keys use **`WHEN_IN_FOCUSED_WINDOW` key bindings** (installed only at start), so they respond immediately after clicking Start even though focus was on the button — focus is also pulled to the board. The board appears but the snake stays idle until the **first arrow-key press** (existing controller behavior).
    - Added an **MM:SS elapsed timer** drawn top-right. It starts when the snake begins moving (`runStartNanos` set on first move) and resets to `00:00` whenever a death stops the controller, restarting fresh on the next move.

    **Verification:** `javac *.java` compiles all sources including the new files; the JUnit console runner reports **27 tests, 0 failures** across `GameStateTest`, `FoodBoardTest`, `MonsterTest`, and `DynamicMonsterTest`. No backend movement rules or existing tests were modified.

    Run with: `javac *.java && java Main`.


    Added a "Portal Snake" title screen with a Start button that transitions to gameplay in the SAME window, while preserving all mechanics and tests.

    New file TitlePanel.java (self-contained menu): two-tone PORTAL SNAKE wordmark, a START button, a "How to Play" card explaining the objective (collect apples, avoid the two monsters), the placeholder win target (APPLES_TO_WIN = 20, a clearly-marked variable for future win conditions), and the pineapple 2x-speed-for-5-seconds rule; an on-screen arrow-key diagram plus text on how to move; and a color/shape Legend. Uses a forest-green gradient palette with green/purple accents that complement the existing green checkerboard.

    Main.java: hosts TitlePanel and GamePanel as two cards in one JFrame via CardLayout (window preserved; win/loss screens can be added as extra cards later). Clicking Start shows the game card and calls panel.startGame().

    GamePanel.java: gameplay is gated until startGame() — the tick timer and arrow-key bindings are dormant on the title screen, so the snake and both monsters stay frozen. On Start it installs WHEN_IN_FOCUSED_WINDOW arrow-key bindings and requests focus, so the arrows work immediately after the click while the snake still waits for the first valid arrow press (existing controller idle behavior). Added an MM:SS elapsed clock (top-right) that starts when the snake first moves and resets to 00:00 on every death, restarting fresh on the next move.

    Verification: `javac *.java` compiles cleanly (GamePanel.class, TitlePanel.class, Main.class produced), and the JUnit console runner reports 27 tests / 0 failures across GameStateTest, FoodBoardTest, MonsterTest, and DynamicMonsterTest. No backend rules or existing tests were changed.

    Run: cd Portal-Snake && javac *.java && java Main


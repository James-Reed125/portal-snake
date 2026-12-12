James Reed
Extra Feature - Traversal Portals. Portals will be randomly placed around the grid, when a snake's head enters one, it will appear out of another randomly selected portal, The portal it entered will then disappear and be replaced with another portal in a new location. The portals will add a unique twist to the game that will make every round different due to the random locations of the portals. Additionally the portals require quicker reactions as the user doesn't know what portal they will come out of. This adds complexity in terms of generating and deleting portals (the number of portals remain constant) while the user is playing and teleporting the snake. I plan on testing this feature both visually (through seeing the portal, appear, disappear and showing the snake travel) and through JUnit testing to ensure that the portals do not appear on occupied or invalid tiles. 


## Decomposition

| #  | Step | Oracle |
|----|------|--------|
| 1  | Build grid and initial starting character | Eyes |
| 2  | Add arrow key movements | Eyes |
| 3  | Collision with walls | Run/Test |
| 4  | Collision with apples/pineapple/counter for apples consumed | Run/Test |
| 5  | Snake growth when apples consumed | Run/Eyes/Test |
| 6  | Add collision with snakes body | Run/Test |
| 7  | Add Moving monster with set pattern | Test/Run/Eyes |
| 8  | Add dynamic chasing monster | Test/Run/Eyes |
| 9  | Title Screen and start button with instructions | Eyes/Run |
| 10 | Add Changing levels | Eyes/Run/Test |
| 11 | Add win condition/screen and Lose condition/screen and restart button | Eyes/Test/Run |
| 12 | Add initial portal and interactions with snake | Test/Eyes/Run |
| 13 | Add dynamic portals and test edgecases | Test/Run |
| 14 | Visual Polishing | Eyes |


## Decision Log Entries
### Entry 1 - Build grid and initial starting character
Prompt : "Edit Main.java and GamePanel.java or make/edit any other files of your choosing to make a grid whos size is a square decided by a variable. make the initial grid size is 15x15. The grid should be a checkered pattern  with two different colors of green that are slighly different shades. Add a character who is two tiles long whos head starts on (4,8)  with cooridinates starting at (0,0). the character also always starts in that position looking to the right. remove the existing ducks and train. Keep backend game states seperate from frontendGUI for future tests."

Result: ACCEPTED Diff: +405 -43
    Created Direction.java Coord.java and SnakeCharacter.java to create the snake character and store its position and the direction it's facing. It edited GamePanel.java and Main.java to render the grid and snake and run it. It also created GameState.java to store the grid.
    
Verified By: java Main.java , Program correctly displayed a 15x15 grid with checkered Green tiles. Also displayed snake as two red tiles in the correct location.

Went Wrong : Nothing

### Entry 2 - Add arrow keys movement
Prompt: "Now I want you to implement the use of the keyboards arrow keys in order to move the snake character the body should follow the heads movement. The character should be continously moving( use a wy for this speed to be adjusted at a later stage) and not be able to leave the grid. the snake can also only turn to its left and right and never a 180 degree turn. Move exactly one tile at a time. the snake should only start moving once after the first key press but after then it keeps moving until stopped(this will be changed later so make it adjustable). Keep movement seperate from GUI for future tests."

Result: ACCEPTED Diff: +312 -17
    Added a method to Direction.java to check whether the direction the user is trying to turn is opposite to their current direction. Created a new class MovementController.java to control the movement and turning of the snake in the backend. Added to SnakeCharacter.java to implement the turning of the head and subsequent moving of the body. Edited GamePanel.java to correctly display the moving snake.

Verified By: java Main.java, The snake moved in the correct direction based on the arrow keys I pressed. Snake stayed continously moving once a key was pressed unless it hit a wall.

Went Wrong : Nothing

### Entry 3 - Collision with walls
Prompt: "I want you to implement the feature that if the snake attempts to move outside the grid then the game resets to the orginial position with the snake not moving until a valid arrow key is pressed. The snake should be reset to its orginal size, position and facing direction regardless of where it collided with the wall. This will later be adjusted to a death screen but for not just set it back to  its original position. keep collision and snake reseting seperate from the GUI for later testing."

Result: ACCEPTED Diff +118 -9
    SnakeCharacter.java got a reset method to reset snake back to its original configuration. MovementController.java had its method tick edited to continuously check if the snake's next step is within the bounds of the grid, if not it resets the snakes position.

Verified By: java Main.java , The snake's collision with the wall seemed consistant with the snake always being reset back to the same original position. Tested with testTopAndSideWallCollisionsReset() , testResetRestoresBodyAndPosition() and testSnakeStaysStationaryAfterCollision() in the GameStateTest class  to confirm that the snakes collision with the walls was correct, the snake reset back to its original position after the collision and that the snake stayed stationary after the collision. All three JUnit tests passed

Went Wrong: Nothing

### Entry 4 - Add Moving monster with set pattern
Prompt: "Now I want you to create a moving opponent. You can make thi oppnent blue for now. The compnent should move in a set square pattern. Give it its own speed that is slightly slower to the snake and independent of the snakes speed. Its square pattern is constant with every game but it can spawn anywhere on that grid as long as it is further than 3 squares from the snake and does not spawn on a apple or pinapple. if the opponent touches any part of the snake the snake dies. Reuse your existing collision reset mechanism and restore the monster to its starting position. The monstor must stay within the grade. Keep monster movement and collision logic independent of Swing. Do not modify previously written JUnit tests."

Result: Initially ACCEPTED Diff +387 -177 then reverted.
    The result did not include the fixed square pattern that I mentioned but rather a different one every game. I added the following prompt to fix it. 

Prompt: "I want the patrol to be a fixed square with the 4 corners being (3,3) , (12,3), (12,12), (3,12). The monstor randomly spawns on the perimeter but the patrol route stays constand indepedent of the spawn location. Every time the snake dies, the monster selects a new valid random starting position along that route. All previous spawning rstrictions still apply. and existing JUnit tests must remain unchanged."

Result: ACCEPTED Diff +334 -6
    Made Monster.java that creates the monster and its loop. Edited MovementController.java to set the monster's speed and movement as well as set a valid spawn location. Edited GamePanel.java to display the monster

Verified By: java Main.java, Monster followed the fixed square pattern. Successfully reset to new location when snake died. Collision with snake was successfull in causing the snake to reset. MonsterTest.java: ran JUnit tests to check testRouteIndependentOfSpawn(), testMonsterTouchResetsSnakeAndRespawnsMonster(), testWallDeathRespawnsMonsterToValidTile(), testLoopIsTheFixedPerimeter(), testAdvanceWalksConstantRouteAndWraps() and testSpawnRespectsDistanceAndFood(). All tests passed sucessfully.

Went Wrong: Initial prompt didnt specify the fixed sqaure pattern enough. Second prompt helped fix that issue.

### Entry 5 - Add dynamic chasing monster
Prompt: "Create a new Dynamic Monster that targets three tiles ahead of the snake's head based on its current looking direcetion. Recalcalculate this target every time this monster moves. Make sure to handle cases where the predited target is outside of the grid. move one tile at a time, alwasy vertically or harizontally, never diagonal. Give it its own speed that is slower than the snakes moving speed. SPawn atelast 3 tiles away from the monster and never ontop of any fruit , the other monster or outside the grid. Select a new spawn location after every death. This monster should be orange. if it makes contact with any point of the snakes body then the snake dies and resets back to default. Keep logic seperate from the GUI. Do not odify existing movement or JUnit Tests."

Result: ACCEPTED Diff +435 -9
    Created DynamicMonster.java to make a new monster that always tracks 3 tiles in front of the snake and in the direction the snake is facing. Edited MovementController.java to control the movement of the monster, calls a full board reset when the monster makes contact with the snake.

Verified By: java Main.java: The monster appeared as its own color, chased the snake in accordence with the rules and did not leave the grid. Full board reset when it made contact with the snake. Tested with JUnit tests to check if the monster's predicted target was correct and both the monster and snake never left the grid, the monster and snake reset accordingly when the snake died, and that the monster respawns correctly. All 12 JUnit tests passed.

Went Wrong: Nothing

### Entry 6 - Title Screen and start button with instructions
Prompt: "Create a title screen for the snake game. The title should be called Portal Snake and include a start button that, when clicked, switches from title screen to game. Explain that the user needs to collect 20 apples to win(this is a variable that will change) for now, that text is juts a placeholder for future win conditions. Explain and display how to move using the arrow keys. Explain that the objective is to colllect apples while avaoiding the two monsters. explain that pinapple gives a 2x speed boost for 5 seconds. The game, snake or monster should not start running whilst the title screen is displying. Clicking Start should display the board, but gameplay should wait until the first valid arrow key is pressed. Make sure the arrow keys work right after the user clicks start. Use a colour scheme that complements the existing green game board. Preserve all existing gameplay mechanics and JUnit tests. Include a elapsed timer ( in MM:SS format) that starts when the user moves the snake. it should reset whenever the snake dies and start again when the snake begins to move. Keep the title screen separate from the gameplay screen so that adding win and loss screens later is straightforward. Keep the same window when transitioning from the title screen to gameplay, rather than opening a new one."

Result: ACCEPTED Diff 
    Created TitlePanel.java to display the Title screen aswell as instructions and a key. Also crated a start button that takes the user to the game. It waits for the users input before moving Edited GamePanel.java to add a timer that counts how long an attempt is before the snake dies.

Verified By : Run java Main.java, Screen comtainsed all the required information. Start button correctly took the user to the game without strting the prorgram.

Went Wrong: Nothing

### Entry 7 - Adding Levels
Prompt: "Add the feature that the game launches in fullscreen. We are going to add 3 levels with each level increasing in difficulty. The grid size should decrease in between each level. The snake should require 10 apples to get to the next levels. Once on the third level, stay keeping track of apples, i will have a win condition later. tehre should be different variables for the number of pples required for each level for later adjustments. Reset the snakes  size, position and direction when entering a new level. Increase the snakesand monsters base movement speed with each level. You can adjust their speeds to start slower/easier than they currently are. Adjust the snake and monster's spawn positions and patrol routes to accommodate smaller grids. Regenerate food in valid locations when transitioning between levels. Preserve the total elapsed time across levels. Display the current level and apple progress. Do not modify previously written JUnit tests."

Result: ACCEPTED Diff
Verified By: Run java Main.java. All three levels load with the new board artwork.

Went Wrong: Nothing

### Entry 8 - Visual Polishing (Graphics2D artwork)
Prompt: "Use Graphics2D to draw artwork for all characters in the game. Give the snake a head with eyes that face its current direction. Make the body visually consistent with the head. Replace the red circles with an apple drawing. Replace the yellow squares with a pineapple drawing. Give the blue patrolling monster a distinct monster appearance. Give the orange chasing monster a distinct appearance as well. Make the portals recognizable. Animate the snake and the patrolling monster; change their appearance based on movement direction. Update the legend to match the new artwork and explain how the portals work. Maintain a consistent visual style across the title, gameplay, victory and death screens. Do not change gameplay logic or existing JUnit tests."

Result: ACCEPTED Diff
    Created Art.java, a shared pure-Graphics2D sprite renderer (no image files) with one
    palette and one drawing routine per entity: snake head (rounded, direction-facing
    eyes + flicking tongue) and matching body segments, an apple, a pineapple with a
    leaf crown, the blue horned patrolling monster, the orange spiky chasing monster
    (angry brows + fangs), and a glowing teal vortex portal. Creatures are drawn
    facing RIGHT and rotated to the movement direction so square bodies stay
    grid-aligned while faces point where they move. GamePanel now paints every entity
    through Art, adds a fast repaint-only Timer (~25 fps) to phase the bob/flick/swirl
    animations off the game tick, and tracks each monster's previous tile to derive its
    facing (the backend exposes no facing direction). TitlePanel's legend swatches are
    replaced with the real Art sprites and a portal row, and the instructions card
    gains a portal explanation (head teleports to a different portal, used portal
    relocates). EndPanel shows a large Art mascot (snake head on a win, chaser on a
    loss) so all four screens share one visual style.

Verified By: Compiled all sources with javac (0 errors) and ran the full JUnit suite via
    lib/junit-platform-console-standalone: 60 tests found, 60 successful, 0 failed.
    No backend class or test file was modified, so gameplay logic is unchanged.

Went Wrong: Initial Art.java draft had type errors (duplicate APPLE constant, invalid
    4-arg RadialGradientPaint, double BasicStroke widths, clipOval on Graphics2D); all
    fixed (KIND_* renames, 6-arg radial paints, float casts, Ellipse2D clips).

James Reed
Extra Feature - Traversal Portals. Portals will be randomly placed around the grid, when a snake's head enters one, it will appear out of another randomly selected portal, The portal it entered will then disappear and be replaced with another portal in a new location. The portals will add a unique twist to the game that will make every round different due to the random locations of the portals. Additionally the portals require quicker reactions as the user doesn't know what portal they will come out of. This adds complexity in terms of generating and deleting portals (the number of portals remains constant) while the user is playing and teleporting the snake. I plan on testing this feature both visually (through seeing the portal, appear, disappear and showing the snake travel) and through JUnit testing to ensure that the portals do not appear on occupied or invalid tiles. 


## Decomposition

| #  | Step | Oracle |
|----|------|--------|
| 1  | Build grid and initial starting character | Eyes |
| 2  | Add arrow key movements | Eyes |
| 3  | Collision with walls | Run/Test |
| 4  | Collision with apples/pineapple/counter for apples consumed | Run/Test |
| 5  | Snake growth when apples consumed | Run/Eyes/Test |
| 6  | Add collision with snake's body | Run/Test |
| 7  | Add Moving monster with set pattern | Test/Run/Eyes |
| 8  | Add dynamic chasing monster | Test/Run/Eyes |
| 9  | Title Screen and start button with instructions | Eyes/Run |
| 10 | Add Changing levels | Eyes/Run/Test |
| 11 | Add win condition/screen and Lose condition/screen and restart button | Eyes/Test/Run |
| 12 | Add initial portal and interactions with snake | Test/Eyes/Run |
| 13 | Add dynamic portals and test edge cases | Test/Run |
| 14 | Visual Polishing | Eyes |


## Grader Tour

| Requirement | Where to see it |
|-------------|-----------------|
| Two kinds of opponents | Blue patrol monster on all 3 levels. An orange dynamic chasing monster on levels 2 and 3|
| Three kinds of interactive objects | Apples, pineapples and walls on all three levels. Apples are the win condition, pinapple increases speed and walls kill the snake if the snake runs into it|
| Three stages | Each level decreases grid size, Collect 10 apples (or Press N) get to the next level|
| Animation | The snake and blue patrol monster have eyes that change position based on the direction they are travelling |
| Twist | 3 portals on every level, enter one to randomly teleport to one of the other two portals. Once teh snake has teleported, the entry portal disappears and a new portal appears in a random valid location|


## Decision Log Entries
### Entry 1 - Build grid and initial starting character
Prompt : "Edit Main.java and GamePanel.java or make/edit any other files of your choosing to make a grid whos size is a square decided by a variable. make the initial grid size is 15x15. The grid should be a checkered pattern  with two different colors of green that are slighly different shades. Add a character who is two tiles long whos head starts on (4,8)  with cooridinates starting at (0,0). the character also always starts in that position looking to the right. remove the existing ducks and train. Keep backend game states seperate from frontendGUI for future tests."

Result: ACCEPTED Diff: +405 -43
    Created Direction.java, Coord.java and SnakeCharacter.java to create the snake character and store its position and the direction it's facing. It edited GamePanel.java and Main.java to render the grid and snake and run it. It also created GameState.java to store the grid.
    
Verified By: java Main.java , Program correctly displayed a 15x15 grid with checkered green tiles. Also displayed snake as two red tiles in the correct location.

Went Wrong : Nothing

### Entry 2 - Add arrow keys movement
Prompt: "Now I want you to implement the use of the keyboards arrow keys in order to move the snake character the body should follow the heads movement. The character should be continuously moving( use a wy for this speed to be adjusted at a later stage) and not be able to leave the grid. the snake can also only turn to its left and right and never a 180 degree turn. Move exactly one tile at a time. the snake should only start moving once after the first key press but after then it keeps moving until stopped(this will be changed later so make it adjustable). Keep movement seperate from GUI for future tests."

Result: ACCEPTED Diff: +312 -17
    Added a method to Direction.java to check whether the direction the user is trying to turn is opposite to their current direction. Created a new class MovementController.java to control the movement and turning of the snake in the backend. Added to SnakeCharacter.java to implement the turning of the head and subsequent moving of the body. Edited GamePanel.java to correctly display the moving snake.

Verified By: java Main.java, The snake moved in the correct direction based on the arrow keys I pressed. Snake stayed continuously moving once a key was pressed unless it hit a wall. Snake was not allowed to reverse direction

Went Wrong : Nothing

### Entry 3 - Collision with walls
Prompt: "I want you to implement the feature that if the snake attempts to move outside the grid then the game resets to the orginial position with the snake not moving until a valid arrow key is pressed. The snake should be reset to its orginal size, position and facing direction regardless of where it collided with the wall. This will later be adjusted to a death screen but for not just set it back to  its original position. keep collision and snake reseting seperate from the GUI for later testing."

Result: ACCEPTED Diff +118 -9
    SnakeCharacter.java got a reset method to reset snake back to its original configuration. MovementController.java had its method tick edited to continuously check if the snake's next step is within the bounds of the grid, if not it resets the snake's position.

Verified By: java Main.java , The snake's collision with the wall seemed consistent with the snake always being reset back to the same original position. Tested with testTopAndSideWallCollisionsReset() , testResetRestoresBodyAndPosition() and testSnakeStaysStationaryAfterCollision() in the GameStateTest class  to confirm that the snake's collision with the walls was correct, the snake reset back to its original position after the collision and that the snake stayed stationary after the collision. All three JUnit tests passed

Went Wrong: Nothing

### Entry 4 - Add Moving monster with set pattern
Prompt: "Now I want you to create a moving opponent. You can make thi oppnent blue for now. The compnent should move in a set square pattern. Give it its own speed that is slightly slower to the snake and independent of the snakes speed. Its square pattern is constant with every game but it can spawn anywhere on that grid as long as it is further than 3 squares from the snake and does not spawn on a apple or pinapple. if the opponent touches any part of the snake the snake dies. Reuse your existing collision reset mechanism and restore the monster to its starting position. The monstor must stay within the grade. Keep monster movement and collision logic independent of Swing. Do not modify previously written JUnit tests."

Result: Initially ACCEPTED Diff +387 -177 then reverted and REJECTED.
    The result did not include the fixed square pattern that I mentioned but rather a different one every game. I added the following prompt to fix it. 

Prompt: "I want the patrol to be a fixed square with the 4 corners being (3,3) , (12,3), (12,12), (3,12). The monstor randomly spawns on the perimeter but the patrol route stays constand indepedent of the spawn location. Every time the snake dies, the monster selects a new valid random starting position along that route. All previous spawning rstrictions still apply. and existing JUnit tests must remain unchanged."

Result: ACCEPTED Diff +334 -6
    Made Monster.java that creates the monster and its loop. Edited MovementController.java to set the monster's speed and movement as well as set a valid spawn location. Edited GamePanel.java to display the monster

Verified By: java Main.java, Monster followed the fixed square pattern. Successfully reset to new location when snake died. Collision with snake was successful in causing the snake to reset. MonsterTest.java: ran JUnit tests to check testRouteIndependentOfSpawn(), testMonsterTouchResetsSnakeAndRespawnsMonster(), testWallDeathRespawnsMonsterToValidTile(), testLoopIsTheFixedPerimeter(), testAdvanceWalksConstantRouteAndWraps() and testSpawnRespectsDistanceAndFood(). All tests passed successfully.

Went Wrong: Spec Gap: Initial prompt didn't specify the fixed square pattern enough. Second prompt helped fix that issue.

### Entry 5 - Add dynamic chasing monster
Prompt: "Create a new Dynamic Monster that targets three tiles ahead of the snake's head based on its current looking direcetion. Recalcalculate this target every time this monster moves. Make sure to handle cases where the predited target is outside of the grid. move one tile at a time, alwasy vertically or harizontally, never diagonal. Give it its own speed that is slower than the snakes moving speed. SPawn atelast 3 tiles away from the monster and never ontop of any fruit , the other monster or outside the grid. Select a new spawn location after every death. This monster should be orange. if it makes contact with any point of the snakes body then the snake dies and resets back to default. Keep logic seperate from the GUI. Do not odify existing movement or JUnit Tests."

Result: ACCEPTED Diff +435 -9
    Created DynamicMonster.java to make a new monster that always tracks 3 tiles in front of the snake and in the direction the snake is facing. Edited MovementController.java to control the movement of the monster, calls a full board reset when the monster makes contact with the snake.

Verified By: java Main.java: The monster appeared as its own color, chased the snake in accordance with the rules and did not leave the grid. Full board reset when it made contact with the snake. Tested with JUnit tests to check if the monster's predicted target was correct and both the monster and snake never left the grid, the monster and snake reset accordingly when the snake died, and that the monster respawns correctly. All 12 JUnit tests passed.

Went Wrong: Nothing

### Entry 6 - Title Screen and start button with instructions
Prompt: "Create a title screen for the snake game. The title should be called Portal Snake and include a start button that, when clicked, switches from title screen to game. Explain that the user needs to collect 20 apples to win(this is a variable that will change) for now, that text is juts a placeholder for future win conditions. Explain and display how to move using the arrow keys. Explain that the objective is to colllect apples while avaoiding the two monsters. explain that pinapple gives a 2x speed boost for 5 seconds. The game, snake or monster should not start running whilst the title screen is displying. Clicking Start should display the board, but gameplay should wait until the first valid arrow key is pressed. Make sure the arrow keys work right after the user clicks start. Use a colour scheme that complements the existing green game board. Preserve all existing gameplay mechanics and JUnit tests. Include a elapsed timer ( in MM:SS format) that starts when the user moves the snake. it should reset whenever the snake dies and start again when the snake begins to move. Keep the title screen separate from the gameplay screen so that adding win and loss screens later is straightforward. Keep the same window when transitioning from the title screen to gameplay, rather than opening a new one."

Result: ACCEPTED Diff +501 -30
    Created TitlePanel.java to display the Title screen as well as instructions and a key. Also created a start button that takes the user to the game. It waits for the user's input before moving. Edited GamePanel.java to add a timer that counts how long an attempt is before the snake dies.

Verified By : Run java Main.java, Screen contained all the required information. Start button correctly took the user to the game without starting the program. Timer worked sucessfully as well.

Went Wrong: Nothing

### Entry 7 - Add initial portal and interactions with snake
Prompt: "Create three portals on every level. These portals location should be randomly generated and ensure that they dont spawn on any fruits. They should not be able to spaqn within 2 tiles of any walls to ensure the snake doesnt automatically die after entering a portal. Teleportation happens when a snakes head enters a portal and it randomly appears out of one of the other two portals. The body should follow the snakes head through the portal one tile at a time rather than the whole body teleporting sumlutaniously. make sure the portal that the snake comes out of doesnt automatically teleport the snake again. Portals should work on all three levels. The portals should be brown for now. Generate new portals whenever the snake dies or goes to a new level. Keep the portal logic independent of the GUI for JUnit testing. DO not modify previously written JUnit tests."

Result: ACCEPTED Diff +633 -0. (Including 344 lines of JUnit Tests);
    Created PortalManager.java to randomly create three portals and determine what portal the snake comes out of when its head enters. The snake's body teleports through 1 tile at a time. MovementController.java to check when the snake's head enters a portal. Edited GameState.java so the portal manager exists among the other entities. 

Verified By: Run java Main.java. Portals appeared in valid locations. PortalManagerTest.java contains 15 JUnit tests to check that the portals' spawn location, teleporting(direction and location) and overall functionality is working correctly. All 15 tests passed. Portals visually passed as well. 

Went Wrong: Nothing

### Entry 8 - Add dynamic portals and test edge cases
Prompt: "Now i want you ato add a feature to the portals. when the snake enters a portal, once his body has fully left the portal, that portal disappears and reappears on another valid location. the exit portal should remain in its original location. New portals must not spawn on the snake, monsters, fruit or existing portals. Ensure portals work correctly on all three grid sizes. egenerate portals when restarting the game or progressing to another level. Preserve all existing mechanics and previously written JUnit tests."

Result: ACCEPTED Diff +529 - 54
   Edited PortalManager.java to check when the snake is done teleporting, then adds a newly generated portal whilst removing the one the snake just teleported from. Added to MovementController.java to reset the portals once the snake dies. Added to PortalManagerTest.java to test if portals are generating correctly when the snake has used it. Also checks if the portals are disappearing. Portal count remained constant. 


Verified By: java Main.java, portals appeared to be appearing in valid random locations after teleporting. PortalManagerTest.java checked if portals are generating correctly when the snake has used it. Also checks if the portals are disappearing. All 60 JUnit tests passed. 

Went Wrong: Nothing


## Artwork Sources
All artwork was drawn by Zoo using Graphics2D
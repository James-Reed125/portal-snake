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

Result: ACCPETED Diff +435 -9
    Created DynamicMonster.java to make a new monster that always tracks 3 tiles in front of the snake and in the direction the snake is facing. Edited MovementController.java to control the movement of the monster, calls a full bord reset when the monster makes contact with the snake.

Verified By: java Main.java: The monster appeared as its own color, chased the snake in occordence with the rules and did nit leave the grid. Full Board reset when it made contact with the snake. Tested with JUnit tests in DynamicMonsterTests.java with the methods testPredictedTargetIsThreeAhead(), testPredictedTargetClampedToBounds(), testAdvanceMovesSingleOrthogonalStep(), testAdvanceAxisPriority(), testAdvanceHoldsOnTarget(), testChaseNeverLeavesGrid(), testSpawnHonorsAllRules(), testSpawnWithNoOtherMonster(), testSpawnDeterministicForSeed(), testDynamicTouchResetsSnakeAndRespawns(), testWallDeathRespawnsDynamicMonster() and testControllerWithoutDynamicMonsterIsUnaffected() to test what their names say.

Went Wrong: Nothing
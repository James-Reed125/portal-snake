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
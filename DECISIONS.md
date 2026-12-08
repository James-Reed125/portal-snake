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

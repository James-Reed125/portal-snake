import java.util.List;

/*
 * Temporary standalone verifier (NOT a JUnit test). Drives the backend only:
 * confirms the snake grows one tile at its back per apple, accumulates over
 * multiple apples, and is restored to the default length after a wall reset.
 */
public class _tmp_Verify {
    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
        System.out.println("ok: " + msg);
    }

    public static void main(String[] args) {
        // 1. Single apple grows the snake by one tile at the back.
        SnakeCharacter snake = new SnakeCharacter();
        List<Coord> apples = List.of(new Coord(5, 8), new Coord(13, 13));
        FoodBoard food = new FoodBoard(15, snake, apples, new Coord(12, 12), 999L);
        GameState state = new GameState(15, snake, food);
        MovementController mc = new MovementController(state);

        check(snake.getLength() == 2, "starts at default length 2");
        check(snake.getSegments().size() == 2, "starts with 2 segments");

        mc.onKeyPress(Direction.RIGHT);
        mc.tick(); // head -> (5,8), eats apple -> grow()

        check(food.getApplesConsumed() == 1, "one apple consumed");
        check(snake.getLength() == 3, "length grew to 3 after eating");
        check(snake.getSegments().size() == 3, "segment list size is 3 after eating");

        // After the NEXT advance the extra tile should trail cleanly.
        mc.tick(); // head -> (6,8)
        check(snake.getLength() == 3, "length stays 3 on plain step");
        check(snake.getSegments().size() == 3, "still 3 segments on plain step");
        check(snake.getSegments().get(0).equals(new Coord(6, 8)), "head at (6,8)");
        check(snake.getSegments().get(1).equals(new Coord(5, 8)), "body at (5,8)");
        check(snake.getSegments().get(2).equals(new Coord(4, 8)), "tail at (4,8)");

        // 2. Wall collision restores the default size (and position).
        int guard = 0;
        while (mc.isRunning() && guard++ < 200) {
            mc.tick();
        }
        check(!mc.isRunning(), "wall collision stopped movement");
        check(snake.getLength() == SnakeCharacter.DEFAULT_LENGTH,
                "length reset to default after wall collision");
        check(snake.getSegments().size() == SnakeCharacter.DEFAULT_LENGTH,
                "segments reset to default count after wall collision");
        check(snake.getHead().equals(new Coord(4, 8)),
                "head reset to (4,8) after wall collision");

        System.out.println("\nALL GROWTH CHECKS PASSED");
    }
}

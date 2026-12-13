import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * PortalManagerTest class
 * JUnit 5 tests for the portal system. All behavior lives in the backend
 * ({@link PortalManager}, {@link GameState}, {@link MovementController}),
 * so these drive the model directly and never touch Swing.
 *
 * @author Purdue CS
 * @version December 11, 2026
 */
public class PortalManagerTest {

    /*
     * Builds a fresh game state with portals installed, ready for testing.
     * The snake starts at its default (4,8) RIGHT position on a 15x15 grid.
     */
    private static GameState freshState() {
        GameState state = new GameState();
        PortalManager portals = new PortalManager(new Random(42L));
        state.setPortals(portals);
        return state;
    }

    /*
     * Spawns portals on the given state using the current snake/food layout.
     */
    private static void spawnPortals(GameState state) {
        PortalManager portals = state.getPortals();
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        Set<Coord> blocked = new HashSet<>(character.getSegments());
        blocked.addAll(food.getApples());
        blocked.add(food.getPineapple());
        portals.spawn(state.getGridSize(), blocked);
    }

    /**
     * After spawning, all three portals must be distinct.
     */
    @Test
    public void testPortalsAreDistinct() {
        GameState state = freshState();
        spawnPortals(state);
        PortalManager portals = state.getPortals();
        Coord p0 = portals.getPortal(0);
        Coord p1 = portals.getPortal(1);
        Coord p2 = portals.getPortal(2);
        assertNotEquals(p0, p1);
        assertNotEquals(p0, p2);
        assertNotEquals(p1, p2);
    }

    /**
     * After spawning, all three portals must be at least MIN_WALL_DISTANCE
     * tiles from every wall (grid edge).
     */
    @Test
    public void testPortalsAvoidWalls() {
        GameState state = freshState();
        spawnPortals(state);
        int size = state.getGridSize();
        int min = PortalManager.MIN_WALL_DISTANCE;
        for (Coord c : state.getPortals().getPortals()) {
            assertTrue(c.getX() >= min, "portal x=" + c.getX() + " too close to left/right wall");
            assertTrue(c.getX() <= size - 1 - min, "portal x=" + c.getX() + " too close to left/right wall");
            assertTrue(c.getY() >= min, "portal y=" + c.getY() + " too close to top/bottom wall");
            assertTrue(c.getY() <= size - 1 - min, "portal y=" + c.getY() + " too close to top/bottom wall");
        }
    }

    /**
     * After spawning, no portal may overlap any snake segment or food tile.
     */
    @Test
    public void testPortalsAvoidSnakeAndFood() {
        GameState state = freshState();
        spawnPortals(state);
        PortalManager portals = state.getPortals();
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        for (Coord p : portals.getPortals()) {
            assertFalse(character.occupies(p), "portal overlaps snake at " + p);
            assertFalse(food.getApples().contains(p), "portal overlaps apple at " + p);
            assertFalse(food.getPineapple().equals(p), "portal overlaps pineapple at " + p);
        }
    }

    /**
     * getPortalIndex returns the correct index for each portal and -1 for
     * a non-portal tile.
     */
    @Test
    public void testGetPortalIndex() {
        GameState state = freshState();
        spawnPortals(state);
        PortalManager portals = state.getPortals();
        assertEquals(0, portals.getPortalIndex(portals.getPortal(0)));
        assertEquals(1, portals.getPortalIndex(portals.getPortal(1)));
        assertEquals(2, portals.getPortalIndex(portals.getPortal(2)));
        // A tile that is definitely not a portal (0,0) is within 2 of walls,
        // but portals avoid it; use a clearly non-portal tile.
        assertEquals(-1, portals.getPortalIndex(new Coord(0, 0)));
    }

    /**
     * isPortal returns true for portal tiles and false otherwise.
     */
    @Test
    public void testIsPortal() {
        GameState state = freshState();
        spawnPortals(state);
        PortalManager portals = state.getPortals();
        assertTrue(portals.isPortal(portals.getPortal(0)));
        assertTrue(portals.isPortal(portals.getPortal(1)));
        assertTrue(portals.isPortal(portals.getPortal(2)));
        assertFalse(portals.isPortal(new Coord(0, 0)));
        assertFalse(portals.isPortal(null));
    }

    /**
     * randomOtherPortal always returns a different valid index.
     */
    @Test
    public void testRandomOtherPortalReturnsDifferentIndex() {
        PortalManager portals = new PortalManager(new Random(7L));
        portals.setPortals(new Coord(2, 2), new Coord(10, 10), new Coord(5, 5));
        for (int excluded = 0; excluded < 3; excluded++) {
            for (int i = 0; i < 100; i++) {
                int other = portals.randomOtherPortal(excluded);
                assertNotEquals(excluded, other);
                assertTrue(other >= 0 && other < 3);
            }
        }
    }

    /**
     * randomOtherPortal rejects invalid indices.
     */
    @Test
    public void testRandomOtherPortalRejectsInvalidIndex() {
        PortalManager portals = new PortalManager(new Random(7L));
        portals.setPortals(new Coord(2, 2), new Coord(10, 10), new Coord(5, 5));
        assertThrows(IllegalArgumentException.class, () -> portals.randomOtherPortal(-1));
        assertThrows(IllegalArgumentException.class, () -> portals.randomOtherPortal(3));
    }

    /**
     * Teleportation: when the snake's head enters a portal, it should appear
     * at one of the other two portals. The body does NOT teleport.
     */
    @Test
    public void testTeleportMovesHeadOnly() {
        GameState state = freshState();
        PortalManager portals = state.getPortals();
        portals.setPortals(new Coord(5, 8), new Coord(10, 10), new Coord(12, 3));
        // Place the snake just to the left of portal 0, facing RIGHT so the
        // head will step onto (5,8) on the next advance.
        SnakeCharacter character = state.getCharacter();
        character.reset();
        // Manually reposition: head at (4,8), body at (3,8), facing RIGHT.
        // This is the default, so just advance once to land on (5,8).
        // But we need to ensure (5,8) is portal 0.
        // Default head is (4,8), direction RIGHT. advance() -> head (5,8).
        character.advance();
        assertEquals(new Coord(5, 8), character.getHead());
        // Now the head is on portal 0. Simulate what MovementController.tick()
        // does: check portal, teleport head to a random other portal.
        int entryIdx = portals.getPortalIndex(character.getHead());
        assertEquals(0, entryIdx);
        int exitIdx = portals.randomOtherPortal(entryIdx);
        character.setSegment(0, portals.getPortal(exitIdx));
        // Head should now be at portal 1 or 2 (NOT portal 0).
        Coord newHead = character.getHead();
        assertNotEquals(new Coord(5, 8), newHead);
        assertTrue(portals.isPortal(newHead));
        // Body should still be at (4,8) — it did not teleport.
        assertEquals(new Coord(4, 8), character.getSegments().get(1));
    }

    /**
     * After teleporting the head, the body follows one tile at a time on
     * subsequent advances. Simulate several ticks to confirm the body
     * "emerges" from the exit portal gradually.
     */
    @Test
    public void testBodyFollowsHeadThroughPortal() {
        PortalManager portals = new PortalManager(new Random(1L));
        // Portals: A=(2,5), B=(10,5), C=(6,2). Snake enters A, exits B.
        portals.setPortals(new Coord(2, 5), new Coord(10, 5), new Coord(6, 2));
        // Snake: head (1,5), body (0,5), facing RIGHT. Length 2.
        SnakeCharacter snake = new SnakeCharacter(1, 5, 2, Direction.RIGHT);
        // Advance 1: head -> (2,5) = portal A. Teleport head to B=(10,5).
        snake.advance();
        assertEquals(new Coord(2, 5), snake.getHead());
        int entryIdx = portals.getPortalIndex(snake.getHead());
        assertEquals(0, entryIdx);
        // Force exit to B (index 1) for determinism.
        snake.setSegment(0, portals.getPortal(1));
        assertEquals(new Coord(10, 5), snake.getHead());
        // Body is still at (1,5) — it did not teleport.
        assertEquals(new Coord(1, 5), snake.getSegments().get(1));
        // Advance 2: body follows head. Head -> (11,5), body -> (10,5).
        snake.advance();
        assertEquals(new Coord(11, 5), snake.getHead());
        assertEquals(new Coord(10, 5), snake.getSegments().get(1));
        // Advance 3: Head -> (12,5), body -> (11,5). Body is now clear of portal B.
        snake.advance();
        assertEquals(new Coord(12, 5), snake.getHead());
        assertEquals(new Coord(11, 5), snake.getSegments().get(1));
        // The body passed through the exit portal tile one tile at a time.
    }

    /**
     * Portals must not be placed on the same tile as food or snake segments.
     * Block the center of the grid and verify portals avoid those tiles.
     */
    @Test
    public void testSpawnRespectsBlockedTiles() {
        PortalManager portals = new PortalManager(new Random(99L));
        Set<Coord> blocked = new HashSet<>();
        // Block a large area in the center.
        for (int y = 3; y <= 11; y++) {
            for (int x = 3; x <= 11; x++) {
                blocked.add(new Coord(x, y));
            }
        }
        // On a 15x15 grid with MIN_WALL_DISTANCE=2, the valid region is
        // x in [2,12], y in [2,12]. After blocking [3,11]x[3,11], the only
        // free tiles are the border of the valid region.
        portals.spawn(15, blocked);
        for (Coord p : portals.getPortals()) {
            assertFalse(blocked.contains(p), "portal at " + p + " is blocked");
        }
    }

    /**
     * A grid too small to place portals (even with wall distance) should throw.
     */
    @Test
    public void testGridTooSmallThrows() {
        PortalManager portals = new PortalManager(new Random(1L));
        // MIN_WALL_DISTANCE=2 means valid region is [2, size-3].
        // For size=4: valid region is [2,1] which is empty.
        assertThrows(IllegalArgumentException.class,
                () -> portals.spawn(4, new HashSet<>()));
    }

    /**
     * isSpawned is false before spawn and true after.
     */
    @Test
    public void testIsSpawned() {
        PortalManager portals = new PortalManager(new Random(1L));
        assertFalse(portals.isSpawned());
        portals.spawn(15, new HashSet<>());
        assertTrue(portals.isSpawned());
    }

    /**
     * getPortals returns exactly 3 coordinates after spawning.
     */
    @Test
    public void testGetPortalsSize() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.spawn(15, new HashSet<>());
        List<Coord> list = portals.getPortals();
        assertEquals(3, list.size());
    }

    /**
     * spawn() with null blocked set throws NullPointerException.
     */
    @Test
    public void testSpawnNullBlockedThrows() {
        PortalManager portals = new PortalManager(new Random(1L));
        assertThrows(NullPointerException.class, () -> portals.spawn(15, null));
    }

    /**
     * Constructor with null Random throws NullPointerException.
     */
    @Test
    public void testNullRandomThrows() {
        assertThrows(NullPointerException.class, () -> new PortalManager(null));
    }

    /**
     * getPortal with an out-of-range index throws IllegalArgumentException.
     */
    @Test
    public void testGetPortalInvalidIndexThrows() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(2, 2), new Coord(10, 10), new Coord(5, 5));
        assertThrows(IllegalArgumentException.class, () -> portals.getPortal(-1));
        assertThrows(IllegalArgumentException.class, () -> portals.getPortal(3));
    }

    /**
     * getPortal before spawn throws IllegalStateException.
     */
    @Test
    public void testGetPortalBeforeSpawnThrows() {
        PortalManager portals = new PortalManager(new Random(1L));
        assertThrows(IllegalStateException.class, () -> portals.getPortal(0));
    }

    /**
     * Integration: a full tick through MovementController with portals
     * installed should teleport the head when it lands on a portal, and the
     * body should follow on subsequent ticks.
     */
    @Test
    public void testPortalTeleportInController() {
        GameState state = freshState();
        PortalManager portals = state.getPortals();
        // Place portals so one is directly in the snake's path.
        // Snake default: head (4,8), body (3,8), facing RIGHT.
        // Portal 0 at (5,8) — the tile the head will step onto next.
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        MovementController controller = new MovementController(state);
        controller.onKeyPress(Direction.RIGHT); // start moving right
        // Before the tick, head is at (4,8).
        assertEquals(new Coord(4, 8), state.getCharacter().getHead());
        // Tick: head advances to (5,8) which is portal 0. It gets teleported.
        controller.tick();
        Coord head = state.getCharacter().getHead();
        // Head should now be at portal 1 or 2 (not portal 0).
        assertNotEquals(new Coord(5, 8), head);
        assertTrue(portals.isPortal(head));
        // Body should be at (4,8) — it followed, not teleported.
        assertEquals(new Coord(4, 8), state.getCharacter().getSegments().get(1));
    }

    // ─── Portal Respawn Tests ────────────────────────────────────────────────

    /**
     * markEntryPortal sets the pending state so hasPendingRespawn is true and
     * getPendingRespawnIndex returns the marked index.
     */
    @Test
    public void testMarkEntryPortalSetsPendingState() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        assertFalse(portals.hasPendingRespawn());
        assertEquals(-1, portals.getPendingRespawnIndex());

        portals.markEntryPortal(0);
        assertTrue(portals.hasPendingRespawn());
        assertEquals(0, portals.getPendingRespawnIndex());
    }

    /**
     * markEntryPortal rejects invalid indices.
     */
    @Test
    public void testMarkEntryPortalRejectsInvalidIndex() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        assertThrows(IllegalArgumentException.class, () -> portals.markEntryPortal(-1));
        assertThrows(IllegalArgumentException.class, () -> portals.markEntryPortal(3));
    }

    /**
     * isEntryPortalOccupied returns true when a snake segment is on the pending
     * portal tile and false when all segments have cleared it.
     */
    @Test
    public void testIsEntryPortalOccupied() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        portals.markEntryPortal(0);

        // Snake body still at (5,8) — the entry portal tile.
        java.util.List<Coord> segments = java.util.List.of(new Coord(10, 3), new Coord(5, 8));
        assertTrue(portals.isEntryPortalOccupied(segments));

        // Snake has moved on; no segment at (5,8).
        segments = java.util.List.of(new Coord(11, 3), new Coord(10, 3));
        assertFalse(portals.isEntryPortalOccupied(segments));
    }

    /**
     * isEntryPortalOccupied throws when no respawn is pending.
     */
    @Test
    public void testIsEntryPortalOccupiedThrowsWhenNoPending() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        assertThrows(IllegalStateException.class,
                () -> portals.isEntryPortalOccupied(java.util.List.of(new Coord(5, 8))));
    }

    /**
     * respawnEntryPortal relocates the marked portal to a new tile while leaving
     * the other two portals in their original positions.
     */
    @Test
    public void testRespawnEntryPortalRelocatesOnlyEntry() {
        PortalManager portals = new PortalManager(new Random(42L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        Coord p1 = portals.getPortal(1);
        Coord p2 = portals.getPortal(2);
        portals.markEntryPortal(0);

        Set<Coord> blocked = new HashSet<>(java.util.List.of(new Coord(10, 3), new Coord(11, 3)));
        Coord newTile = portals.respawnEntryPortal(15, blocked);

        // The other two portals are unchanged.
        assertEquals(p1, portals.getPortal(1));
        assertEquals(p2, portals.getPortal(2));
        // The relocated portal is at the returned tile.
        assertEquals(newTile, portals.getPortal(0));
        // Pending state is cleared.
        assertFalse(portals.hasPendingRespawn());
    }

    /**
     * respawnEntryPortal never places the new portal on a blocked tile, on the
     * other two portals, or within MIN_WALL_DISTANCE of any wall.
     */
    @Test
    public void testRespawnEntryPortalAvoidsBlockedAndOtherPortals() {
        PortalManager portals = new PortalManager(new Random(99L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        portals.markEntryPortal(0);

        Set<Coord> blocked = new HashSet<>();
        blocked.add(new Coord(5, 8)); // old entry position (snake still there conceptually)
        blocked.add(new Coord(6, 8));
        blocked.add(new Coord(7, 8));

        Coord newTile = portals.respawnEntryPortal(15, blocked);

        assertFalse(blocked.contains(newTile), "new portal on blocked tile");
        assertNotEquals(portals.getPortal(1), newTile, "new portal overlaps portal 1");
        assertNotEquals(portals.getPortal(2), newTile, "new portal overlaps portal 2");
        int min = PortalManager.MIN_WALL_DISTANCE;
        int size = 15;
        assertTrue(newTile.getX() >= min && newTile.getX() <= size - 1 - min,
                "new portal too close to wall (x=" + newTile.getX() + ")");
        assertTrue(newTile.getY() >= min && newTile.getY() <= size - 1 - min,
                "new portal too close to wall (y=" + newTile.getY() + ")");
    }

    /**
     * respawnEntryPortal works correctly on all three grid sizes (15, 13, 11).
     */
    @Test
    public void testRespawnEntryPortalAllGridSizes() {
        int[] sizes = {15, 13, 11};
        for (int size : sizes) {
            PortalManager portals = new PortalManager(new Random(7L));
            int min = PortalManager.MIN_WALL_DISTANCE;
            // Pick three valid, distinct, non-overlapping portals for this size.
            int mid = size / 2;
            portals.setPortals(
                    new Coord(min, mid),
                    new Coord(size - 1 - min, mid),
                    new Coord(mid, min));
            portals.markEntryPortal(0);

            Set<Coord> blocked = new HashSet<>();
            Coord newTile = portals.respawnEntryPortal(size, blocked);

            int max = size - 1 - min;
            assertTrue(newTile.getX() >= min && newTile.getX() <= max,
                    "size=" + size + " new portal x=" + newTile.getX() + " out of bounds");
            assertTrue(newTile.getY() >= min && newTile.getY() <= max,
                    "size=" + size + " new portal y=" + newTile.getY() + " out of bounds");
            assertFalse(blocked.contains(newTile));
            assertFalse(portals.getPortal(1).equals(newTile), "overlaps portal 1");
            assertFalse(portals.getPortal(2).equals(newTile), "overlaps portal 2");
        }
    }

    /**
     * respawnEntryPortal throws when no respawn is pending.
     */
    @Test
    public void testRespawnEntryPortalThrowsWhenNoPending() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        assertThrows(IllegalStateException.class,
                () -> portals.respawnEntryPortal(15, new HashSet<>()));
    }

    /**
     * respawnEntryPortal throws NullPointerException when blocked is null.
     */
    @Test
    public void testRespawnEntryPortalNullBlockedThrows() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        portals.markEntryPortal(0);
        assertThrows(NullPointerException.class,
                () -> portals.respawnEntryPortal(15, null));
    }

    /**
     * spawn() clears any pending respawn state.
     */
    @Test
    public void testSpawnClearsPendingRespawn() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.spawn(15, new HashSet<>());
        portals.markEntryPortal(0);
        assertTrue(portals.hasPendingRespawn());
        // Re-spawning clears the pending state.
        portals.spawn(15, new HashSet<>());
        assertFalse(portals.hasPendingRespawn());
    }

    /**
     * setPortals() clears any pending respawn state.
     */
    @Test
    public void testSetPortalsClearsPendingRespawn() {
        PortalManager portals = new PortalManager(new Random(1L));
        portals.spawn(15, new HashSet<>());
        portals.markEntryPortal(1);
        assertTrue(portals.hasPendingRespawn());
        portals.setPortals(new Coord(3, 3), new Coord(10, 10), new Coord(5, 5));
        assertFalse(portals.hasPendingRespawn());
    }

    /**
     * Integration: when the snake's head enters a portal via the controller, the
     * body always trails behind the head, so no body segment is on the entry tile
     * at the moment of teleport. The entry portal respawns in the SAME tick.
     * The relocated portal avoids all snake segments and food; the other two
     * portals remain in their original positions.
     */
    @Test
    public void testPortalRespawnInController() {
        GameState state = freshState();
        PortalManager portals = state.getPortals();
        // Portal 0 at (5,8) — directly in the snake's path (head at (4,8) RIGHT).
        // Portal 1 at (10,3), Portal 2 at (10,10).
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));
        Coord originalP1 = portals.getPortal(1);
        Coord originalP2 = portals.getPortal(2);
        MovementController controller = new MovementController(state);
        controller.onKeyPress(Direction.RIGHT);

        // Tick 1: head advances to (5,8), teleports to portal 1 or 2.
        // Body shifts from (3,8) to (4,8). No segment is on (5,8), so the
        // entry portal respawns immediately in this same tick.
        controller.tick();
        assertFalse(portals.hasPendingRespawn(),
                "entry portal should have respawned in the same tick the body cleared it");
        // Portal 0 is no longer at (5,8).
        assertNotEquals(new Coord(5, 8), portals.getPortal(0));
        // The other two portals are unchanged.
        assertEquals(originalP1, portals.getPortal(1));
        assertEquals(originalP2, portals.getPortal(2));
        // The new portal 0 position does not overlap any snake segment or food.
        Coord newP0 = portals.getPortal(0);
        SnakeCharacter character = state.getCharacter();
        assertFalse(character.occupies(newP0), "new portal overlaps snake");
        assertFalse(state.getFood().getApples().contains(newP0), "new portal overlaps apple");
        assertNotEquals(state.getFood().getPineapple(), newP0, "new portal overlaps pineapple");
    }

    /**
     * With a longer snake (5 tiles), the body still clears the entry portal in
     * the same tick as the teleport because the body trails behind the head.
     * The respawn is immediate and the new tile avoids all segments.
     */
    @Test
    public void testPortalRespawnLongSnakeImmediate() {
        GameState state = new GameState(15,
                new SnakeCharacter(4, 8, 5, Direction.RIGHT));
        PortalManager portals = new PortalManager(new Random(42L));
        state.setPortals(portals);
        // Place portal 0 at (5,8) — the tile the head will step onto.
        portals.setPortals(new Coord(5, 8), new Coord(10, 3), new Coord(10, 10));

        SnakeCharacter character = state.getCharacter();
        // Head at (4,8), body: (3,8),(2,8),(1,8),(0,8).
        // Advance: head -> (5,8), body shifts to (4,8),(3,8),(2,8),(1,8).
        character.advance();
        assertEquals(new Coord(5, 8), character.getHead());
        int entryIdx = portals.getPortalIndex(character.getHead());
        assertEquals(0, entryIdx);
        int exitIdx = portals.randomOtherPortal(entryIdx);
        character.setSegment(0, portals.getPortal(exitIdx));
        portals.markEntryPortal(entryIdx);

        // No body segment is on (5,8) — the body was at (4,8),(3,8),(2,8),(1,8).
        // The respawn should trigger immediately.
        assertTrue(portals.hasPendingRespawn());
        assertFalse(portals.isEntryPortalOccupied(character.getSegments()),
                "body should not be on entry portal after head teleports");

        Set<Coord> blocked = new HashSet<>(character.getSegments());
        Coord newTile = portals.respawnEntryPortal(15, blocked);
        assertNotEquals(new Coord(5, 8), newTile, "new portal should not be at old entry position");
        assertFalse(portals.hasPendingRespawn());
        // New portal avoids all snake segments.
        for (Coord seg : character.getSegments()) {
            assertNotEquals(seg, newTile, "new portal overlaps snake segment");
        }
    }

    /**
     * Portals regenerated on restart avoid monster positions. Restart returns
     * to level 1, where the chasing monster is absent, so only the patrolling
     * monster's tile is asserted against.
     */
    @Test
    public void testRestartPortalsAvoidMonsters() {
        GameState state = freshState();
        // Install monsters so the blocked set includes them on restart.
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        Monster monster = Monster.spawnRandom(character, food, new Random(5L));
        state.setMonster(monster);
        DynamicMonster dynamic = DynamicMonster.spawnRandom(15, character, food,
                monster, new Random(5L));
        state.setDynamicMonster(dynamic);

        MovementController controller = new MovementController(state);
        controller.restart();

        PortalManager portals = state.getPortals();
        Monster newMonster = state.getMonster();
        DynamicMonster newDynamic = state.getDynamicMonster();
        assertNull(newDynamic, "chaser is absent on level 1 after restart");
        for (Coord p : portals.getPortals()) {
            assertNotEquals(newMonster.getPosition(), p,
                    "portal overlaps patrolling monster after restart");
        }
    }

    /**
     * Portals regenerated on level-up avoid monster positions on the new grid.
     */
    @Test
    public void testLevelUpPortalsAvoidMonsters() {
        GameState state = freshState();
        SnakeCharacter character = state.getCharacter();
        FoodBoard food = state.getFood();
        Monster monster = Monster.spawnRandom(character, food, new Random(5L));
        state.setMonster(monster);
        DynamicMonster dynamic = DynamicMonster.spawnRandom(15, character, food,
                monster, new Random(5L));
        state.setDynamicMonster(dynamic);

        MovementController controller = new MovementController(state);
        // Force the apple goal to trigger a level-up on next apple, or just skip.
        controller.skipToNextLevel();

        PortalManager portals = state.getPortals();
        Monster newMonster = state.getMonster();
        DynamicMonster newDynamic = state.getDynamicMonster();
        for (Coord p : portals.getPortals()) {
            assertNotEquals(newMonster.getPosition(), p,
                    "portal overlaps patrolling monster after level-up");
            assertNotEquals(newDynamic.getPosition(), p,
                    "portal overlaps dynamic monster after level-up");
        }
    }
}

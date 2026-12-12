import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * PortalManager class
 * Pure backend model for the three teleport portals that appear on every level.
 * Portals are randomly placed on valid tiles (not within
 * {@value #MIN_WALL_DISTANCE} tiles of any wall, not on food or snake tiles,
 * and not overlapping each other).
 *
 * Teleportation rule: when the snake's HEAD lands on a portal, it is moved to
 * a randomly chosen OTHER portal. The body does not teleport; it follows the
 * head one tile per tick via the standard snake-advance mechanism, so the body
 * "emerges" from the exit portal over subsequent ticks. Only the head triggers
 * teleportation, so a body segment passing over a portal has no effect.
 *
 * No java.awt dependencies are used so the portal logic can be unit tested
 * without launching the GUI.
 *
 * @author Purdue CS
 * @version December 11, 2026
 */
public class PortalManager {
    // Number of portals on the board at all times
    public static final int PORTAL_COUNT = 3;
    // Minimum Chebyshev distance from any wall (grid edge) a portal may occupy.
    // Guarantees the snake has room to move after exiting a portal.
    public static final int MIN_WALL_DISTANCE = 2;

    // The three portal positions (null until spawn() is called)
    private final Coord[] portals = new Coord[PORTAL_COUNT];
    // Source of randomness for spawn locations and exit-portal selection
    private final Random random;
    // Index of a portal awaiting relocation after the snake's body cleared it,
    // or -1 when no respawn is pending.
    private int pendingRespawnIndex = -1;

    /**
     * Creates a portal manager with a fresh (unseeded) random source.
     */
    public PortalManager() {
        this(new Random());
    }

    /**
     * Creates a portal manager with a seeded random source so spawns are
     * reproducible in tests.
     *
     * @param random the random source to use
     */
    public PortalManager(Random random) {
        if (random == null) {
            throw new NullPointerException("random must not be null");
        }
        this.random = random;
    }

    /**
     * Randomly places all three portals on valid tiles of the given grid.
     * A valid tile is one that:
     *  - is at least {@value #MIN_WALL_DISTANCE} tiles from every wall,
     *  - is not in the blocked set (food, snake, etc.),
     *  - is not already occupied by another portal.
     *
     * @param gridSize the square grid dimension
     * @param blocked  tiles that must not receive a portal
     * @throws IllegalArgumentException if gridSize is too small to place portals
     * @throws NullPointerException     if blocked is null
     */
    public void spawn(int gridSize, Set<Coord> blocked) {
        pendingRespawnIndex = -1;
        if (blocked == null) {
            throw new NullPointerException("blocked must not be null");
        }
        int min = MIN_WALL_DISTANCE;
        int max = gridSize - 1 - MIN_WALL_DISTANCE;
        if (max < min) {
            throw new IllegalArgumentException(
                    "grid too small for portals with wall distance " + MIN_WALL_DISTANCE);
        }
        List<Coord> candidates = new ArrayList<>();
        for (int y = min; y <= max; y++) {
            for (int x = min; x <= max; x++) {
                Coord c = new Coord(x, y);
                if (!blocked.contains(c)) {
                    candidates.add(c);
                }
            }
        }
        if (candidates.size() < PORTAL_COUNT) {
            throw new IllegalStateException(
                    "not enough free tiles to place " + PORTAL_COUNT + " portals");
        }
        // Shuffle and take the first PORTAL_COUNT distinct positions.
        Collections.shuffle(candidates, random);
        for (int i = 0; i < PORTAL_COUNT; i++) {
            portals[i] = candidates.get(i);
        }
    }

    /**
     * Reports whether the given coordinate is one of the active portals.
     *
     * @param c the coordinate to test
     * @return true if c matches any portal position
     */
    public boolean isPortal(Coord c) {
        return c != null && getPortalIndex(c) >= 0;
    }

    /**
     * Returns the index (0, 1, or 2) of the portal at the given coordinate,
     * or -1 if the coordinate is not a portal.
     *
     * @param c the coordinate to look up
     * @return portal index or -1
     */
    public int getPortalIndex(Coord c) {
        if (c == null) {
            return -1;
        }
        for (int i = 0; i < PORTAL_COUNT; i++) {
            if (portals[i] != null && portals[i].equals(c)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns a randomly chosen portal index that is different from the given
     * one. Used to pick the exit portal when the head enters a portal.
     *
     * @param index the portal index to exclude
     * @return a different portal index (0..2)
     * @throws IllegalArgumentException if index is not 0, 1, or 2
     */
    public int randomOtherPortal(int index) {
        if (index < 0 || index >= PORTAL_COUNT) {
            throw new IllegalArgumentException("index must be 0, 1, or 2");
        }
        int other;
        do {
            other = random.nextInt(PORTAL_COUNT);
        } while (other == index);
        return other;
    }

    /**
     * @param index portal index (0, 1, or 2)
     * @return the coordinate of that portal
     * @throws IllegalArgumentException if index is out of range
     * @throws IllegalStateException    if portals have not been spawned yet
     */
    public Coord getPortal(int index) {
        if (index < 0 || index >= PORTAL_COUNT) {
            throw new IllegalArgumentException("index must be 0, 1, or 2");
        }
        if (portals[index] == null) {
            throw new IllegalStateException("portals have not been spawned");
        }
        return portals[index];
    }

    /** @return an unmodifiable list of the three portal positions */
    public List<Coord> getPortals() {
        List<Coord> list = new ArrayList<>(PORTAL_COUNT);
        for (int i = 0; i < PORTAL_COUNT; i++) {
            list.add(portals[i]);
        }
        return Collections.unmodifiableList(list);
    }

    /** @return true once portals have been placed on the board */
    public boolean isSpawned() {
        return portals[0] != null && portals[1] != null && portals[2] != null;
    }

    /**
     * Test convenience: directly sets the three portal positions without
     * random selection. Bypasses all validation.
     *
     * @param p0 first portal
     * @param p1 second portal
     * @param p2 third portal
     */
    public void setPortals(Coord p0, Coord p1, Coord p2) {
        portals[0] = p0;
        portals[1] = p1;
        portals[2] = p2;
        pendingRespawnIndex = -1;
    }

    /**
     * Marks the given portal as the entry portal that the snake's head just
     * teleported through. Once the entire snake body has cleared that tile,
     * the portal should be relocated via {@link #respawnEntryPortal(int, Set)}.
     *
     * @param index the portal index the head entered (0, 1, or 2)
     * @throws IllegalArgumentException if index is not 0, 1, or 2
     */
    public void markEntryPortal(int index) {
        if (index < 0 || index >= PORTAL_COUNT) {
            throw new IllegalArgumentException("index must be 0, 1, or 2");
        }
        pendingRespawnIndex = index;
    }

    /**
     * @return true when a portal respawn is pending (the snake entered a portal
     *         and the body has not yet fully cleared it).
     */
    public boolean hasPendingRespawn() {
        return pendingRespawnIndex >= 0;
    }

    /**
     * @return the index of the portal awaiting respawn, or -1 if none is pending.
     */
    public int getPendingRespawnIndex() {
        return pendingRespawnIndex;
    }

    /**
     * Reports whether any of the given snake segments still occupies the tile
     * of the pending entry portal. Used by the controller to determine when
     * the body has fully left the portal.
     *
     * @param snakeSegments the list of occupied coordinates (head first)
     * @return true when at least one segment sits on the pending portal tile
     * @throws IllegalStateException if no portal respawn is pending
     */
    public boolean isEntryPortalOccupied(List<Coord> snakeSegments) {
        if (pendingRespawnIndex < 0) {
            throw new IllegalStateException("no portal respawn is pending");
        }
        Coord portalTile = portals[pendingRespawnIndex];
        for (Coord c : snakeSegments) {
            if (c.equals(portalTile)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Relocates the pending entry portal to a new random valid tile on the grid.
     * The other two portals remain in their current positions. The new tile must:
     *  - be at least {@value #MIN_WALL_DISTANCE} tiles from every wall,
     *  - not be in the blocked set (snake segments, food, monsters),
     *  - not overlap either of the other two active portals.
     *
     * After a successful call the pending state is cleared.
     *
     * @param gridSize the current square grid dimension
     * @param blocked  tiles that must not receive the new portal
     * @return the new coordinate of the relocated portal
     * @throws IllegalStateException    if no portal respawn is pending
     * @throws NullPointerException     if blocked is null
     * @throws IllegalArgumentException if gridSize is too small to find a valid tile
     */
    public Coord respawnEntryPortal(int gridSize, Set<Coord> blocked) {
        if (blocked == null) {
            throw new NullPointerException("blocked must not be null");
        }
        if (pendingRespawnIndex < 0) {
            throw new IllegalStateException("no portal respawn is pending");
        }
        int idx = pendingRespawnIndex;
        int min = MIN_WALL_DISTANCE;
        int max = gridSize - 1 - MIN_WALL_DISTANCE;
        if (max < min) {
            throw new IllegalArgumentException(
                    "grid too small for portal respawn with wall distance " + MIN_WALL_DISTANCE);
        }
        // Build a set of all tiles that are forbidden for the new portal:
        // the caller's blocked set plus the other two active portals.
        Set<Coord> forbidden = new java.util.HashSet<>(blocked);
        for (int i = 0; i < PORTAL_COUNT; i++) {
            if (i != idx && portals[i] != null) {
                forbidden.add(portals[i]);
            }
        }
        // Collect candidate tiles in the valid region that are not forbidden.
        List<Coord> candidates = new ArrayList<>();
        for (int y = min; y <= max; y++) {
            for (int x = min; x <= max; x++) {
                Coord c = new Coord(x, y);
                if (!forbidden.contains(c)) {
                    candidates.add(c);
                }
            }
        }
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException(
                    "no valid tile available for portal respawn on grid of size " + gridSize);
        }
        Collections.shuffle(candidates, random);
        Coord newTile = candidates.get(0);
        portals[idx] = newTile;
        pendingRespawnIndex = -1;
        return newTile;
    }
}

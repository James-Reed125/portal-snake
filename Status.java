/**
 * Status enum
 * High-level outcome of a single run, owned by the backend {@link
 * MovementController} and read by the GUI. Keeping it here (not in any Swing
 * class) lets the win/lose rules stay fully testable without rendering.
 *
 * <ul>
 *   <li>{@link #PLAYING} &mdash; the run is live: the snake may be moving or
 *       idling between input, but it has neither won nor lost.</li>
 *   <li>{@link #WON} &mdash; the snake collected the final level's apple goal;
 *       all movement, monster activity, and the timer stop and the win screen
 *       is shown.</li>
 *   <li>{@link #LOST} &mdash; the snake died on any level; gameplay pauses and
 *       the lose screen is shown.</li>
 * </ul>
 *
 * @author Purdue CS
 * @version December 11, 2026
 */
public enum Status {
    PLAYING,
    WON,
    LOST
}

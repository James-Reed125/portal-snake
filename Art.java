import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;

/**
 * Art class
 * Central, self-contained artwork renderer for every sprite in Portal Snake.
 * It draws the snake (head with direction-facing eyes + tongue, and a matching
 * body), the apple, the pineapple, the blue patrolling monster, the orange
 * chasing monster, and the teleport portals -- all with pure Graphics2D so the
 * look is crisp at any board size and needs no external image files.
 *
 * Every drawing routine takes the tile's top-left pixel (x, y) and its square
 * size (s) and paints inside that tile. Each routine saves and restores the
 * graphics state (via {@code g.create()/dispose()}) so it can be called in any
 * order without leaking paints, strokes, or transforms onto the board.
 *
 * Creatures are drawn in a canonical "facing RIGHT" orientation and then
 * rotated by the facing direction (a multiple of 90 degrees), which keeps their
 * square bodies axis-aligned on the grid while their eyes, tongues, horns, and
 * fangs point the way they are moving -- giving the snake and the patrolling
 * monster their animated, direction-aware look.
 *
 * This class has no backend dependencies; it is pure presentation and is shared
 * by the gameplay board, the title legend, and the end screens so the whole
 * game keeps one consistent visual style.
 *
 * @author Purdue CS
 * @version December 12, 2026
 */
final class Art {
    // The single place that defines each sprite's identity, so the board, the
    // title legend, and the end screens all draw the exact same artwork.
    public static final String KIND_SNAKE = "snake";
    public static final String KIND_APPLE = "apple";
    public static final String KIND_PINEAPPLE = "pineapple";
    public static final String KIND_PATROL = "patrol";
    public static final String KIND_CHASE = "chase";
    public static final String KIND_PORTAL = "portal";

    // ---- Snake palette (purple family; head is a touch lighter than the body) ----
    private static final Color SNAKE_BASE = Color.decode("#7d35a8");
    private static final Color SNAKE_LIGHT = Color.decode("#b06ad6");
    private static final Color SNAKE_DARK = Color.decode("#4a1a6e");
    private static final Color BODY_BASE = Color.decode("#5a2080");
    private static final Color BODY_LIGHT = Color.decode("#8a4bb8");
    private static final Color EYE_WHITE = Color.WHITE;
    private static final Color PUPIL = Color.decode("#160a24");
    private static final Color TONGUE = Color.decode("#e23b6a");

    // ---- Apple palette ----
    private static final Color APPLE = Color.decode("#e23b3b");
    private static final Color APPLE_LIGHT = Color.decode("#ff6b6b");
    private static final Color APPLE_DARK = Color.decode("#9c1d1d");
    private static final Color STEM = Color.decode("#6b4226");
    private static final Color LEAF = Color.decode("#57b45a");

    // ---- Pineapple palette ----
    private static final Color PINE = Color.decode("#f4d03f");
    private static final Color PINE_LIGHT = Color.decode("#fbe27a");
    private static final Color PINE_DARK = Color.decode("#c79a1f");
    private static final Color PINE_GRID = Color.decode("#a9791a");
    private static final Color PINE_LEAF = Color.decode("#3f8f3a");
    private static final Color PINE_LEAF_DARK = Color.decode("#2c6a29");

    // ---- Patrol monster palette (blue) ----
    private static final Color BLUE = Color.decode("#2f6fd0");
    private static final Color BLUE_LIGHT = Color.decode("#639ae8");
    private static final Color BLUE_DARK = Color.decode("#1c4690");
    private static final Color MONSTER_PUPIL = Color.decode("#0c1a38");

    // ---- Chase monster palette (orange) ----
    private static final Color ORANGE = Color.decode("#e67e22");
    private static final Color ORANGE_LIGHT = Color.decode("#f5a35a");
    private static final Color ORANGE_DARK = Color.decode("#a34a08");
    private static final Color CHASE_PUPIL = Color.decode("#2b1100");
    private static final Color FANG = Color.WHITE;

    // ---- Portal palette (teal/violet magic) ----
    private static final Color PORTAL_RING = Color.decode("#35e0d0");
    private static final Color PORTAL_RING_DARK = Color.decode("#178f86");
    private static final Color PORTAL_INNER = Color.decode("#140a30");
    private static final Color PORTAL_SWIRL = Color.decode("#9b5de5");
    private static final Color PORTAL_CORE = Color.decode("#d6f4ff");

    private Art() {
        // Static-only utility; no instances.
    }

    /*
     * Round a double to the nearest int for the integer-based Graphics2D calls.
     */
    private static int i(double d) {
        return (int) Math.round(d);
    }

    /*
     * The rotation (radians) that turns the canonical "facing RIGHT" artwork so
     * it points the requested way. Only multiples of 90 degrees are used, which
     * keeps square bodies aligned to the grid.
     */
    private static double facingAngle(Direction facing) {
        switch (facing) {
            case UP:
                return -Math.PI / 2;
            case DOWN:
                return Math.PI / 2;
            case LEFT:
                return Math.PI;
            case RIGHT:
            default:
                return 0;
        }
    }

    /*
     * Convenience dispatcher used by the legend and end-screen icons so every
     * screen renders the identical artwork. Unknown kinds draw nothing.
     *
     * @param g      the graphics context
     * @param kind   one of the KIND_SNAKE/KIND_APPLE/KIND_PINEAPPLE/KIND_PATROL/KIND_CHASE/KIND_PORTAL constants
     * @param x      tile top-left x
     * @param y      tile top-left y
     * @param s      tile size
     * @param facing direction the creature should look (ignored for food/portal)
     * @param timeMs real-time milliseconds, used to phase the animation
     */
    public static void drawKind(Graphics2D g, String kind, int x, int y, int s,
                                Direction facing, long timeMs) {
        if (kind == null) {
            return;
        }
        switch (kind) {
            case KIND_SNAKE:
                drawSnakeHead(g, x, y, s, facing, timeMs);
                break;
            case KIND_APPLE:
                drawApple(g, x, y, s);
                break;
            case KIND_PINEAPPLE:
                drawPineapple(g, x, y, s);
                break;
            case KIND_PATROL:
                drawPatrolMonster(g, x, y, s, facing, timeMs);
                break;
            case KIND_CHASE:
                drawChaseMonster(g, x, y, s, facing, timeMs);
                break;
            case KIND_PORTAL:
                drawPortal(g, x, y, s, timeMs);
                break;
            default:
                break;
        }
    }

    // =========================================================================
    //  SNAKE
    // =========================================================================

    /*
     * Draws the snake's head: a rounded purple head whose eyes, pupils, and
     * flicking tongue all face the current direction of travel. A gentle
     * vertical bob (phase = timeMs) makes the head feel alive.
     */
    public static void drawSnakeHead(Graphics2D g2, int x, int y, int s,
                                     Direction facing, long timeMs) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0;
        double bob = Math.sin(timeMs / 170.0) * s * 0.02;

        // Head base (rounded square) with a radial highlight, drawn unrotated.
        g.translate(cx, cy + bob);
        g.rotate(facingAngle(facing));
        double inset = s * 0.07;
        double size = s - 2 * inset;
        double arc = size * 0.62;
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(0, 0), (float) (size * 0.72),
                new float[] {0f, 1f},
                new Color[] {SNAKE_LIGHT, SNAKE_BASE});
        g.setPaint(rg);
        g.fillRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));
        g.setColor(SNAKE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.045f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));

        // Face: two eyes near the front (+x), pupils looking forward, plus a
        // forked tongue that flicks in and out.
        double front = size * 0.22;
        double spread = size * 0.24;
        double eyeR = size * 0.15;
        drawEye(g, front, -spread, eyeR);
        drawEye(g, front, spread, eyeR);
        double flick = 0.55 + 0.45 * Math.sin(timeMs / 110.0);
        drawTongue(g, size, flick);
        g.dispose();
    }

    /*
     * Draws a single body segment in the same purple family as the head so the
     * whole snake reads as one creature. A soft highlight and a couple of faint
     * scale marks give it texture.
     */
    public static void drawSnakeBody(Graphics2D g2, int x, int y, int s, long timeMs) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0 + Math.sin(timeMs / 170.0) * s * 0.012;
        double inset = s * 0.12;
        double size = s - 2 * inset;
        double arc = size * 0.7;
        g.translate(cx, cy);
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(0, 0), (float) (size * 0.7),
                new float[] {0f, 1f},
                new Color[] {BODY_LIGHT, BODY_BASE});
        g.setPaint(rg);
        g.fillRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));
        g.setColor(SNAKE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.03f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));
        // Two faint scale arcs toward the back (-x) so the tail reads as body.
        g.setColor(new Color(255, 255, 255, 60));
        for (int k = 0; k < 2; k++) {
            double ox = -size * (0.10 + k * 0.20);
            double r = size * 0.10;
            g.drawArc(i(ox - r), i(-r), i(2 * r), i(2 * r), 30, 120);
        }
        g.dispose();
    }

    /*
     * One eye in rotated (canonical right-facing) space: a white sclera, a dark
     * pupil pushed toward the front (+x), and a small highlight.
     */
    private static void drawEye(Graphics2D g, double ex, double ey, double r) {
        g.setColor(EYE_WHITE);
        g.fillOval(i(ex - r), i(ey - r), i(2 * r), i(2 * r));
        double pr = r * 0.55;
        double px = ex + r * 0.35; // pupil shifted forward
        g.setColor(PUPIL);
        g.fillOval(i(px - pr), i(ey - pr), i(2 * pr), i(2 * pr));
        g.setColor(EYE_WHITE);
        double hr = r * 0.20;
        g.fillOval(i(px - pr * 0.5 + hr), i(ey - pr * 0.5 - hr), i(2 * hr), i(2 * hr));
    }

    /*
     * A forked tongue protruding from the front of the head. The flick factor
     * (0..1) makes it extend and retract, so the head visibly animates.
     */
    private static void drawTongue(Graphics2D g, double size, double flick) {
        double baseX = size * 0.30;
        double tipX = baseX + size * 0.20 * flick;
        g.setColor(TONGUE);
        g.setStroke(new BasicStroke((float) Math.max(1.0, size * 0.06),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(i(baseX), 0, i(tipX), 0);
        double fork = size * 0.07 * flick;
        g.drawLine(i(tipX), 0, i(tipX + fork), i(-fork));
        g.drawLine(i(tipX), 0, i(tipX + fork), i(fork));
    }

    // =========================================================================
    //  FOOD
    // =========================================================================

    /*
     * Draws an apple: a glossy red body, a short brown stem, a green leaf, and
     * a soft highlight. Replaces the plain red circle.
     */
    public static void drawApple(Graphics2D g2, int x, int y, int s) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0 + s * 0.02;
        double r = s * 0.34;
        // Body: a red radial gradient (lighter top-left, deeper at the rim).
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(cx - r * 0.35, cy - r * 0.45), (float) (r * 1.5),
                new float[] {0f, 1f}, new Color[] {APPLE_LIGHT, APPLE_DARK});
        g.setPaint(rg);
        g.fillOval(i(cx - r), i(cy - r), i(2 * r), i(2 * r));
        g.setColor(APPLE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.03f)));
        g.drawOval(i(cx - r), i(cy - r), i(2 * r), i(2 * r));
        // Stem.
        g.setColor(STEM);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.05f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double stemTop = cy - r - s * 0.06;
        g.drawLine(i(cx + s * 0.02), i(cy - r + s * 0.02), i(cx + s * 0.06), i(stemTop));
        // Leaf on the stem.
        g.setColor(LEAF);
        double lx = cx + s * 0.06;
        double ly = stemTop + s * 0.02;
        g.fillOval(i(lx), i(ly - s * 0.05), i(s * 0.14), i(s * 0.10));
        // Glossy highlight.
        g.setColor(new Color(255, 255, 255, 150));
        double hr = r * 0.32;
        g.fillOval(i(cx - r * 0.5), i(cy - r * 0.55), i(2 * hr), i(hr * 1.3));
        g.dispose();
    }

    /*
     * Draws a pineapple: a golden oval body with a diagonal cross-hatch grid, a
     * brown rim, and a spiky green leaf crown. Replaces the plain yellow square.
     */
    public static void drawPineapple(Graphics2D g2, int x, int y, int s) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double bodyTop = y + s * 0.30;
        double bodyH = s * 0.58;
        double bodyW = s * 0.50;
        // Leaf crown (drawn first so the body overlaps its base).
        g.setColor(PINE_LEAF);
        double crownBase = bodyTop + bodyH * 0.10;
        double crownTop = y + s * 0.04;
        g.fillPolygon(new int[] {i(cx), i(cx - s * 0.16), i(cx + s * 0.16)},
                new int[] {i(crownTop), i(crownBase), i(crownBase)}, 3);
        g.setColor(PINE_LEAF_DARK);
        g.fillPolygon(new int[] {i(cx), i(cx - s * 0.09), i(cx + s * 0.09)},
                new int[] {i(crownTop + s * 0.02), i(crownBase), i(crownBase)}, 3);
        // Body with a golden gradient.
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(cx - bodyW * 0.2, bodyTop + bodyH * 0.3),
                (float) bodyW,
                new float[] {0f, 1f}, new Color[] {PINE_LIGHT, PINE_DARK});
        g.setPaint(rg);
        g.fillOval(i(cx - bodyW / 2), i(bodyTop), i(bodyW), i(bodyH));
        g.setColor(PINE_GRID);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.03f)));
        g.drawOval(i(cx - bodyW / 2), i(bodyTop), i(bodyW), i(bodyH));
        // Diagonal cross-hatch clipped to the body oval.
        java.awt.Shape oldClip = g.getClip();
        g.clip(new java.awt.geom.Ellipse2D.Double(i(cx - bodyW / 2), i(bodyTop), i(bodyW), i(bodyH)));
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.02f)));
        for (double d = -bodyH; d < bodyW + bodyH; d += bodyW / 3.0) {
            g.drawLine(i(cx - bodyW / 2 + d), i(bodyTop),
                    i(cx - bodyW / 2 + d - bodyH), i(bodyTop + bodyH));
            g.drawLine(i(cx - bodyW / 2 + d), i(bodyTop + bodyH),
                    i(cx - bodyW / 2 + d + bodyH), i(bodyTop));
        }
        g.setClip(oldClip);
        g.dispose();
    }

    // =========================================================================
    //  MONSTERS
    // =========================================================================

    /*
     * Draws the blue patrolling monster: a friendly-looking rounded blob with
     * two horns, big direction-facing eyes, and a small smiling mouth. A gentle
     * bob keeps it animated as it walks its loop. Distinct from the orange,
     * spiky chasing monster.
     */
    public static void drawPatrolMonster(Graphics2D g2, int x, int y, int s,
                                         Direction facing, long timeMs) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0;
        double bob = Math.sin(timeMs / 150.0) * s * 0.035;
        g.translate(cx, cy + bob);
        g.rotate(facingAngle(facing));
        double inset = s * 0.10;
        double size = s - 2 * inset;
        double arc = size * 0.66;

        // Horns on the front-top and front-bottom (read as "ears/horns").
        g.setColor(BLUE_DARK);
        double hornW = size * 0.18;
        double hornH = size * 0.22;
        g.fillPolygon(new int[] {i(size * 0.18), i(size * 0.34), i(size * 0.34)},
                new int[] {i(-hornW), i(-hornW - hornH), i(0)}, 3);
        g.fillPolygon(new int[] {i(size * 0.18), i(size * 0.34), i(size * 0.34)},
                new int[] {i(hornW), i(hornW + hornH), i(0)}, 3);

        // Rounded blue body.
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(0, 0), (float) (size * 0.75),
                new float[] {0f, 1f}, new Color[] {BLUE_LIGHT, BLUE});
        g.setPaint(rg);
        g.fillRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));
        g.setColor(BLUE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.04f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawRoundRect(i(-size / 2), i(-size / 2), i(size), i(size), i(arc), i(arc));

        // Eyes facing forward.
        double eyeR = size * 0.16;
        drawMonsterEye(g, size * 0.24, -size * 0.26, eyeR);
        drawMonsterEye(g, size * 0.24, size * 0.26, eyeR);
        // Small smiling mouth.
        g.setColor(BLUE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.04f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(i(size * 0.16), i(-size * 0.10), i(size * 0.16), i(size * 0.20),
                30, 120);
        g.dispose();
    }

    /*
     * Draws the orange chasing monster: an aggressive spiky star with angry
     * direction-facing eyes (slanted brows) and a jagged mouth full of fangs.
     * A slow pulse makes it feel threatening and animated.
     */
    public static void drawChaseMonster(Graphics2D g2, int x, int y, int s,
                                        Direction facing, long timeMs) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0;
        double pulse = 1.0 + 0.04 * Math.sin(timeMs / 130.0);
        g.translate(cx, cy);
        g.scale(pulse, pulse);

        // Spiky star body (8 points) in an orange gradient.
        int points = 8;
        double R = s * 0.46;
        double r = s * 0.30;
        double[] dxs = new double[2 * points];
        double[] dys = new double[2 * points];
        for (int k = 0; k < 2 * points; k++) {
            double ang = Math.PI * k / points;
            double rad = (k % 2 == 0) ? R : r;
            dxs[k] = rad * Math.cos(ang);
            dys[k] = rad * Math.sin(ang);
        }
        int[] xs = new int[2 * points];
        int[] ys = new int[2 * points];
        for (int k = 0; k < 2 * points; k++) {
            xs[k] = i(dxs[k]);
            ys[k] = i(dys[k]);
        }
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(0, 0), (float) R,
                new float[] {0f, 1f}, new Color[] {ORANGE_LIGHT, ORANGE_DARK});
        g.setPaint(rg);
        g.fillPolygon(xs, ys, 2 * points);
        g.setColor(ORANGE_DARK);
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.035f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawPolygon(xs, ys, 2 * points);

        // Rotate the face so it looks the way the monster is chasing; the
        // spiky body is symmetric so it needs no rotation of its own.
        g.rotate(facingAngle(facing));
        // Angry eyes with slanted brows near the front (+x).
        double eyeR = s * 0.11;
        double eyeX = s * 0.16;
        g.setColor(EYE_WHITE);
        g.fillOval(i(eyeX - eyeR), i(-s * 0.12 - eyeR), i(2 * eyeR), i(2 * eyeR));
        g.fillOval(i(eyeX - eyeR), i(s * 0.12 - eyeR), i(2 * eyeR), i(2 * eyeR));
        double pr = eyeR * 0.5;
        g.setColor(CHASE_PUPIL);
        g.fillOval(i(eyeX + eyeR * 0.2 - pr), i(-s * 0.12 - pr), i(2 * pr), i(2 * pr));
        g.fillOval(i(eyeX + eyeR * 0.2 - pr), i(s * 0.12 - pr), i(2 * pr), i(2 * pr));
        // Slanted brows reading as angry.
        g.setStroke(new BasicStroke(Math.max(1f, s * 0.05f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(i(s * 0.08), i(-s * 0.24), i(s * 0.26), i(-s * 0.16));
        g.drawLine(i(s * 0.08), i(s * 0.24), i(s * 0.26), i(s * 0.16));
        // Jagged mouth with fangs.
        g.setColor(ORANGE_DARK);
        g.fillRoundRect(i(s * 0.10), i(-s * 0.06), i(s * 0.20), i(s * 0.12),
                i(s * 0.05), i(s * 0.05));
        g.setColor(FANG);
        g.fillPolygon(new int[] {i(s * 0.12), i(s * 0.16), i(s * 0.14)},
                new int[] {i(-s * 0.04), i(-s * 0.04), i(s * 0.03)}, 3);
        g.fillPolygon(new int[] {i(s * 0.22), i(s * 0.26), i(s * 0.24)},
                new int[] {i(s * 0.04), i(s * 0.04), i(-s * 0.03)}, 3);
        g.dispose();
    }

    /*
     * One monster eye (used by the patrolling monster): a white sclera, a dark
     * pupil pushed toward the front (+x), and a small highlight.
     */
    private static void drawMonsterEye(Graphics2D g, double ex, double ey, double r) {
        g.setColor(EYE_WHITE);
        g.fillOval(i(ex - r), i(ey - r), i(2 * r), i(2 * r));
        double pr = r * 0.5;
        double px = ex + r * 0.3;
        g.setColor(MONSTER_PUPIL);
        g.fillOval(i(px - pr), i(ey - pr), i(2 * pr), i(2 * pr));
        g.setColor(EYE_WHITE);
        double hr = r * 0.18;
        g.fillOval(i(px - pr * 0.4 + hr), i(ey - pr * 0.4 - hr), i(2 * hr), i(2 * hr));
    }

    // =========================================================================
    //  PORTALS
    // =========================================================================

    /*
     * Draws a teleport portal: a glowing teal ring around a dark violet vortex
     * with rotating swirl arcs and a bright pulsing core. The swirl animation
     * makes the portals clearly read as "magic" and distinguishes them from
     * the food and the monsters.
     */
    public static void drawPortal(Graphics2D g2, int x, int y, int s, long timeMs) {
        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        double cx = x + s / 2.0;
        double cy = y + s / 2.0;
        double outerR = s * 0.44;
        double ringW = s * 0.12;
        double innerR = Math.max(1, outerR - ringW * 0.5);

        // Glowing teal ring (a dark halo under a brighter core stroke).
        g.setColor(PORTAL_RING_DARK);
        g.setStroke(new BasicStroke((float) (ringW * 1.35),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawOval(i(cx - outerR), i(cy - outerR), i(2 * outerR), i(2 * outerR));
        g.setColor(PORTAL_RING);
        g.setStroke(new BasicStroke((float) ringW,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawOval(i(cx - outerR), i(cy - outerR), i(2 * outerR), i(2 * outerR));

        // Dark violet vortex interior with a radial glow toward the center.
        RadialGradientPaint rg = new RadialGradientPaint(
                new Point2D.Double(cx, cy), (float) innerR,
                new float[] {0f, 1f}, new Color[] {PORTAL_SWIRL, PORTAL_INNER});
        g.setPaint(rg);
        g.fillOval(i(cx - innerR), i(cy - innerR), i(2 * innerR), i(2 * innerR));

        // Swirling arcs that rotate over time, clipped to the interior.
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        sg.clip(new java.awt.geom.Ellipse2D.Double(i(cx - innerR), i(cy - innerR), i(2 * innerR), i(2 * innerR)));
        double rot = (timeMs / 140.0) % (Math.PI * 2);
        sg.translate(cx, cy);
        sg.rotate(rot);
        double sw = innerR * 0.9;
        sg.setColor(new Color(255, 255, 255, 120));
        sg.setStroke(new BasicStroke(Math.max(1f, s * 0.03f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        sg.drawArc(i(-sw / 2), i(-sw / 2), i(sw), i(sw), 0, 150);
        sg.setColor(PORTAL_RING);
        sg.drawArc(i(-sw / 2), i(-sw / 2), i(sw * 0.65), i(sw * 0.65), 60, 170);
        sg.dispose();

        // Bright pulsing core spark at the very center.
        g.setColor(PORTAL_CORE);
        double coreR = s * 0.07 + s * 0.02 * Math.sin(timeMs / 90.0);
        g.fillOval(i(cx - coreR), i(cy - coreR), i(2 * coreR), i(2 * coreR));
        g.dispose();
    }
}

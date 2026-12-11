import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * TitlePanel class
 * The front-facing menu screen shown before gameplay begins. It is intentionally
 * a completely separate component from {@link GamePanel} so that the title, the
 * board, and (later) the win/loss screens can each be swapped independently in
 * the same JFrame via a {@link CardLayout}.
 *
 * Responsibilities are purely presentational: it paints a themed background,
 * explains the rules (movement, the three-level objective, monsters, and the
 * pineapple boost), and exposes a single action: when the Start button is
 * pressed it runs the callback supplied by the owner, which switches the
 * visible card to the game and unpauses {@link GamePanel}.
 *
 * Nothing here touches game state or the movement engine, so the game stays
 * frozen until the player chooses to start.
 *
 * @author Purdue CS
 * @version December 10, 2026
 */
class TitlePanel extends JPanel {
    // The real win condition, kept in sync with LevelConfig: the game has three
    // levels, each requiring 10 apples; collecting the 10th apple on the final
    // (third) level wins the game.
    private static final int LEVELS_TO_WIN = 3;
    private static final int APPLES_PER_LEVEL = LevelConfig.WIN_APPLES;

    // Palette chosen to complement the green checkerboard in GamePanel: a deep
    // forest-green gradient background with bright leaf-green accents, and the
    // same purple used for the snake head as a secondary highlight.
    private static final Color BG_TOP = Color.decode("#20402c");
    private static final Color BG_BOTTOM = Color.decode("#0e2417");
    private static final Color ACCENT_GREEN = Color.decode("#7bd88f");
    private static final Color TEXT_LIGHT = Color.decode("#eafbef");
    private static final Color TEXT_DIM = Color.decode("#bcd8c2");
    private static final Color CARD_BG = new Color(255, 255, 255, 18);
    private static final Color CARD_LINE = new Color(123, 216, 143, 90);

    // Start button colors (matching the game board's light green).
    private static final Color BTN_BG = Color.decode("#4c9a45");
    private static final Color BTN_ROLLOVER = Color.decode("#5fb856");
    private static final Color BTN_TEXT = Color.WHITE;

    // Legend swatch colors mirror the exact fills GamePanel renders, so the menu
    // teaches the same visual vocabulary the player sees on the board.
    private static final Color SNAKE_COLOR = Color.decode("#9b3fc4");
    private static final Color APPLE_COLOR = Color.decode("#e23b3b");
    private static final Color PINEAPPLE_COLOR = Color.decode("#f4d03f");
    private static final Color PATROL_MONSTER_COLOR = Color.decode("#2f6fd0");
    private static final Color CHASE_MONSTER_COLOR = Color.decode("#e67e22");

    /**
     * Builds the title screen.
     *
     * @param onStart invoked when the player clicks (or keyboard-activates) the
     *                Start button; the owner uses this to reveal the game board
     *                and begin play.
     */
    public TitlePanel(Runnable onStart) {
        setLayout(new GridBagLayout());
        setBackground(BG_BOTTOM);
        setFocusable(false);

        JPanel content = buildContent(onStart);
        // Make the content translucent so the gradient background shows through.
        setOpaqueChildren(content);

        add(content);
    }

    /*
     * Assembles the vertical stack: title, instructions card, legend card, and
     * the Start button, each separated by breathing room.
     */
    private JPanel buildContent(Runnable onStart) {
        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(new EmptyBorder(24, 24, 24, 24));

        column.add(buildTitle());
        column.add(Box.createVerticalStrut(18));
        column.add(buildInstructionsCard());
        column.add(Box.createVerticalStrut(14));
        column.add(buildLegendCard());
        column.add(Box.createVerticalStrut(22));
        column.add(buildStartButton(onStart));
        column.add(Box.createVerticalStrut(6));
        column.add(buildHint());
        return column;
    }

    /*
     * The large game title, rendered with HTML for the two-tone "Portal Snake"
     * wordmark. Centered within the column.
     */
    private JComponent buildTitle() {
        JLabel title = new JLabel("<html><div style='text-align:center;'>"
                + "<span style='color:#7bd88f;'>PORTAL</span> "
                + "<span style='color:#c79be6;'>SNAKE</span>"
                + "</div></html>");
        Font base = title.getFont().deriveFont(Font.BOLD, 52f);
        title.setFont(base);
        title.setForeground(TEXT_LIGHT);
        title.setAlignmentX(CENTER_ALIGNMENT);
        return title;
    }

    /*
     * Explains the goal (clear three levels of 10 apples each to win), the
     * pineapple boost, and shows an on-screen arrow-key diagram for how to move.
     */
    private JComponent buildInstructionsCard() {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBorder(cardBorder());

        JLabel heading = headingLabel("How to Play");
        card.add(heading, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        JLabel goal = new JLabel(String.format(
                "<html>Play <b>%d levels</b> &mdash; collect <b>"
                        + "<font color='#7bd88f'>%d apples</font></b> on each level"
                        + " and clear the last one to win. Grab apples to grow, but"
                        + " dodge the two monsters &mdash; touching either one ends"
                        + " your run.</html>",
                LEVELS_TO_WIN, APPLES_PER_LEVEL));
        styleBody(goal);
        body.add(goal);

        JLabel boost = new JLabel(
                "<html>Grab the <b><font color='#f4d03f'>pineapple</font></b> for a"
                        + " <b>2&times; speed boost for 5 seconds</b>.</html>");
        styleBody(boost);
        body.add(boost);

        body.add(Box.createVerticalStrut(8));

        // Movement row: arrow-key diagram on the left, label text on the right.
        JPanel moveRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        moveRow.setOpaque(false);
        moveRow.setAlignmentX(LEFT_ALIGNMENT);
        moveRow.add(buildArrowDiagram());
        JLabel moveLabel = new JLabel(
                "<html>Move the snake with the<br/><b>Arrow Keys</b> (Up, Down,<br/>"
                        + "Left, Right). The snake<br/>keeps sliding until it<br/>"
                        + "collides &mdash; you can only<br/>turn, never reverse.</html>");
        styleBody(moveLabel);
        moveRow.add(moveLabel);
        body.add(moveRow);

        card.add(body, BorderLayout.CENTER);
        centerAlign(card);
        return card;
    }

    /*
     * The small 1-2-3 keycap cluster (Up on top; Left, Down, Right below) drawn
     * with monospaced key caps so the movement control is literally displayed.
     */
    private JComponent buildArrowDiagram() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 1;
        gc.gridy = 0;
        grid.add(keyCap("\u2191"), gc);
        gc.gridx = 0;
        gc.gridy = 1;
        grid.add(keyCap("\u2190"), gc);
        gc.gridx = 1;
        grid.add(keyCap("\u2193"), gc);
        gc.gridx = 2;
        grid.add(keyCap("\u2192"), gc);
        return grid;
    }

    /*
     * A single rounded key cap label showing one arrow glyph.
     */
    private JComponent keyCap(String glyph) {
        JLabel cap = new JLabel(glyph, SwingConstants.CENTER);
        cap.setFont(cap.getFont().deriveFont(Font.BOLD, 20f));
        cap.setForeground(new Color(30, 45, 34));
        cap.setPreferredSize(new Dimension(40, 40));
        cap.setOpaque(true);
        cap.setBackground(TEXT_LIGHT);
        cap.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(18, 30, 20), 2),
                new EmptyBorder(0, 0, 3, 0)));
        return cap;
    }

    /*
     * Color/shape legend mapping each on-board sprite to its meaning, using the
     * same colors and simple shapes the board renders.
     */
    private JComponent buildLegendCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(cardBorder());

        GridBagConstraints header = new GridBagConstraints();
        header.gridx = 0;
        header.gridy = 0;
        header.gridwidth = 2;
        header.anchor = GridBagConstraints.WEST;
        header.insets = new Insets(0, 0, 10, 0);
        card.add(headingLabel("Legend"), header);

        card.add(legendRow(SNAKE_COLOR, Swatch.SQUARE, "You (the snake)"),
                legendConstraints(0, 1));
        card.add(legendRow(APPLE_COLOR, Swatch.CIRCLE, "Apple &mdash; eat to grow"),
                legendConstraints(1, 1));
        card.add(legendRow(PINEAPPLE_COLOR, Swatch.SQUARE,
                        "Pineapple &mdash; 2&times; speed"),
                legendConstraints(0, 2));
        card.add(legendRow(CHASE_MONSTER_COLOR, Swatch.TRIANGLE, "Chaser monster"),
                legendConstraints(1, 2));
        card.add(legendRow(PATROL_MONSTER_COLOR, Swatch.DIAMOND, "Patrol monster"),
                legendConstraints(0, 3));

        centerAlign(card);
        return card;
    }

    /*
     * A fresh WEST-anchored constraint for one legend cell. A new object per
     * call is required because GridBagLayout keeps the reference and reads it at
     * layout time, so a shared, later-mutated instance would corrupt earlier
     * rows.
     */
    private GridBagConstraints legendConstraints(int x, int y) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = x;
        gc.gridy = y;
        gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 14);
        return gc;
    }

    // The three simple shapes used to echo how each entity is drawn on board.
    private enum Swatch { SQUARE, CIRCLE, DIAMOND, TRIANGLE }

    /*
     * A legend entry: a small colored shape next to a short description.
     */
    private JComponent legendRow(Color color, Swatch swatch, String htmlLabel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.add(new SwatchIcon(color, swatch));
        JLabel label = new JLabel("<html><font color='#bcd8c2'>" + htmlLabel + "</font></html>");
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 15f));
        label.setForeground(TEXT_DIM);
        row.add(label);
        return row;
    }

    /*
     * Tiny fixed-size icon that paints one of the legend swatch shapes.
     */
    private static final class SwatchIcon extends JComponent {
        private final Color color;
        private final Swatch swatch;

        SwatchIcon(Color color, Swatch swatch) {
            this.color = color;
            this.swatch = swatch;
            setPreferredSize(new Dimension(20, 20));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            switch (swatch) {
                case CIRCLE:
                    g2.fillOval(1, 1, 17, 17);
                    break;
                case DIAMOND: {
                    int[] xs = {9, 18, 9, 0};
                    int[] ys = {0, 9, 18, 9};
                    g2.fillPolygon(xs, ys, 4);
                    break;
                }
                case TRIANGLE: {
                    int[] xs = {9, 18, 0};
                    int[] ys = {0, 18, 18};
                    g2.fillPolygon(xs, ys, 3);
                    break;
                }
                case SQUARE:
                default:
                    g2.fillRect(1, 1, 17, 17);
                    break;
            }
            g2.dispose();
        }
    }

    /*
     * The primary Start button. Activating it runs the onStart callback; the
     * owner (Main) switches to the game card and calls GamePanel#startGame().
     */
    private JComponent buildStartButton(Runnable onStart) {
        JButton start = new JButton("START");
        Font font = start.getFont().deriveFont(Font.BOLD, 24f);
        start.setFont(font);
        start.setForeground(BTN_TEXT);
        start.setBackground(BTN_BG);
        start.setFocusPainted(true);
        start.setOpaque(true);
        start.setBorderPainted(false);
        start.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        start.setBorder(new EmptyBorder(12, 44, 12, 44));
        start.setRolloverEnabled(true);
        // Give the button a rounded look without a full custom UI.
        start.putClientProperty("JButton.buttonType", "roundRect");
        start.addActionListener(e -> onStart.run());

        // Rollover/pressed tint for a friendlier feel.
        start.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                start.setBackground(BTN_ROLLOVER);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                start.setBackground(BTN_BG);
            }
        });

        start.setAlignmentX(CENTER_ALIGNMENT);
        // Request default focus so Enter/Space start the game right away.
        addFocusListenerToGrab(start);
        return start;
    }

    /*
     * Small caption reminding the player the board stays paused until their
     * first arrow-key press after starting.
     */
    private JComponent buildHint() {
        JLabel hint = new JLabel("<html><i>Press Start, then an Arrow Key to begin moving."
                + " The timer starts on your first move.</i></html>");
        hint.setFont(hint.getFont().deriveFont(Font.ITALIC, 13f));
        hint.setForeground(TEXT_DIM);
        hint.setAlignmentX(CENTER_ALIGNMENT);
        return hint;
    }

    /*
     * Centers a fixed-width card horizontally within the BoxLayout column by
     * constraining its max width while keeping preferred width.
     */
    private void centerAlign(JComponent card) {
        Dimension pref = card.getPreferredSize();
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, pref.height));
        card.setAlignmentX(CENTER_ALIGNMENT);
    }

    // Recursively mark every child container non-opaque so the gradient shows.
    private void setOpaqueChildren(Container parent) {
        for (Component c : parent.getComponents()) {
            if (c instanceof JPanel && !(c instanceof SwatchIcon)) {
                ((JComponent) c).setOpaque(false);
            }
            if (c instanceof Container) {
                setOpaqueChildren((Container) c);
            }
        }
    }

    /*
     * Vertical gradient background from BG_TOP to BG_BOTTOM, echoing the game's
     * green tones at a darker, menu-appropriate value.
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        GradientPaint gradient = new GradientPaint(
                0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM);
        g2.setPaint(gradient);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    // Shared factory for a rounded, subtly bordered, translucent info card.
    private Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_LINE, 1, true),
                new EmptyBorder(16, 20, 16, 20));
    }

    // Card headings, styled in the accent green.
    private JLabel headingLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 20f));
        label.setForeground(ACCENT_GREEN);
        return label;
    }

    // Apply the common body-text font/color used inside instruction cards.
    private void styleBody(JLabel label) {
        label.setFont(label.getFont().deriveFont(Font.PLAIN, 16f));
        label.setForeground(TEXT_LIGHT);
        label.setAlignmentX(LEFT_ALIGNMENT);
    }

    // Grab window focus for the Start button when the title screen appears so
    // Enter/Space can start the game without a click.
    private void addFocusListenerToGrab(JComponent target) {
        addHierarchyListener(e -> {
            if ((e.getChangeFlags()
                    & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0
                    && isShowing()) {
                SwingUtilities.invokeLater(target::requestFocusInWindow);
            }
        });
    }
}

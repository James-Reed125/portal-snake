import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * EndPanel class
 * The end-of-run screen shown when a run finishes (a win or a loss). Like
 * {@link TitlePanel}, it is a standalone card of the shared frame's
 * {@link CardLayout} and is purely presentational: it reads the final stats
 * handed to it by the owner and offers exactly two actions.
 *
 *  - <b>Play Again</b>: restarts the run from level 1 with default speeds and
 *    locations (the owner resets the backend and re-enters the game card).
 *  - <b>Return to Title</b>: goes back to the title screen.
 *
 * It is shown for a win (collecting 10 apples on the final level) with a
 * friendly congratulations message plus the total apples collected and the
 * total elapsed time; and for a loss (the snake dying on any level) with the
 * level reached, apples collected, and elapsed time. The win/loss decision
 * itself is made in the backend ({@link MovementController}); this panel only
 * reflects the {@link Status} it is told about.
 *
 * @author Purdue CS
 * @version December 11, 2026
 */
class EndPanel extends JPanel {
    // Same palette as the title screen so the end screen matches the rest of
    // the game's look.
    private static final Color BG_TOP = Color.decode("#20402c");
    private static final Color BG_BOTTOM = Color.decode("#0e2417");
    private static final Color ACCENT_GREEN = Color.decode("#7bd88f");
    private static final Color TEXT_LIGHT = Color.decode("#eafbef");
    private static final Color TEXT_DIM = Color.decode("#bcd8c2");
    private static final Color CARD_LINE = new Color(123, 216, 143, 90);

    // Primary action button colors (matching the game board's light green).
    private static final Color BTN_BG = Color.decode("#4c9a45");
    private static final Color BTN_ROLLOVER = Color.decode("#5fb856");
    private static final Color BTN_TEXT = Color.WHITE;

    // Secondary action button (return to title) colors: a muted, semi-transparent
    // green so it reads as lower priority than Play Again.
    private static final Color BTN2_BG = new Color(123, 216, 143, 60);
    private static final Color BTN2_ROLLOVER = new Color(123, 216, 143, 110);
    private static final Color BTN2_TEXT = TEXT_LIGHT;

    // The loss headline is rendered in the apple red so defeat reads clearly.
    private static final Color LOSS_RED = Color.decode("#e23b3b");

    // The owner's callbacks, supplied once at construction.
    private final Runnable onPlayAgain;
    private final Runnable onReturnToTitle;

    // Holds the column rebuilt each time a new run ends.
    private JPanel content;

    /**
     * Builds the end screen. The actual win/loss content is populated later by
     * {@link #present(Status, int, int, long)}; the panel starts blank.
     *
     * @param onPlayAgain      invoked when Play Again is pressed; the owner
     *                         resets the run to level 1 and returns to the board
     * @param onReturnToTitle  invoked when Return to Title is pressed; the owner
     *                         shows the title card
     */
    public EndPanel(Runnable onPlayAgain, Runnable onReturnToTitle) {
        this.onPlayAgain = onPlayAgain;
        this.onReturnToTitle = onReturnToTitle;
        setLayout(new BorderLayout());
        setBackground(BG_BOTTOM);
        setFocusable(false);
    }

    /**
     * Fills the panel for a finished run and lays it out.
     *
     * @param status        whether the run was won or lost
     * @param level         the level reached when the run ended
     * @param apples        the total apples collected across the whole run
     * @param elapsedMillis the total elapsed run time in milliseconds
     */
    public void present(Status status, int level, int apples, long elapsedMillis) {
        JPanel column = buildContent(status, level, apples, elapsedMillis);
        setOpaqueChildren(column);
        if (content != null) {
            remove(content);
        }
        content = column;
        add(column, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    /*
     * Assembles the vertical stack: headline, message, stats card, and the two
     * action buttons.
     */
    private JPanel buildContent(Status status, int level, int apples,
                                long elapsedMillis) {
        boolean won = (status == Status.WON);

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(new EmptyBorder(32, 24, 32, 24));

        column.add(buildHeadline(won));
        column.add(Box.createVerticalStrut(14));
        column.add(buildMascot(won));
        column.add(Box.createVerticalStrut(10));
        column.add(buildMessage(won));
        column.add(Box.createVerticalStrut(24));
        column.add(buildStatsCard(won, level, apples, elapsedMillis));
        column.add(Box.createVerticalStrut(30));
        column.add(buildPlayAgainButton());
        column.add(Box.createVerticalStrut(14));
        column.add(buildReturnToTitleButton());

        return column;
    }

    /*
     * The large result wordmark: "YOU WIN!" in accent green, or "GAME OVER" in
     * apple red. Centered within the column.
     */
    private JComponent buildHeadline(boolean won) {
        JLabel headline = new JLabel(
                "<html><div style='text-align:center;'>"
                        + (won
                        ? "<span style='color:#7bd88f;'>YOU WIN!</span>"
                        : "<span style='color:#e23b3b;'>GAME OVER</span>")
                        + "</div></html>");
        headline.setFont(headline.getFont().deriveFont(Font.BOLD, 54f));
        headline.setForeground(TEXT_LIGHT);
        headline.setAlignmentX(CENTER_ALIGNMENT);
        return headline;
    }

    /*
     * A large mascot sprite under the headline, drawn with the same shared Art
     * artwork as the board: the proud snake head on a win, the catching chaser
     * monster on a loss. Kept consistent with the rest of the game's look.
     */
    private JComponent buildMascot(boolean won) {
        final String kind = won ? Art.KIND_SNAKE : Art.KIND_CHASE;
        final Direction facing = won ? Direction.RIGHT : Direction.DOWN;
        JComponent icon = new JComponent() {
            {
                setPreferredSize(new Dimension(72, 72));
            }

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                Art.drawKind(g2, kind, 0, 0, 72, facing, 0L);
                g2.dispose();
            }
        };
        icon.setOpaque(false);
        icon.setAlignmentX(CENTER_ALIGNMENT);
        return icon;
    }

    /*
     * A friendly sub-message under the headline.
     */
    private JComponent buildMessage(boolean won) {
        String text = won
                ? "<html><div style='text-align:center;'>"
                + "You cleared all three levels &mdash; brilliant work!</div></html>"
                : "<html><div style='text-align:center;'>"
                + "The snake got caught. Shake it off and give it another go!</div></html>";
        JLabel message = new JLabel(text);
        message.setFont(message.getFont().deriveFont(Font.PLAIN, 18f));
        message.setForeground(TEXT_DIM);
        message.setAlignmentX(CENTER_ALIGNMENT);
        return message;
    }

    /*
     * A translucent card listing the run's final stats. A win shows total
     * apples and elapsed time; a loss also shows the level reached.
     */
    private JComponent buildStatsCard(boolean won, int level, int apples,
                                      long elapsedMillis) {
        JPanel card = new JPanel();
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(cardBorder());

        JLabel heading = headingLabel(won ? "Your Run" : "Run Summary");
        card.add(heading);
        card.add(Box.createVerticalStrut(12));

        if (!won) {
            card.add(statRow("Level reached", "Level " + level));
            card.add(Box.createVerticalStrut(8));
        }
        card.add(statRow("Apples collected", String.valueOf(apples)));
        card.add(Box.createVerticalStrut(8));
        card.add(statRow("Elapsed time", formatTime(elapsedMillis)));

        centerAlign(card);
        return card;
    }

    /*
     * One label/value row inside the stats card.
     */
    private JComponent statRow(String label, String value) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE,
                row.getPreferredSize().height + 20));

        JLabel left = new JLabel(label);
        left.setFont(left.getFont().deriveFont(Font.PLAIN, 18f));
        left.setForeground(TEXT_DIM);

        JLabel right = new JLabel(value);
        right.setFont(right.getFont().deriveFont(Font.BOLD, 18f));
        right.setForeground(TEXT_LIGHT);

        row.add(left, BorderLayout.WEST);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    /*
     * Formats a whole-millisecond duration as MM:SS.
     */
    private String formatTime(long elapsedMillis) {
        long totalSeconds = elapsedMillis / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format("%02d:%02d", minutes, seconds);
    }

    /*
     * The primary Play Again button.
     */
    private JComponent buildPlayAgainButton() {
        JButton button = styledButton("PLAY AGAIN", BTN_BG, BTN_ROLLOVER, BTN_TEXT);
        button.addActionListener(e -> onPlayAgain.run());
        addFocusListenerToGrab(button);
        return button;
    }

    /*
     * The secondary Return to Title button.
     */
    private JComponent buildReturnToTitleButton() {
        JButton button = styledButton("RETURN TO TITLE", BTN2_BG, BTN2_ROLLOVER,
                BTN2_TEXT);
        button.addActionListener(e -> onReturnToTitle.run());
        return button;
    }

    /*
     * Builds a flat, rounded, hand-cursor button with a rollover tint, matching
     * the title screen's Start button.
     */
    private JButton styledButton(String text, Color bg, Color rollover, Color fg) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.BOLD, 20f));
        button.setForeground(fg);
        button.setBackground(bg);
        button.setFocusPainted(true);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(new EmptyBorder(12, 44, 12, 44));
        button.setRolloverEnabled(true);
        button.setAlignmentX(CENTER_ALIGNMENT);

        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                button.setBackground(rollover);
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                button.setBackground(bg);
            }
        });
        return button;
    }

    /*
     * Centers a fixed-height card horizontally within the BoxLayout column by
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
            if (c instanceof JComponent) {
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
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    // Grab window focus for the primary button when the end screen appears so
    // Enter/Space can trigger Play Again without a click.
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

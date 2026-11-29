package com.campusbites.ui;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.ui.FlatTabbedPaneUI;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.io.InputStream;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.FontUIResource;

/**
 * Campus Bites look, taken from the "Campus Bites Desktop" design: warm paper neutrals, white
 * cards with hairline borders, a dark cocoa ink for the main action and selected pills, small
 * tinted status tags, Instrument Sans for text and Bricolage Grotesque for headings.
 */
public final class Theme {
    // Design tokens (names kept stable for every screen; values follow the design file).
    public static final Color INK = Color.decode("#2E2925"),          // text, dark buttons, selected pills
            BROWN = INK,                                              // legacy name for the dark accent
            MUTED = Color.decode("#6B5E52"),                          // supporting text
            CREAM = Color.decode("#F7F4EE"),                          // page background
            SIDEBAR = Color.decode("#F1ECE3"),                        // sidebar and quiet fills
            SURFACE = Color.decode("#F1ECE3"),                        // selected rows, info boxes
            SOFT = Color.decode("#ECE4D6"),                           // soft buttons, avatars, neutral tags
            WHITE = Color.decode("#FFFFFF"),
            LINE = Color.decode("#E6E0D7"),                           // card and divider hairlines
            LINE_STRONG = Color.decode("#D9D1C5"),                    // control borders
            YELLOW = Color.decode("#E9B949"),                         // count badges, "only a few left"
            YELLOW_DEEP = Color.decode("#C98A12"),                    // unread dot
            YELLOW_SOFT = Color.decode("#F2EAD8"),                    // pending / reserved tag
            AMBER_INK = Color.decode("#6B5210"),
            GREEN = Color.decode("#2F5A35"), GREEN_SOFT = Color.decode("#E7EDE3"),
            RED = Color.decode("#8A3324"), RED_SOFT = Color.decode("#F4E1DC"),
            LIME = Color.decode("#8CC63F"), PINK = Color.decode("#F4A7B9");
    // Pastel tiles behind food icons, one per category.
    public static final Color TILE_MEALS = Color.decode("#F0E9D9"), TILE_SNACKS = Color.decode("#F4E1DC"),
            TILE_DRINKS = Color.decode("#E3ECEF"), TILE_DESSERTS = Color.decode("#E7EDE3");
    public static final int SPACE = 8, FIELD_HEIGHT = 42, RADIUS = 16, CONTROL_ARC = 10;
    public static final Font BODY, MEDIUM, BOLD, DISPLAY, SMALL, TITLE;

    static {
        Font regular = load("InstrumentSans-Regular.ttf"), medium = load("InstrumentSans-Medium.ttf"),
                semibold = load("InstrumentSans-SemiBold.ttf"), display = load("BricolageGrotesque-SemiBold.ttf");
        BODY = regular != null ? regular.deriveFont(14f) : new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        MEDIUM = medium != null ? medium.deriveFont(14f) : BODY.deriveFont(Font.BOLD);
        BOLD = semibold != null ? semibold.deriveFont(14f) : BODY.deriveFont(Font.BOLD);
        DISPLAY = display != null ? display.deriveFont(32f) : BOLD.deriveFont(32f);
        SMALL = BODY.deriveFont(12f);
        TITLE = DISPLAY.deriveFont(32f);
    }
    private Theme() {}

    private static Font load(String file) {
        try (InputStream in = Theme.class.getResourceAsStream("/fonts/" + file)) {
            if (in == null) return null;
            Font font = Font.createFont(Font.TRUETYPE_FONT, in);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
            return font;
        } catch (Exception missing) { return null; }
    }

    static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    public static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new FontUIResource(BODY));
        UIManager.put("Panel.background", CREAM);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Component.arc", CONTROL_ARC);
        UIManager.put("TextComponent.arc", CONTROL_ARC);
        UIManager.put("Component.focusWidth", 2);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", new Color(46, 41, 37, 40));
        UIManager.put("Component.borderColor", LINE_STRONG);
        UIManager.put("Component.focusedBorderColor", MUTED);
        UIManager.put("Component.hoverBorderColor", MUTED);

        UIManager.put("Button.arc", CONTROL_ARC);
        UIManager.put("Button.background", WHITE);
        UIManager.put("Button.foreground", INK);
        UIManager.put("Button.borderColor", LINE_STRONG);
        UIManager.put("Button.hoverBorderColor", MUTED);
        UIManager.put("Button.hoverBackground", Color.decode("#FAF7F1"));
        UIManager.put("Button.pressedBackground", SURFACE);
        UIManager.put("Button.focusedBorderColor", INK);
        UIManager.put("Button.default.borderColor", LINE_STRONG);
        UIManager.put("Button.borderWidth", 1);
        UIManager.put("Button.disabledText", Color.decode("#9C9184"));
        UIManager.put("Button.disabledBackground", SOFT);
        UIManager.put("Button.disabledBorderColor", SOFT);

        // Filter chips: white pills with a hairline; the chosen one is dark.
        UIManager.put("ToggleButton.arc", 999);
        UIManager.put("ToggleButton.background", WHITE);
        UIManager.put("ToggleButton.foreground", INK);
        UIManager.put("ToggleButton.borderColor", LINE_STRONG);
        UIManager.put("ToggleButton.hoverBackground", Color.decode("#FAF7F1"));
        UIManager.put("ToggleButton.pressedBackground", SURFACE);
        UIManager.put("ToggleButton.selectedBackground", INK);
        UIManager.put("ToggleButton.selectedForeground", CREAM);

        for (String key : new String[]{"TextField", "PasswordField", "FormattedTextField", "TextArea", "ComboBox", "Spinner"})
            UIManager.put(key + ".background", WHITE);
        UIManager.put("TextField.placeholderForeground", Color.decode("#8C8073"));
        UIManager.put("ComboBox.buttonBackground", WHITE);
        UIManager.put("ComboBox.buttonArrowColor", INK);
        UIManager.put("ComboBox.selectionBackground", SURFACE);
        UIManager.put("ComboBox.selectionForeground", INK);
        UIManager.put("ComboBox.padding", new Insets(4, 10, 4, 6));
        UIManager.put("List.selectionBackground", SURFACE);
        UIManager.put("List.selectionForeground", INK);
        UIManager.put("CheckBox.icon.selectedBackground", INK);
        UIManager.put("CheckBox.icon.selectedBorderColor", INK);
        UIManager.put("CheckBox.icon.checkmarkColor", CREAM);
        UIManager.put("CheckBox.icon.borderColor", Color.decode("#B9AFA2"));
        UIManager.put("CheckBox.icon.focusedBorderColor", INK);
        UIManager.put("CheckBox.icon.hoverBorderColor", MUTED);
        UIManager.put("CheckBox.arc", 5);

        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.track", new Color(0, 0, 0, 0));
        UIManager.put("ScrollBar.thumb", Color.decode("#DCD4C8"));
        UIManager.put("ScrollBar.hoverThumbColor", Color.decode("#C9BFB1"));
        UIManager.put("ScrollBar.showButtons", false);

        UIManager.put("Table.rowHeight", 46);
        UIManager.put("Table.background", WHITE);
        UIManager.put("Table.selectionBackground", SURFACE);
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("Table.selectionInactiveBackground", SURFACE);
        UIManager.put("Table.selectionInactiveForeground", INK);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.gridColor", Color.decode("#EFEAE2"));
        UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
        UIManager.put("TableHeader.background", WHITE);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.height", 40);
        UIManager.put("TableHeader.separatorColor", WHITE);
        UIManager.put("TableHeader.bottomSeparatorColor", LINE);

        UIManager.put("TabbedPane.tabsOpaque", false);
        UIManager.put("TabbedPane.foreground", INK);
        UIManager.put("TabbedPane.selectedForeground", CREAM);
        UIManager.put("TabbedPane.font", new FontUIResource(MEDIUM));
        UIManager.put("TabbedPane.tabHeight", 44);
        UIManager.put("TabbedPane.tabInsets", new Insets(4, 18, 4, 18));
        UIManager.put("TabbedPane.contentSeparatorHeight", 0);
        UIManager.put("TabbedPane.hoverColor", new Color(0, 0, 0, 0));
        UIManager.put("TabbedPane.focusColor", new Color(0, 0, 0, 0));
        UIManager.put("TabbedPaneUI", PillTabs.class.getName());

        UIManager.put("SplitPane.background", CREAM);
        UIManager.put("SplitPaneDivider.gripColor", CREAM);
        UIManager.put("SplitPane.dividerSize", 16);
        UIManager.put("OptionPane.background", WHITE);
        UIManager.put("ToolTip.background", INK);
        UIManager.put("ToolTip.foreground", CREAM);

        installHover();
    }

    // Layout helpers --------------------------------------------------------------------------

    public static JPanel column() {
        JPanel panel = new JPanel() {
            @Override protected void addImpl(Component component, Object constraints, int index) {
                if (component instanceof JComponent child) child.setAlignmentX(LEFT_ALIGNMENT);
                super.addImpl(component, constraints, index);
            }
        };
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    public static JPanel row(Component... children) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        panel.setOpaque(false);
        for (Component child : children) panel.add(child);
        return panel;
    }

    /** Headings 18px and up use Bricolage Grotesque, smaller ones Instrument Sans semibold. Text is never changed. */
    public static JLabel heading(String text, int size) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
        label.setForeground(INK);
        label.setFont(headingFont(size));
        return label;
    }

    public static Font headingFont(int size) {
        if (size >= 18) return DISPLAY.deriveFont((float) Math.min(size, 34));
        return BOLD.deriveFont((float) size);
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = label(text); label.setForeground(MUTED); label.setFont(BODY.deriveFont(13f));
        return label;
    }

    public static JLabel caption(String text) {
        JLabel label = label(text); label.setForeground(MUTED); label.setFont(BODY.deriveFont(12f));
        return label;
    }

    public static JTextArea prose(String text) {
        JTextArea area = new JTextArea(text);
        area.setFont(BODY);
        area.setForeground(INK);
        area.setOpaque(false);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFocusable(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
    }

    public static JComponent empty(String title, String explanation, String action, Runnable next) {
        Card card = new Card();
        card.setBorder(new EmptyBorder(26, 26, 26, 26));
        JPanel text = column();
        text.add(heading(title, 20)); text.add(Box.createVerticalStrut(8));
        JTextArea body = prose(explanation); body.setForeground(MUTED); text.add(body);
        card.add(text);
        if (action != null) { JPanel actions = row(button(action, next)); ((FlowLayout) actions.getLayout()).setHgap(0); card.add(actions, BorderLayout.SOUTH); }
        return card;
    }

    /** A thin horizontal divider. */
    public static JComponent divider() {
        JSeparator line = new JSeparator();
        line.setForeground(LINE); line.setBackground(LINE);
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return line;
    }

    // Status tags -----------------------------------------------------------------------------

    /** Order, account and listing states as small tinted tags. The label keeps the status text unchanged. */
    public static JLabel status(String value) {
        String normalized = value.toUpperCase(java.util.Locale.ROOT).replace(' ', '_');
        Color color = switch (normalized) {
            case "APPROVED", "COMPLETED", "ACTIVE", "VISIBLE", "READY_FOR_PICKUP" -> GREEN;
            case "SUSPENDED", "REJECTED", "CANCELLED", "HIDDEN", "ACCOUNT_SUSPENDED", "ADMINISTRATIVELY_HIDDEN" -> RED;
            case "ACCEPTED", "PREPARING", "NOT_APPLIED", "REMOVED" -> SOFT;
            default -> YELLOW;
        };
        return badge(friendly(value), color);
    }

    /** "NOT_APPLIED" → "Not applied", "READY FOR PICKUP" → "Ready for pickup"; mixed-case text is kept. */
    public static String friendly(String value) {
        String text = value.replace('_', ' ').strip();
        if (text.isEmpty() || !text.equals(text.toUpperCase(java.util.Locale.ROOT))) return text;
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** Small 6px-radius tag. Brand colours map to the design's soft tints with dark text. */
    public static JLabel badge(String text, Color color) {
        Color fill, ink;
        if (color.equals(GREEN)) { fill = GREEN_SOFT; ink = GREEN; }
        else if (color.equals(RED)) { fill = RED_SOFT; ink = RED; }
        else if (color.equals(YELLOW)) { fill = YELLOW_SOFT; ink = AMBER_INK; }
        else if (color.equals(INK)) { fill = INK; ink = CREAM; }
        else { fill = SOFT; ink = Color.decode("#4A4740"); }
        Pill label = new Pill(text, fill, 6);
        label.setForeground(ink);
        label.setFont(MEDIUM.deriveFont(12f));
        return label;
    }

    /** Round count badge, as on the Messages nav item. */
    public static JLabel count(String text) {
        Pill label = new Pill(text, YELLOW, 999);
        label.setForeground(INK); label.setFont(BOLD.deriveFont(11.5f));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setBorder(new EmptyBorder(2, 7, 2, 7));
        return label;
    }

    static final class Pill extends JLabel {
        private Color fill;
        private final int arc;
        Pill(String text, Color fill, int arc) {
            super(text); this.fill = fill; this.arc = arc;
            putClientProperty("html.disable", true);
            setBorder(new EmptyBorder(3, 8, 3, 8));
        }
        void setFill(Color color) { fill = color; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int a = Math.min(arc, getHeight());
            g.setColor(fill); g.fillRoundRect(0, 0, getWidth(), getHeight(), a, a);
            g.dispose();
            super.paintComponent(graphics);
        }
        @Override public Dimension getMaximumSize() { return getPreferredSize(); }
    }

    // Tables ----------------------------------------------------------------------------------

    public static void table(JTable table) {
        table.setRowHeight(46);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowVerticalLines(false);
        table.getTableHeader().setFont(MEDIUM.deriveFont(12.5f));
        table.getTableHeader().setReorderingAllowed(false);
        // Column headings use the same 14px left inset as the cells, so each heading sits over its column.
        table.getTableHeader().setDefaultRenderer((grid, value, selected, focus, row, column) -> {
            JLabel head = new JLabel(value == null ? "" : value.toString());
            head.putClientProperty("html.disable", true);
            head.setFont(MEDIUM.deriveFont(12.5f)); head.setForeground(MUTED);
            head.setOpaque(true); head.setBackground(WHITE);
            head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(0, 14, 0, 14)));
            if (grid.getRowSorter() != null) for (RowSorter.SortKey key : grid.getRowSorter().getSortKeys())
                if (key.getColumn() == grid.convertColumnIndexToModel(column) && key.getSortOrder() != SortOrder.UNSORTED) {
                    head.setIcon(new Icons(key.getSortOrder() == SortOrder.ASCENDING ? "chevron-up" : "chevron-down", 12, MUTED));
                    head.setHorizontalTextPosition(SwingConstants.LEFT); head.setIconTextGap(4);
                }
            return head;
        });
        table.getAccessibleContext().setAccessibleDescription("Select a row to view its details and available actions.");
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable grid, Object value, boolean selected, boolean focus, int row, int column) {
                String text = value == null ? "" : value.toString();
                String state = text.toUpperCase(java.util.Locale.ROOT).replace(' ', '_');
                if (java.util.Set.of("Account", "Seller", "Status", "State").contains(grid.getColumnName(column))
                        && java.util.Set.of("ACTIVE", "SUSPENDED", "APPROVED", "REJECTED", "PENDING", "ACCEPTED", "PREPARING",
                        "READY_FOR_PICKUP", "COMPLETED", "CANCELLED", "HIDDEN", "VISIBLE", "NOT_APPLIED", "OUT_OF_STOCK", "REMOVED").contains(state)) {
                    JLabel pill = status(text);
                    JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, Math.max(0, (grid.getRowHeight() - pill.getPreferredSize().height) / 2)));
                    cell.setBackground(selected ? SURFACE : WHITE);
                    cell.add(pill);
                    return cell;
                }
                JLabel label = (JLabel) super.getTableCellRendererComponent(grid, value, selected, false, row, column);
                label.putClientProperty("html.disable", true); label.setToolTipText(text);
                label.setBorder(new EmptyBorder(0, 14, 0, 14));
                label.setOpaque(true); label.setBackground(selected ? SURFACE : WHITE);
                label.setForeground(column == 0 ? INK : MUTED);
                label.setFont(column == 0 ? MEDIUM.deriveFont(13.5f) : BODY.deriveFont(13.5f));
                return label;
            }
        });
    }

    /** White card holding a table, so tables sit on the page like every other card. */
    public static JScrollPane tableScroll(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(new RoundBorder(LINE, RADIUS));
        scroll.getViewport().setBackground(WHITE);
        scroll.setBackground(WHITE);
        return scroll;
    }

    // Buttons ---------------------------------------------------------------------------------

    /** Outline button: white with a hairline. The default for most actions. */
    public static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(8, 16, 8, 16));
        button.setFont(MEDIUM.deriveFont(14f));
        button.addActionListener(event -> action.run());
        return button;
    }

    /** The one strong action on a screen: dark ink fill. */
    public static JButton primary(String text, Runnable action) {
        JButton button = button(text, action);
        button.setBackground(INK);
        button.setForeground(CREAM);
        button.putClientProperty("FlatLaf.style", "borderColor:" + hex(INK) + "; hoverBorderColor:#45403a; hoverBackground:#45403a;"
                + " pressedBackground:#1f1b18; focusedBorderColor:" + hex(MUTED)
                + "; disabledBackground:" + hex(SOFT) + "; disabledBorderColor:" + hex(SOFT) + "; disabledText:#8c8073");
        return button;
    }

    /** Legacy name for the dark button. */
    public static JButton dark(String text, Runnable action) { return primary(text, action); }

    /** Soft beige button, used for secondary saves such as "Save name". */
    public static JButton soft(String text, Runnable action) {
        JButton button = button(text, action);
        button.setBackground(SOFT); button.setForeground(INK);
        button.putClientProperty("FlatLaf.style", "borderColor:" + hex(SOFT) + "; hoverBackground:#e3d9c8; hoverBorderColor:#e3d9c8; pressedBackground:#d9cdb9");
        return button;
    }

    /** Outline button with a red label, for cancelling or rejecting. */
    public static JButton danger(String text, Runnable action) {
        JButton button = button(text, action);
        button.setForeground(RED);
        button.putClientProperty("FlatLaf.style", "hoverBorderColor:" + hex(RED) + "; hoverBackground:#fbf3f1");
        return button;
    }

    /** Borderless text button, like a link. */
    public static JButton link(String text, Runnable action) {
        JButton button = button(text, action);
        button.putClientProperty("JButton.buttonType", "borderless");
        button.setForeground(INK); button.setMargin(new Insets(4, 0, 4, 0));
        return button;
    }

    /** Square icon-only button (the bell in the header). */
    public static JButton iconButton(String icon, String accessibleName, Runnable action) {
        JButton button = button("", action);
        button.setIcon(Icons.of(icon, 18));
        button.setToolTipText(accessibleName);
        button.getAccessibleContext().setAccessibleName(accessibleName);
        button.setMargin(new Insets(11, 11, 11, 11));
        button.putClientProperty("JButton.buttonType", "square");
        button.putClientProperty("FlatLaf.style", "arc:12");
        return button;
    }

    /** A pill filter chip. */
    public static JToggleButton chip(String text) {
        JToggleButton chip = new JToggleButton(text);
        chip.setFont(MEDIUM.deriveFont(14f));
        chip.setMargin(new Insets(7, 14, 7, 14));
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.putClientProperty("JButton.buttonType", "roundRect");
        return chip;
    }

    /** A checkbox drawn as a selectable pill (the category picks in the seller application). */
    public static JCheckBox chipCheck(String text) {
        JCheckBox box = new JCheckBox(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int h = getHeight() - 1;
                g.setColor(isSelected() ? INK : getModel().isRollover() ? Color.decode("#FAF7F1") : WHITE); g.fillRoundRect(0, 0, getWidth() - 1, h, h, h);
                if (!isSelected()) { g.setColor(isFocusOwner() ? MUTED : LINE_STRONG); g.drawRoundRect(0, 0, getWidth() - 1, h, h, h); }
                g.setFont(getFont()); g.setColor(isSelected() ? CREAM : INK);
                FontMetrics m = g.getFontMetrics();
                g.drawString(getText(), (getWidth() - m.stringWidth(getText())) / 2, (getHeight() + m.getAscent() - m.getDescent()) / 2);
                g.dispose();
            }
            @Override public Dimension getPreferredSize() {
                FontMetrics m = getFontMetrics(getFont()); return new Dimension(m.stringWidth(getText()) + 30, 36);
            }
        };
        box.setFont(MEDIUM.deriveFont(14f)); box.setOpaque(false); box.setRolloverEnabled(true);
        box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        box.addItemListener(e -> box.repaint());
        return box;
    }

    /** Caption over a value, as in the profile's "Student ID" block. */
    public static JComponent fact(String caption, String value) {
        JPanel box = column();
        box.add(caption(caption)); box.add(Box.createVerticalStrut(3));
        JLabel v = label(value); v.setFont(BODY.deriveFont(15f)); box.add(v);
        return box;
    }

    public static JScrollPane scroll(Component component) {
        // Non-scrollable content is wrapped so it always fits the viewport's width (no hidden right edge).
        if (!(component instanceof Scrollable)) component = new FitWidth(component);
        JScrollPane scroll = new JScrollPane(component);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        return scroll;
    }

    /** A panel that follows its viewport's width and scrolls only vertically. */
    static final class FitWidth extends JPanel implements Scrollable {
        FitWidth(Component content) { super(new BorderLayout()); setOpaque(false); add(content); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(24, visible.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && viewport.getHeight() > getPreferredSize().height;
        }
    }

    /** Search field with a magnifier, 10px radius, as in the design. */
    public static void searchField(JTextField field) {
        field.putClientProperty("JTextField.leadingIcon", new Icons("search", 16, MUTED));
        field.putClientProperty("JTextField.padding", new Insets(0, 6, 0, 6));
        field.setFont(BODY.deriveFont(14f));
    }

    // Cards -----------------------------------------------------------------------------------

    /** White rounded card with a hairline border; hoverable cards darken their border under the pointer. */
    public static class Card extends JPanel {
        private Color fill;
        private Color line = LINE;
        private boolean hoverable, hovered;
        private int radius = RADIUS;
        public Card(LayoutManager layout, Color fill) {
            super(layout);
            this.fill = fill;
            setOpaque(false);
            setBorder(new EmptyBorder(20, 20, 20, 20));
        }
        public Card() { this(new BorderLayout(12, 12), WHITE); }
        public Card hoverable() { hoverable = true; setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return this; }
        public Card radius(int value) { radius = value; return this; }
        public Card line(Color value) { line = value; return this; }
        public void setFill(Color color) { fill = color; repaint(); }
        void setHovered(boolean value) { if (hoverable && hovered != value) { hovered = value; hoverChanged(value); repaint(); } }
        /** Hook for cards that restyle their content on hover. */
        protected void hoverChanged(boolean hovered) {}
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 1, h = getHeight() - 1;
            if (hovered) { g.setColor(new Color(43, 33, 24, 14)); g.fillRoundRect(0, 3, w, h - 1, radius + 2, radius + 2); }
            g.setColor(fill);
            g.fillRoundRect(0, hovered ? -1 : 0, w, h, radius, radius);
            if (line != null) {
                g.setColor(hovered ? LINE_STRONG : line);
                g.drawRoundRect(0, hovered ? -1 : 0, w, h, radius, radius);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Rounded hairline border for scroll panes and boxes. */
    public static final class RoundBorder extends AbstractBorder {
        private final Color color; private final int arc;
        public RoundBorder(Color color, int arc) { this.color = color; this.arc = arc; }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color); g.drawRoundRect(x, y, w - 1, h - 1, arc, arc); g.dispose();
        }
        @Override public Insets getBorderInsets(Component c) { return new Insets(arc / 3, 2, arc / 3, 2); }
    }

    // Tabs ------------------------------------------------------------------------------------

    /** Tabs drawn as pills: the selected tab is dark, the others white with a hairline. */
    public static final class PillTabs extends FlatTabbedPaneUI {
        public static javax.swing.plaf.ComponentUI createUI(JComponent c) { return new PillTabs(); }
        @Override protected void paintTab(Graphics graphics, int placement, Rectangle[] rects, int index, Rectangle iconRect, Rectangle textRect) {
            Rectangle r = rects[index];
            boolean selected = tabPane.getSelectedIndex() == index;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int px = r.x + 4, py = r.y + 5, pw = r.width - 8, ph = r.height - 10;
            g.setColor(selected ? INK : WHITE); g.fillRoundRect(px, py, pw, ph, ph, ph);
            if (!selected) { g.setColor(LINE_STRONG); g.drawRoundRect(px, py, pw - 1, ph - 1, ph, ph); }
            g.dispose();
            super.paintTab(graphics, placement, rects, index, iconRect, textRect);
        }
        @Override protected void paintTabBackground(Graphics g, int placement, int index, int x, int y, int w, int h, boolean selected) {}
        @Override protected void paintTabSelection(Graphics g, int placement, int index, int x, int y, int w, int h) {}
        @Override protected void paintContentBorder(Graphics g, int placement, int selectedIndex) {}
        @Override protected void installDefaults() {
            super.installDefaults();
            tabPane.setOpaque(false);
        }
    }

    private static boolean hoverInstalled;
    private static Card hoveredCard;

    /** One listener for every hoverable card, so children (labels, art, buttons) never break the hover. */
    private static void installHover() {
        if (hoverInstalled) return;
        hoverInstalled = true;
        AWTEventListener listener = event -> {
            if (!(event instanceof MouseEvent mouse) || !(mouse.getSource() instanceof Component source)) return;
            int id = mouse.getID();
            if (id != MouseEvent.MOUSE_MOVED && id != MouseEvent.MOUSE_ENTERED && id != MouseEvent.MOUSE_EXITED) return;
            Card target = null;
            if (id != MouseEvent.MOUSE_EXITED) {
                Component c = source;
                while (c != null) { if (c instanceof Card card && card.hoverable) { target = card; break; } c = c.getParent(); }
            }
            if (target != hoveredCard) {
                if (hoveredCard != null) hoveredCard.setHovered(false);
                hoveredCard = target;
                if (target != null) target.setHovered(true);
            }
        };
        try { Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK); }
        catch (SecurityException ignored) {}
    }
}

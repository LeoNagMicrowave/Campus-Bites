package com.campusbites.ui;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Shared Campus Bites colors and desktop components. */
public final class Theme {
    public static final Color CREAM = Color.decode("#F7F2D3"), WHITE = Color.decode("#FFFDFD"),
            YELLOW = Color.decode("#FFCF3D"), RED = Color.decode("#E2422B"),
            GREEN = Color.decode("#2F7D3A"), BLUE = Color.decode("#2F4B80"),
            LIME = Color.decode("#8CC63F"), PINK = Color.decode("#F4A7B9"), INK = Color.decode("#26231E");
    public static final int SPACE = 8, FIELD_HEIGHT = 40, RADIUS = 20;
    public static final Font BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    public static final Font SMALL = BODY.deriveFont(12f);
    public static final Font TITLE = BODY.deriveFont(Font.BOLD, 28f);
    public static final Color MUTED = Color.decode("#686254");
    private Theme() {}

    public static void install() {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", BODY);
        UIManager.put("Panel.background", CREAM);
        UIManager.put("Label.foreground", INK);
        UIManager.put("Button.arc", 22);
        UIManager.put("Component.arc", 18);
        UIManager.put("TextComponent.arc", 18);
        UIManager.put("Component.focusColor", YELLOW);
        UIManager.put("Button.background", WHITE);
        UIManager.put("Button.borderColor", INK);
        UIManager.put("Button.default.borderColor", INK);
        UIManager.put("Button.borderWidth", 1);
        UIManager.put("ToggleButton.selectedBackground", YELLOW);
        UIManager.put("TextField.background", WHITE);
        UIManager.put("PasswordField.background", WHITE);
        UIManager.put("ScrollPane.border", BorderFactory.createEmptyBorder());
        UIManager.put("Table.rowHeight", 38);
        UIManager.put("Table.selectionBackground", YELLOW);
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.gridColor", CREAM);
        UIManager.put("TabbedPane.selectedBackground", YELLOW);
    }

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
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        panel.setOpaque(false);
        for (Component child : children) panel.add(child);
        return panel;
    }

    public static JLabel heading(String text, int size) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
        label.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        return label;
    }

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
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
        return area;
    }

    public static JComponent empty(String title, String explanation, String action, Runnable next) {
        Card card = new Card();
        JPanel text = column();
        text.add(heading(title, 24)); text.add(Box.createVerticalStrut(12));
        text.add(prose(explanation));
        card.add(text);
        if (action != null) card.add(primary(action, next), BorderLayout.SOUTH);
        return card;
    }

    public static JLabel status(String value) {
        String normalized = value.toUpperCase(java.util.Locale.ROOT).replace(' ', '_');
        Color color = switch (normalized) {
            case "APPROVED", "COMPLETED", "ACTIVE", "VISIBLE" -> GREEN;
            case "SUSPENDED", "REJECTED", "CANCELLED", "HIDDEN", "ACCOUNT_SUSPENDED", "ADMINISTRATIVELY_HIDDEN" -> RED;
            case "READY_FOR_PICKUP", "ACCEPTED" -> BLUE;
            default -> YELLOW;
        };
        return badge(value.replace('_', ' '), color);
    }

    public static void table(JTable table) {
        table.setRowHeight(38);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setFont(BODY.deriveFont(Font.BOLD));
        table.getAccessibleContext().setAccessibleDescription("Select a row to view its details and available actions.");
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable grid, Object value, boolean selected, boolean focus, int row, int column) {
                String text = value == null ? "" : value.toString();
                String state = text.toUpperCase(java.util.Locale.ROOT).replace(' ', '_');
                if (java.util.Set.of("Account", "Seller", "Status", "State").contains(grid.getColumnName(column))
                        && java.util.Set.of("ACTIVE", "SUSPENDED", "APPROVED", "REJECTED", "PENDING", "ACCEPTED", "PREPARING",
                        "READY_FOR_PICKUP", "COMPLETED", "CANCELLED", "HIDDEN", "VISIBLE", "NOT_APPLIED").contains(state)) {
                    JPanel cell = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
                    cell.setBackground(selected ? YELLOW : WHITE);
                    JLabel badge = status(text); badge.setFont(SMALL); badge.setBorder(new EmptyBorder(4, 6, 4, 6)); cell.add(badge);
                    return cell;
                }
                JLabel label = (JLabel) super.getTableCellRendererComponent(grid, value, selected, focus, row, column);
                label.putClientProperty("html.disable", true); label.setToolTipText(text);
                return label;
            }
        });
    }

    public static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(10, 16, 10, 16));
        button.addActionListener(event -> action.run());
        return button;
    }

    public static JButton primary(String text, Runnable action) {
        JButton button = button(text, action);
        button.setBackground(YELLOW);
        button.setForeground(INK);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        return button;
    }

    public static JScrollPane scroll(Component component) {
        JScrollPane scroll = new JScrollPane(component);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        return scroll;
    }

    public static JLabel badge(String text, Color color) {
        JLabel label = new JLabel(text);
        label.putClientProperty("html.disable", true);
        label.setOpaque(true);
        label.setBackground(color);
        label.setForeground(color.equals(BLUE) || color.equals(GREEN) || color.equals(RED) ? WHITE : INK);
        label.setBorder(new EmptyBorder(6, 10, 6, 10));
        return label;
    }

    public static class Card extends JPanel {
        private final Color fill;
        public Card(LayoutManager layout, Color fill) {
            super(layout);
            this.fill = fill;
            setOpaque(false);
            setBorder(new EmptyBorder(18, 18, 18, 18));
        }
        public Card() { this(new BorderLayout(12, 12), WHITE); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 24, 24);
            g.setColor(INK);
            g.setStroke(new BasicStroke(2));
            g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 24, 24);
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}

package com.campusbites.ui;

import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.Product;
import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.List;
import javax.swing.*;

/**
 * Shared purchase/sales browser, laid out like the design's "My orders": filter chips with counts,
 * a list card of orders, and a pickup slip for the selected one. History mode shows the same
 * orders grouped by month. All service work runs outside the event thread.
 */
public final class OrdersPanel extends JPanel {
    private final AppWindow app;
    private final boolean seller, history;
    private final long actor, screen;
    private final DefaultListModel<Object> model = new DefaultListModel<>();
    private final JList<Object> list = new JList<>(model);
    private final JPanel details = new JPanel(new BorderLayout());
    private final JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final JComboBox<Object> status = new JComboBox<>();
    private final JComboBox<String> sort = new JComboBox<>(new String[]{"Newest first", "Oldest first"});
    private final JLabel count = Theme.muted("Loading orders…");
    private final Map<Long, FoodArt> thumbnails = new HashMap<>();
    private final Map<Long, String> categories = new HashMap<>();
    private List<Order> loaded = List.of();
    private OrderStatus chipFilter;
    private long request;
    private boolean busy;
    private static final DateTimeFormatter PICKUP_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);

    /** A month divider in history mode. */
    private record Header(String month, String summary) {}

    public OrdersPanel(AppWindow app, boolean seller, boolean history) {
        super(new BorderLayout(16, 16));
        setOpaque(false);
        this.app = app; this.seller = seller; this.history = history;
        actor = app.user().id(); screen = app.screenVersion();
        status.addItem("All statuses");
        for (OrderStatus value : OrderStatus.values()) status.addItem(value);
        status.setPreferredSize(new Dimension(170, 40)); sort.setPreferredSize(new Dimension(150, 40));
        status.getAccessibleContext().setAccessibleName("Status"); sort.getAccessibleContext().setAccessibleName("Sort");

        JPanel controls = new JPanel(new BorderLayout(12, 0)); controls.setOpaque(false);
        chips.setOpaque(false);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); right.setOpaque(false);
        if (history) {
            controls.add(count, BorderLayout.WEST);
            right.add(Theme.muted("Status")); right.add(status);
        } else {
            controls.add(chips, BorderLayout.WEST);
            right.add(Theme.muted("Sort")); right.add(sort);
            right.add(Theme.iconButton("refresh", "Refresh orders", this::refresh));
        }
        controls.add(right, BorderLayout.EAST);
        add(controls, BorderLayout.NORTH);

        list.setOpaque(true); list.setBackground(Theme.WHITE);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer((items, value, index, selected, focus) -> value instanceof Header header ? headerRow(header)
                : history ? historyRow((Order) value) : orderRow((Order) value, selected));
        list.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            if (list.getSelectedValue() instanceof Header) { list.clearSelection(); return; }
            if (!history) showDetails(list.getSelectedValue() instanceof Order order ? order : null);
        });
        list.setFixedCellWidth(200);
        Theme.Card listCard = new Theme.Card(new BorderLayout(), Theme.WHITE);
        listCard.setBorder(BorderFactory.createEmptyBorder(history ? 4 : 8, history ? 20 : 8, history ? 12 : 8, history ? 20 : 8));
        listCard.add(list);
        JPanel listHolder = new JPanel(new BorderLayout()); listHolder.setOpaque(false); listHolder.add(listCard, BorderLayout.NORTH);
        listHolder.setMinimumSize(new Dimension(260, 120));
        if (history) add(Theme.scroll(listHolder));
        else {
            details.setOpaque(false);
            JPanel detailsHolder = new JPanel(new BorderLayout()); detailsHolder.setOpaque(false);
            detailsHolder.add(Theme.scroll(details)); detailsHolder.setPreferredSize(new Dimension(340, 200));
            JPanel body = new JPanel(new BorderLayout(16, 0)); body.setOpaque(false);
            body.add(Theme.scroll(listHolder)); body.add(detailsHolder, BorderLayout.EAST);
            add(body);
        }
        status.addActionListener(e -> applyFilter()); sort.addActionListener(e -> applyFilter());
        if (!history) showDetails(null);
        refresh();
    }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    public void refresh() {
        if (!current() || busy) return;
        long token = ++request;
        Tasks.run(this, () -> {
            List<Order> orders = seller ? app.service().sellerOrders(actor) : app.service().buyerOrders(actor);
            Map<Long, String> found = new HashMap<>();
            try {
                List<Product> products = seller ? app.service().productsBySeller(actor) : app.service().browse("", "All");
                for (Product p : products) found.put(p.id(), p.category());
            } catch (RuntimeException unavailable) { /* icons fall back to the name */ }
            return Map.entry(orders, found);
        }, result -> {
            if (!current() || request != token) return;
            categories.putAll(result.getValue());
            loaded = result.getKey(); rebuildChips(); applyFilter();
        });
    }

    // Filters ---------------------------------------------------------------------------------

    private void rebuildChips() {
        if (history) return;
        chips.removeAll();
        ButtonGroup group = new ButtonGroup();
        chips.add(chip("All", loaded.size(), null, group));
        for (OrderStatus value : OrderStatus.values()) {
            long n = loaded.stream().filter(o -> o.status() == value).count();
            if (n > 0) chips.add(chip(shortName(value), n, value, group));
        }
        if (chipFilter != null && loaded.stream().noneMatch(o -> o.status() == chipFilter)) chipFilter = null;
        chips.revalidate(); chips.repaint();
    }

    private JToggleButton chip(String name, long n, OrderStatus value, ButtonGroup group) {
        JToggleButton chip = Theme.chip(name + "  " + n);
        chip.getAccessibleContext().setAccessibleName(name + ", " + n + " orders");
        chip.setSelected(Objects.equals(chipFilter, value));
        chip.addActionListener(e -> { chipFilter = value; applyFilter(); });
        group.add(chip);
        return chip;
    }

    private static String shortName(OrderStatus value) { return value == OrderStatus.READY_FOR_PICKUP ? "Ready" : value.toString(); }

    private void applyFilter() {
        Object picked = list.getSelectedValue();
        Object statusPick = status.getSelectedItem();
        List<Order> visible = new ArrayList<>(loaded.stream()
                .filter(order -> history ? !(statusPick instanceof OrderStatus f) || order.status() == f : chipFilter == null || order.status() == chipFilter)
                .toList());
        Comparator<Order> comparator = Comparator.comparing(Order::createdAt).thenComparingLong(Order::id);
        visible.sort(history || sort.getSelectedIndex() == 0 ? comparator.reversed() : comparator);
        model.clear();
        if (history) {
            Map<String, List<Order>> months = new LinkedHashMap<>();
            for (Order order : visible) months.computeIfAbsent(When.month(order.createdAt()), k -> new ArrayList<>()).add(order);
            months.forEach((month, orders) -> { model.addElement(new Header(month, summary(orders))); orders.forEach(model::addElement); });
        } else visible.forEach(model::addElement);
        count.setText(visible.size() + (visible.size() == 1 ? " order" : " orders"));
        if (!history) {
            if (picked instanceof Order old) for (int i = 0; i < model.size(); i++) if (model.get(i) instanceof Order o && o.id() == old.id()) { list.setSelectedIndex(i); break; }
            if (list.getSelectedIndex() < 0 && !model.isEmpty()) list.setSelectedIndex(0);
            if (model.isEmpty()) showDetails(null);
        }
        javax.swing.Timer later = new javax.swing.Timer(700, e -> list.repaint()); later.setRepeats(false); later.start(); // photos finish loading
    }

    private String summary(List<Order> orders) {
        long done = orders.stream().filter(o -> o.status() == OrderStatus.COMPLETED).count();
        long total = orders.stream().filter(o -> o.status() == OrderStatus.COMPLETED).mapToLong(Order::totalPriceCentavos).sum();
        return Money.whole(total) + (seller ? " earned · " + done + " handed over" : " spent · " + done + " picked up");
    }

    // Rows ------------------------------------------------------------------------------------

    private String categoryOf(Order order) {
        String known = categories.get(order.productId());
        return known != null ? known : guessCategory(order.productName());
    }

    /** Best guess from the food's name when its listing is no longer public. */
    static String guessCategory(String productName) {
        String n = productName.toLowerCase(Locale.ROOT);
        if (n.matches(".*(latte|coffee|tea|juice|shake|drink|soda|water|milk).*")) return "Drinks";
        if (n.matches(".*(flan|cake|brownie|dessert|ice cream|halo|leche|cookie|pie).*")) return "Desserts";
        if (n.matches(".*(siomai|turon|cue|chips|snack|fries|lumpia|stick|bread|pandesal).*")) return "Snacks";
        return "Meals";
    }

    private FoodArt thumb(Order order, int size) {
        return thumbnails.computeIfAbsent(order.id() * 10 + size, id -> {
            FoodArt art = new FoodArt(order.imagePath(), categoryOf(order), size, size).radius(10);
            art.setPreferredSize(new Dimension(size, size)); return art;
        });
    }

    private String who(Order order) {
        return MarketplacePanel.firstAndInitial(seller ? order.buyerName() : order.sellerName());
    }

    private JComponent orderRow(Order order, boolean selected) {
        RowPanel row = new RowPanel(selected);
        row.setLayout(new BorderLayout(14, 0));
        row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 16));
        row.add(thumb(order, 52), BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 2)); text.setOpaque(false);
        JLabel name = Theme.label(order.productName() + " × " + order.quantity()); name.setFont(Theme.BOLD.deriveFont(15f));
        String time = When.pickupClock(order.pickupTime());
        JLabel sub = Theme.muted(who(order) + "  ·  " + spot(order.pickupLocation()) + (time == null ? "" : "  ·  " + time));
        text.add(name); text.add(sub);
        row.add(text);
        JPanel end = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0)); end.setOpaque(false);
        JLabel price = Theme.label(Money.whole(order.totalPriceCentavos())); price.setFont(Theme.BOLD.deriveFont(15f));
        price.setPreferredSize(new Dimension(64, 24)); price.setHorizontalAlignment(SwingConstants.RIGHT);
        end.add(Theme.status(order.status().toString())); end.add(price);
        JPanel middle = new JPanel(new GridBagLayout()); middle.setOpaque(false); middle.add(end);
        row.add(middle, BorderLayout.EAST);
        return row;
    }

    private JComponent historyRow(Order order) {
        JPanel row = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g); g.setColor(Theme.LINE); g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        row.setBackground(Theme.WHITE);
        row.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        JPanel start = new JPanel(new BorderLayout(14, 0)); start.setOpaque(false);
        JLabel date = Theme.muted(When.day(order.createdAt())); date.setPreferredSize(new Dimension(56, 40));
        start.add(date, BorderLayout.WEST); start.add(thumb(order, 40), BorderLayout.EAST);
        row.add(start, BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 1)); text.setOpaque(false);
        JLabel name = Theme.label(order.productName() + " × " + order.quantity()); name.setFont(Theme.BOLD.deriveFont(15f));
        text.add(name); text.add(Theme.muted((seller ? "to " : "from ") + who(order) + "  ·  " + spot(order.pickupLocation())));
        row.add(text);
        boolean voided = order.status() == OrderStatus.CANCELLED || order.status() == OrderStatus.REJECTED;
        JLabel price = Theme.label(Money.whole(order.totalPriceCentavos())); price.setFont(Theme.BOLD.deriveFont(15f));
        if (voided) {
            Map<java.awt.font.TextAttribute, Object> strike = new HashMap<>(); strike.put(java.awt.font.TextAttribute.STRIKETHROUGH, java.awt.font.TextAttribute.STRIKETHROUGH_ON);
            price.setFont(price.getFont().deriveFont(strike)); price.setForeground(Theme.MUTED);
        }
        price.setPreferredSize(new Dimension(64, 24)); price.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel end = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0)); end.setOpaque(false);
        end.add(Theme.status(order.status().toString())); end.add(price);
        JPanel middle = new JPanel(new GridBagLayout()); middle.setOpaque(false); middle.add(end);
        row.add(middle, BorderLayout.EAST);
        return row;
    }

    private JComponent headerRow(Header header) {
        JPanel row = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g); g.setColor(Theme.LINE); g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        row.setBackground(Theme.WHITE);
        row.setBorder(BorderFactory.createEmptyBorder(16, 0, 12, 0));
        JLabel month = Theme.label(header.month()); month.setFont(Theme.BOLD.deriveFont(17f));
        row.add(month, BorderLayout.WEST); row.add(Theme.muted(header.summary()), BorderLayout.EAST);
        return row;
    }

    /** List row with the design's rounded beige selection. */
    private static final class RowPanel extends JPanel {
        private final boolean selected;
        RowPanel(boolean selected) { this.selected = selected; setOpaque(true); setBackground(Theme.WHITE); }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (!selected) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.SURFACE); g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12); g.dispose();
        }
    }

    static String spot(String location) { return location == null ? "" : MarketplacePanel.shortSpot(location); }

    // Details: the pickup slip ------------------------------------------------------------------

    private void showDetails(Order order) {
        details.removeAll();
        if (order == null) {
            details.add(Theme.empty(seller ? "No incoming orders yet" : "No orders yet",
                    seller ? "When a student reserves your food, it shows up here with their pickup spot."
                            : "Reserve something from Browse food and your pickup slip will appear here.",
                    seller ? null : "Browse food", () -> app.navigate("Home / Browse")), BorderLayout.NORTH);
            details.revalidate(); details.repaint(); return;
        }
        Theme.Card card = new Theme.Card(new BorderLayout(0, 14), Theme.WHITE);
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        head.add(Theme.heading(seller ? "Order #" + order.id() : "Pickup slip", 20), BorderLayout.WEST);
        head.add(Theme.muted((seller ? "from " : "from ") + who(order)), BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        JPanel body = Theme.column();
        body.add(new Ticket(order));
        if (seller) { body.add(Box.createVerticalStrut(14)); body.add(progress(order)); }
        body.add(Box.createVerticalStrut(14));
        JTextArea note = Theme.prose(note(order)); note.setForeground(Theme.MUTED); note.setFont(Theme.BODY.deriveFont(14f));
        body.add(note);
        card.add(body);

        JPanel actions = Theme.column();
        List<JButton> main = new ArrayList<>();
        if (!history) {
            if (!seller && order.status() == OrderStatus.PENDING) main.add(Theme.danger("Cancel order", () -> change(order, OrderStatus.CANCELLED)));
            if (seller) switch (order.status()) {
                case PENDING -> { main.add(action("Accept order", order, OrderStatus.ACCEPTED)); main.add(Theme.danger("Reject order", () -> change(order, OrderStatus.REJECTED))); }
                case ACCEPTED -> main.add(action("Start preparing", order, OrderStatus.PREPARING));
                case PREPARING -> main.add(action("Mark ready for pickup", order, OrderStatus.READY_FOR_PICKUP));
                case READY_FOR_PICKUP -> main.add(action("Mark completed", order, OrderStatus.COMPLETED));
                default -> { }
            }
        }
        main.forEach(b -> b.setEnabled(!busy));
        JButton message = seller ? Theme.button("Message buyer", () -> app.conversation(order.buyerId(), order.productId()))
                : Theme.primary("Message seller", () -> app.conversation(order.sellerId(), order.productId()));
        if (seller) {
            if (!main.isEmpty()) { JButton first = main.get(0); actions.add(stretch(first)); actions.add(Box.createVerticalStrut(8)); }
            JPanel pair = new JPanel(new GridLayout(1, main.size() > 1 ? 2 : 1, 8, 0)); pair.setOpaque(false);
            pair.add(message); if (main.size() > 1) pair.add(main.get(1));
            actions.add(stretch(pair));
        } else {
            JPanel pair = new JPanel(new BorderLayout(8, 0)); pair.setOpaque(false);
            pair.add(message); if (!main.isEmpty()) pair.add(main.get(0), BorderLayout.EAST);
            actions.add(stretch(pair));
        }
        card.add(actions, BorderLayout.SOUTH);
        details.add(card, BorderLayout.NORTH);
        details.revalidate(); details.repaint();
    }

    private static JComponent stretch(JComponent c) { c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); c.setAlignmentX(LEFT_ALIGNMENT); return c; }

    private String note(Order order) {
        String person = MarketplacePanel.firstAndInitial(seller ? order.buyerName() : order.sellerName()).split(" ")[0];
        if (seller) return switch (order.status()) {
            case PENDING -> person + " reserved this. Accept it to confirm a pickup time.";
            case ACCEPTED -> "Accepted. Start preparing when you're ready.";
            case PREPARING -> "Mark it ready when " + person + " can pick it up.";
            case READY_FOR_PICKUP -> "Waiting for " + person + ". Mark it completed once they've paid and picked it up.";
            case COMPLETED -> "Handed over and paid. Nice work.";
            case CANCELLED -> person + " cancelled this order. The stock went back to your listing.";
            case REJECTED -> "You rejected this order. The stock went back to your listing.";
        };
        return switch (order.status()) {
            case PENDING -> "Waiting for " + person + " to accept. You can cancel until then.";
            case ACCEPTED -> person + " accepted your order and will start on it soon.";
            case PREPARING -> person + " is preparing your order.";
            case READY_FOR_PICKUP -> person + " marked this as ready. Bring exact cash if you can.";
            case COMPLETED -> "Picked up and paid. Thanks for buying on campus.";
            case CANCELLED -> "You cancelled this order.";
            case REJECTED -> person + " couldn't take this order.";
        };
    }

    private JComponent progress(Order order) {
        OrderStatus[] steps = {OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED};
        int at = Arrays.asList(steps).indexOf(order.status());
        JPanel bar = new JPanel(new GridLayout(2, 5, 6, 6)); bar.setOpaque(false);
        for (int i = 0; i < steps.length; i++) {
            boolean reached = at >= 0 && i <= at;
            JPanel segment = new JPanel() {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(reached ? Theme.INK : Theme.SOFT); g.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4); g.dispose();
                }
            };
            segment.setOpaque(false); segment.setPreferredSize(new Dimension(40, 4)); bar.add(segment);
        }
        for (OrderStatus step : steps) {
            JLabel name = Theme.caption(shortName(step)); if (step == order.status()) { name.setForeground(Theme.INK); name.setFont(Theme.MEDIUM.deriveFont(12f)); }
            bar.add(name);
        }
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return bar;
    }

    /** The design's ticket: details on the left, a dashed tear line, then the amount due. */
    private final class Ticket extends JPanel {
        Ticket(Order order) {
            super(new BorderLayout(0, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 0));
            JPanel left = Theme.column();
            left.add(Theme.status(order.status().toString())); left.add(Box.createVerticalStrut(8));
            JTextArea name = Theme.prose(order.productName() + " × " + order.quantity());
            name.setFont(Theme.DISPLAY.deriveFont(18f)); name.setColumns(10); left.add(name);
            left.add(Box.createVerticalStrut(8));
            JLabel where = Theme.muted(order.pickupLocation()); where.setIcon(new Icons("pin", 14, Theme.MUTED)); where.setIconTextGap(6);
            String time = When.pickup(order.pickupTime());
            JLabel when = Theme.muted(time == null ? "Time not set yet" : time); when.setIcon(new Icons("clock", 14, Theme.MUTED)); when.setIconTextGap(6);
            left.add(where); left.add(Box.createVerticalStrut(4)); left.add(when);
            add(left);
            JPanel right = new JPanel(new GridBagLayout()); right.setOpaque(false); right.setPreferredSize(new Dimension(118, 10));
            JPanel amount = Theme.column();
            JLabel due = Theme.caption(seller ? "Collect in cash" : "Cash at pickup"); due.setFont(Theme.BODY.deriveFont(13f)); amount.add(due);
            JLabel total = Theme.label(Money.whole(order.totalPriceCentavos())); total.setFont(Theme.DISPLAY.deriveFont(26f));
            amount.add(total);
            due.setAlignmentX(RIGHT_ALIGNMENT); total.setAlignmentX(RIGHT_ALIGNMENT);
            right.add(amount);
            add(right, BorderLayout.EAST);
        }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth() - 1, h = getHeight() - 1, cut = getWidth() - 118;
            g.setColor(Color.decode("#FBF8F2")); g.fill(new RoundRectangle2D.Float(0, 0, w, h, 12, 12));
            g.setColor(Theme.LINE_STRONG); g.draw(new RoundRectangle2D.Float(0, 0, w, h, 12, 12));
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{4, 4}, 0));
            g.draw(new Line2D.Float(cut, 10, cut, h - 10));
            g.setStroke(new BasicStroke(1)); g.setColor(Theme.WHITE);
            g.fillOval(cut - 6, -6, 12, 12); g.fillOval(cut - 6, h - 6, 12, 12);
            g.setColor(Theme.LINE_STRONG); g.drawArc(cut - 6, -6, 12, 12, 180, 180); g.drawArc(cut - 6, h - 6, 12, 12, 0, 180);
            g.dispose();
        }
    }

    private JButton action(String label, Order order, OrderStatus next) {
        JButton button = Theme.primary(label, () -> change(order, next)); button.setEnabled(!busy); return button;
    }

    private void change(Order order, OrderStatus next) {
        if (busy || !current()) return;
        String pickup = null;
        if (next == OrderStatus.ACCEPTED || next == OrderStatus.READY_FOR_PICKUP) {
            String suggested = order.pickupTime() == null ? LocalDateTime.now().plusMinutes(30).format(PICKUP_FORMAT) : order.pickupTime();
            pickup = (String) JOptionPane.showInputDialog(this, "Confirm campus pickup time (YYYY-MM-DD HH:MM, 24-hour):", "Pickup time", JOptionPane.QUESTION_MESSAGE, null, null, suggested);
            if (pickup == null) return;
            pickup = pickup.trim();
            try { LocalDateTime.parse(pickup, PICKUP_FORMAT); }
            catch (DateTimeParseException ex) { JOptionPane.showMessageDialog(this, "Enter a valid date and time, for example 2026-11-21 12:30.", "Check pickup time", JOptionPane.WARNING_MESSAGE); return; }
        }
        if (JOptionPane.showConfirmDialog(this, "Change order #" + order.id() + " to " + next + "?", "Confirm order update", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        busy = true; showDetails(order); String confirmedTime = pickup;
        Tasks.run(this, () -> { app.service().transition(actor, order.id(), next, confirmedTime); return true; }, saved -> {
            if (current()) { busy = false; refresh(); }
        }, () -> { busy = false; if (current()) showDetails(list.getSelectedValue() instanceof Order o ? o : null); });
    }

    static Color statusColor(OrderStatus status) {
        return switch (status) {
            case COMPLETED, READY_FOR_PICKUP -> Theme.GREEN;
            case ACCEPTED, PREPARING -> Theme.SOFT;
            case CANCELLED, REJECTED -> Theme.RED;
            default -> Theme.YELLOW;
        };
    }
}

package com.campusbites.ui;

import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;

/** Shared purchase/sales browser. All service work runs outside the event thread. */
public final class OrdersPanel extends JPanel {
    private final AppWindow app;
    private final boolean seller, history;
    private final long actor, screen;
    private final DefaultListModel<Order> model = new DefaultListModel<>();
    private final JList<Order> list = new JList<>(model);
    private final JPanel details = new JPanel(new BorderLayout());
    private final JComboBox<Object> status = new JComboBox<>();
    private final JComboBox<String> sort = new JComboBox<>(new String[]{"Newest first", "Oldest first"});
    private final JLabel count = new JLabel("Loading orders...");
    private final Map<Long, FoodArt> thumbnails = new HashMap<>();
    private List<Order> loaded = List.of();
    private long request;
    private boolean busy;
    private static final DateTimeFormatter PICKUP_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);

    public OrdersPanel(AppWindow app, boolean seller, boolean history) {
        super(new BorderLayout(12, 12));
        this.app = app; this.seller = seller; this.history = history;
        actor = app.user().id(); screen = app.screenVersion();
        status.addItem("All statuses");
        for (OrderStatus value : OrderStatus.values()) status.addItem(value);
        JButton refresh = Theme.button("Refresh", this::refresh);
        JPanel controls = new JPanel(new BorderLayout(8, 4));
        controls.add(Theme.row(new JLabel("Status"), status, sort, refresh), BorderLayout.NORTH);
        count.setFont(Theme.SMALL); controls.add(count, BorderLayout.SOUTH);
        add(controls, BorderLayout.NORTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(126);
        list.setCellRenderer((items, order, index, selected, focus) -> {
            JPanel row = new JPanel(new BorderLayout(10, 5));
            row.setBackground(selected ? Theme.YELLOW : Theme.WHITE);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 0, Theme.CREAM),
                    BorderFactory.createEmptyBorder(10, 10, 10, 10)));
            JPanel text = Theme.column();
            JLabel name = Theme.heading("#" + order.id() + "  " + order.productName(), 15);
            name.putClientProperty("html.disable", true); text.add(name);
            JLabel person = new JLabel((seller ? "Buyer: " + order.buyerName() : "Seller: " + order.sellerName()));
            person.putClientProperty("html.disable", true); text.add(person);
            text.add(new JLabel(order.quantity() + " items · " + Money.format(order.totalPriceCentavos())));
            text.add(Theme.status(order.status().toString()));
            row.add(thumbnails.computeIfAbsent(order.id(), id -> new FoodArt(order.imagePath(), "Meals", 70, 80)), BorderLayout.WEST);
            row.add(text); return row;
        });
        list.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showDetails(list.getSelectedValue()); });
        JScrollPane left = Theme.scroll(list); left.setMinimumSize(new Dimension(240, 200));
        JScrollPane right = Theme.scroll(details); right.setMinimumSize(new Dimension(340, 200));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setBorder(BorderFactory.createEmptyBorder()); split.setResizeWeight(.40); split.setDividerLocation(.40);
        split.setContinuousLayout(true);
        add(split);
        status.addActionListener(e -> applyFilter()); sort.addActionListener(e -> applyFilter());
        showDetails(null); refresh();
    }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    public void refresh() {
        if (!current() || busy) return;
        long token = ++request;
        Tasks.run(this, () -> seller ? app.service().sellerOrders(actor) : app.service().buyerOrders(actor), orders -> {
            if (!current() || request != token) return;
            loaded = orders; applyFilter();
        });
    }

    private void applyFilter() {
        Order selected = list.getSelectedValue();
        List<Order> visible = new ArrayList<>(loaded.stream()
                .filter(order -> !(status.getSelectedItem() instanceof OrderStatus filter) || order.status() == filter).toList());
        Comparator<Order> comparator = Comparator.comparing(Order::createdAt).thenComparingLong(Order::id);
        visible.sort(sort.getSelectedIndex() == 0 ? comparator.reversed() : comparator);
        model.clear(); visible.forEach(model::addElement);
        count.setText(visible.size() + " orders");
        if (selected != null) for (int i = 0; i < model.size(); i++) if (model.get(i).id() == selected.id()) { list.setSelectedIndex(i); break; }
        if (list.getSelectedIndex() < 0 && !model.isEmpty()) list.setSelectedIndex(0);
        if (model.isEmpty()) showDetails(null);
    }

    private void showDetails(Order order) {
        details.removeAll();
        if (order == null) {
            details.add(Theme.empty("No orders to show yet", seller ? "Incoming student orders will appear here. Try another status filter or refresh after a customer orders."
                    : "Try another status filter, or find your next favorite bite on the campus menu.", seller ? null : "Browse campus food", () -> app.navigate("Home / Browse")), BorderLayout.NORTH);
            details.revalidate(); details.repaint(); return;
        }
        Theme.Card card = new Theme.Card();
        JPanel body = Theme.column();
        body.add(Theme.heading("Order #" + order.id(), 23)); body.add(Box.createVerticalStrut(10));
        FoodArt image = new FoodArt(order.imagePath(), "Meals", 340, 150);
        image.setPreferredSize(new Dimension(260, 140)); image.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150)); body.add(image);
        body.add(Box.createVerticalStrut(12)); body.add(text(order.productName()));
        body.add(Theme.status(order.status().toString()));
        body.add(Box.createVerticalStrut(12));
        body.add(text((seller ? "Buyer: " + order.buyerName() : "Seller: " + order.sellerName())
                + "\nQuantity: " + order.quantity() + " × " + Money.format(order.unitPriceCentavos())
                + "\nTotal: " + Money.format(order.totalPriceCentavos())
                + "\nPickup: " + order.pickupLocation()
                + "\nPickup time: " + (order.pickupTime() == null || order.pickupTime().isBlank() ? "Awaiting seller confirmation" : order.pickupTime())
                + "\nPlaced: " + order.createdAt() + "\nPayment: Cash on pickup"));
        body.add(Box.createVerticalStrut(14));
        JPanel progress = new JPanel(new GridLayout(1, 5, 3, 0)); progress.setOpaque(false);
        String[] steps = {"Pending", "Accepted", "Preparing", "Ready", "Completed"};
        OrderStatus[] progression = {OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED};
        int stepIndex = java.util.Arrays.asList(progression).indexOf(order.status());
        for (int i = 0; i < steps.length; i++) {
            JLabel step = new JLabel((i + 1) + ". " + steps[i], SwingConstants.CENTER);
            step.setFont(step.getFont().deriveFont(10f)); step.setOpaque(true);
            step.setBorder(BorderFactory.createEmptyBorder(8, 1, 8, 1));
            step.setBackground(stepIndex >= 0 && i <= stepIndex ? Theme.YELLOW : Theme.CREAM);
            progress.add(step);
        }
        progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35)); body.add(progress);
        JPanel actions = Theme.column(); actions.add(Box.createVerticalStrut(15));
        if (!history) {
            if (!seller && order.status() == OrderStatus.PENDING) actions.add(action("Cancel order", order, OrderStatus.CANCELLED));
            if (seller) switch (order.status()) {
                case PENDING -> { actions.add(action("Accept order", order, OrderStatus.ACCEPTED)); actions.add(Box.createVerticalStrut(6)); actions.add(action("Reject order", order, OrderStatus.REJECTED)); }
                case ACCEPTED -> actions.add(action("Start preparing", order, OrderStatus.PREPARING));
                case PREPARING -> actions.add(action("Mark ready for pickup", order, OrderStatus.READY_FOR_PICKUP));
                case READY_FOR_PICKUP -> actions.add(action("Mark completed", order, OrderStatus.COMPLETED));
                default -> { }
            }
        }
        actions.add(Box.createVerticalStrut(8));
        actions.add(Theme.button(seller ? "Message buyer" : "Message seller", () -> app.conversation(seller ? order.buyerId() : order.sellerId(), order.productId())));
        if (history) body.add(Theme.label("Transaction history · order details preserved"));
        body.add(actions); card.add(body); details.add(card, BorderLayout.NORTH);
        details.revalidate(); details.repaint();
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
        }, () -> { busy = false; if (current()) showDetails(list.getSelectedValue()); });
    }

    private JTextArea text(String value) {
        JTextArea area = new JTextArea(value); area.setEditable(false); area.setFocusable(false);
        area.setOpaque(false); area.setLineWrap(true); area.setWrapStyleWord(true);
        area.setFont(UIManager.getFont("Label.font")); area.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
        return area;
    }

    static Color statusColor(OrderStatus status) {
        return switch (status) {
            case COMPLETED -> Theme.GREEN;
            case READY_FOR_PICKUP, ACCEPTED -> Theme.BLUE;
            case CANCELLED, REJECTED -> Theme.RED;
            default -> Theme.YELLOW;
        };
    }
}

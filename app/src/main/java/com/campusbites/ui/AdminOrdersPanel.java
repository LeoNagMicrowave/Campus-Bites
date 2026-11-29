package com.campusbites.ui;

import com.campusbites.model.Order;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.User;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;

/** Read-only order monitoring: admins see every order but buyers and sellers manage their own. */
final class AdminOrdersPanel extends AdminReviewPanel<Order> {
    private volatile Map<Long, User> users = Map.of();
    private final Map<Long, FoodArt> thumbs = new HashMap<>();
    private static final EnumSet<OrderStatus> ACTIVE = EnumSet.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP);

    AdminOrdersPanel(AppWindow app) {
        super(app, "Search food, buyer, seller or order #", 52);
        start();
    }

    @Override protected List<Order> load() {
        users = app.service().adminUsers(actor, "").stream().collect(Collectors.toMap(User::id, u -> u));
        List<Order> found = app.service().adminOrders(actor).stream().sorted(Comparator.comparingLong(Order::id).reversed()).toList();
        SwingUtilities.invokeLater(() -> { javax.swing.Timer later = new javax.swing.Timer(700, e -> table.repaint()); later.setRepeats(false); later.start(); });
        return found;
    }

    @Override protected List<Chip<Order>> chips() {
        return List.of(new Chip<>("All", o -> true),
                new Chip<>("Active", o -> ACTIVE.contains(o.status())),
                new Chip<>("Completed", o -> o.status() == OrderStatus.COMPLETED),
                new Chip<>("Cancelled", o -> o.status() == OrderStatus.CANCELLED || o.status() == OrderStatus.REJECTED));
    }

    private FoodArt thumb(Order o, int size) {
        return thumbs.computeIfAbsent(o.id() * 100 + size, k -> {
            FoodArt art = new FoodArt(o.imagePath(), OrdersPanel.guessCategory(o.productName()), size, size).radius(8);
            art.setPreferredSize(new Dimension(size, size)); return art;
        });
    }

    @Override protected List<Column<Order>> columns() {
        return List.of(
                new Column<>("Order", 78, o -> "#" + o.id()),
                new Column<>("Food", 200, o -> o.productName() + " × " + o.quantity(), pictureCell((o, s) -> thumb(o, s), true)),
                new Column<>("Buyer", 140, o -> MarketplacePanel.firstAndInitial(o.buyerName()),
                        pictureCell((o, s) -> Avatars.of(o.buyerId(), o.buyerName(), s, true), false)),
                new Column<>("Seller", 140, o -> MarketplacePanel.firstAndInitial(o.sellerName()),
                        pictureCell((o, s) -> Avatars.of(o.sellerId(), o.sellerName(), s, true), false)),
                new Column<>("Total", 70, o -> Money.whole(o.totalPriceCentavos())),
                new Column<>("Status", 140, Order::status),
                new Column<>("Placed", 160, o -> stamp(o.createdAt())));
    }

    @Override protected String searchable(Order o) { return o.id() + " #" + o.id() + " " + o.productName() + " " + o.buyerName() + " " + o.sellerName() + " " + o.pickupLocation(); }
    @Override protected long idOf(Order o) { return o.id(); }
    @Override protected String noun() { return "orders"; }
    @Override protected String emptyTitle() { return "No orders yet"; }
    @Override protected String emptyText() { return "Orders appear here as soon as a student reserves food."; }

    @Override protected void details(Order o, JPanel content, JPanel actions) {
        content.add(eyebrow("Order #" + o.id(), o.status().toString()));
        content.add(Box.createVerticalStrut(4));
        content.add(title(o.productName() + " × " + o.quantity()));
        JLabel total = Theme.label(Money.whole(o.totalPriceCentavos()) + "  ·  cash at pickup");
        total.setFont(Theme.BODY.deriveFont(15f)); total.setForeground(Theme.MUTED);
        content.add(total); content.add(Box.createVerticalStrut(18));

        User buyer = users.get(o.buyerId()), seller = users.get(o.sellerId());
        content.add(person(o.buyerId(), o.buyerName(), "Buyer" + (buyer != null && buyer.isSuspended() ? " · suspended" : ""), 40));
        content.add(Box.createVerticalStrut(10));
        content.add(person(o.sellerId(), o.sellerName(), "Seller" + (seller != null && seller.isSuspended() ? " · suspended" : ""), 40));
        content.add(Box.createVerticalStrut(18));

        String pickup = When.pickup(o.pickupTime());
        content.add(facts(
                fact("Pickup spot", o.pickupLocation()),
                fact("Pickup time", pickup == null ? "Not confirmed yet" : pickup),
                fact("Quantity", o.quantity() + " × " + Money.whole(o.unitPriceCentavos())),
                fact("Placed", stamp(o.createdAt()))));
        content.add(Box.createVerticalStrut(20));
        content.add(Theme.caption("Progress")); content.add(Box.createVerticalStrut(8));
        content.add(progress(o.status()));
        if ((buyer != null && buyer.isSuspended()) || (seller != null && seller.isSuspended()))
            section(content, "Account restriction", quote("A suspended student can't act on this order until they're reactivated. Stock stays reserved, and admins can't fulfil orders.", Theme.RED_SOFT, Theme.RED));
        section(content, "Admin access", quote("Read-only. The buyer and seller manage this order themselves.", Color.decode("#F7F4EE"), Color.decode("#4A4740")));
    }

    private static JComponent progress(OrderStatus status) {
        OrderStatus[] steps = {OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED};
        int at = Arrays.asList(steps).indexOf(status);
        boolean voided = status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED;
        JPanel bar = new JPanel(new GridLayout(2, 5, 6, 6)); bar.setOpaque(false);
        for (int i = 0; i < steps.length; i++) {
            boolean reached = !voided && at >= 0 && i <= at;
            JPanel segment = new JPanel() {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(voided ? Theme.RED_SOFT : reached ? Theme.INK : Theme.SOFT); g.fillRoundRect(0, 0, getWidth(), getHeight(), 4, 4); g.dispose();
                }
            };
            segment.setOpaque(false); segment.setPreferredSize(new Dimension(40, 4)); bar.add(segment);
        }
        for (OrderStatus step : steps) {
            JLabel name = Theme.caption(step == OrderStatus.READY_FOR_PICKUP ? "Ready" : step == OrderStatus.COMPLETED ? "Done" : step.toString());
            if (step == status) { name.setForeground(Theme.INK); name.setFont(Theme.MEDIUM.deriveFont(12f)); }
            bar.add(name);
        }
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return bar;
    }
}

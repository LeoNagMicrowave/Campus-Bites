package com.campusbites.ui;

import com.campusbites.model.Order;
import com.campusbites.model.Product;
import com.campusbites.model.SellerProfile;
import com.campusbites.model.User;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;

/** Admin view of every student account, with Suspend / Reactivate. Same layout as Food listings. */
final class AdminStudentsPanel extends AdminReviewPanel<User> {
    private volatile Map<Long, SellerProfile> sellers = Map.of();
    private volatile Map<Long, List<Product>> listings = Map.of();
    private volatile Map<Long, long[]> orderCounts = Map.of(); // {bought, sold}
    private final Map<Long, FoodArt> thumbs = new HashMap<>();

    AdminStudentsPanel(AppWindow app) {
        super(app, "Search name, student ID or email", 52);
        start();
    }

    @Override protected List<User> load() {
        sellers = app.service().adminSellerStatuses(actor);
        listings = app.service().adminProducts(actor, "").stream()
                .sorted(Comparator.comparingLong(Product::id).reversed())
                .collect(Collectors.groupingBy(Product::sellerId));
        Map<Long, long[]> counts = new HashMap<>();
        for (Order o : app.service().adminOrders(actor)) {
            counts.computeIfAbsent(o.buyerId(), k -> new long[2])[0]++;
            counts.computeIfAbsent(o.sellerId(), k -> new long[2])[1]++;
        }
        orderCounts = counts;
        return app.service().adminUsers(actor, "").stream()
                .sorted(Comparator.comparingLong(User::id).reversed()).toList();
    }

    private String seller(User u) {
        SellerProfile p = sellers.get(u.id());
        return p == null ? "NOT_APPLIED" : p.status();
    }

    @Override protected List<Chip<User>> chips() {
        return List.of(new Chip<>("All", u -> true),
                new Chip<>("Active", u -> !u.isSuspended()),
                new Chip<>("Suspended", User::isSuspended),
                new Chip<>("Sellers", u -> seller(u).equals("APPROVED")));
    }

    @Override protected List<Column<User>> columns() {
        return List.of(
                new Column<>("Student", 210, User::fullName,
                        pictureCell((u, s) -> Avatars.of(u.id(), u.fullName(), s, true), true)),
                new Column<>("Student ID", 110, User::studentId),
                new Column<>("Email", 220, User::email),
                new Column<>("Account", 110, User::accountStatus),
                new Column<>("Seller", 120, this::seller),
                new Column<>("Joined", 120, u -> When.day(u.createdAt()).isEmpty() ? u.createdAt() : When.day(u.createdAt())));
    }

    @Override protected String searchable(User u) { return u.studentId() + " " + u.fullName() + " " + u.email(); }
    @Override protected long idOf(User u) { return u.id(); }
    @Override protected String noun() { return "students"; }
    @Override protected String emptyTitle() { return "No students yet"; }
    @Override protected String emptyText() { return "Students appear here once they create an account."; }

    private FoodArt thumb(Product p, int size) {
        return thumbs.computeIfAbsent(p.id() * 100 + size, k -> {
            FoodArt art = new FoodArt(p.imagePath(), p.category(), size, size).radius(8);
            art.setPreferredSize(new Dimension(size, size)); return art;
        });
    }

    @Override protected void details(User u, JPanel content, JPanel actions) {
        content.add(eyebrow("Student #" + u.id(), u.accountStatus()));
        content.add(Box.createVerticalStrut(12));
        content.add(person(u.id(), u.fullName(), u.email(), 64));
        content.add(Box.createVerticalStrut(20));

        SellerProfile profile = sellers.get(u.id());
        String sellerText = profile == null ? "Not applied"
                : "APPROVED".equals(profile.status()) ? (profile.shopName() == null || profile.shopName().isBlank() ? "Verified" : "Verified · " + profile.shopName())
                : Theme.friendly(profile.status());
        List<Product> own = listings.getOrDefault(u.id(), List.of());
        long[] counts = orderCounts.getOrDefault(u.id(), new long[2]);
        content.add(facts(
                fact("Student ID", u.studentId()),
                fact("Joined", stamp(u.createdAt())),
                fact("Seller", sellerText),
                fact("Listings", Integer.toString(own.size())),
                fact("Orders placed", Long.toString(counts[0])),
                fact("Orders received", Long.toString(counts[1]))));

        if (u.isSuspended()) {
            section(content, "Why it's suspended (the student sees this)", quote(u.suspensionReason(), Theme.RED_SOFT, Theme.RED));
        }

        JPanel list = Theme.column();
        if (own.isEmpty()) {
            JLabel none = Theme.muted("No listings."); list.add(none);
        } else {
            for (Product p : own.stream().limit(4).toList()) {
                JPanel row = new JPanel(new BorderLayout(10, 0)); row.setOpaque(false);
                JPanel pic = new JPanel(new GridBagLayout()); pic.setOpaque(false); pic.add(thumb(p, 34));
                row.add(pic, BorderLayout.WEST);
                JPanel words = new JPanel(new GridLayout(2, 1, 0, 1)); words.setOpaque(false);
                JLabel name = Theme.label(p.name()); name.setFont(Theme.MEDIUM.deriveFont(14f));
                words.add(name); words.add(Theme.muted(Money.whole(p.priceCentavos()) + " · " + p.stock() + " left"));
                row.add(words);
                JPanel tag = new JPanel(new GridBagLayout()); tag.setOpaque(false);
                tag.add(Theme.status(AdminListingsPanel.state(p))); row.add(tag, BorderLayout.EAST);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
                list.add(row); list.add(Box.createVerticalStrut(8));
            }
            if (own.size() > 4) list.add(Theme.muted("+ " + (own.size() - 4) + " more in Food Listings"));
        }
        section(content, "Their listings", list);

        JButton action = u.isSuspended() ? Theme.primary("Reactivate account", () -> moderate(u)) : Theme.danger("Suspend account", () -> moderate(u));
        action.setIcon(Icons.of(u.isSuspended() ? "check" : "lock", 16)); action.setIconTextGap(8);
        action.setPreferredSize(new Dimension(200, 44)); action.setEnabled(!busy);
        actions.add(action);
        JLabel note = Theme.caption(u.isSuspended() ? "They can log in and use Campus Bites again." : "Orders and listings are kept.");
        note.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        actions.add(note, BorderLayout.SOUTH);
    }

    private void moderate(User u) {
        String reason = reason((u.isSuspended() ? "Reactivate " : "Suspend ") + u.fullName() + "?", !u.isSuspended());
        if (reason == null) return;
        mutate(() -> { if (u.isSuspended()) app.service().reactivateUser(actor, u.id(), reason); else app.service().suspendUser(actor, u.id(), reason); return true; });
    }
}

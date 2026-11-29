package com.campusbites.ui;

import com.campusbites.model.Product;
import com.campusbites.model.SellerProfile;
import com.campusbites.model.User;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;

/** Admin view of every listing, with Hide / Restore. Admins never edit a seller's food or stock. */
final class AdminListingsPanel extends AdminReviewPanel<Product> {
    private volatile Map<Long, User> users = Map.of();
    private volatile Map<Long, SellerProfile> sellers = Map.of();
    private final Map<Long, FoodArt> thumbs = new HashMap<>();

    AdminListingsPanel(AppWindow app) {
        super(app, "Search food or seller", 52);
        start();
    }

    @Override protected List<Product> load() {
        users = app.service().adminUsers(actor, "").stream().collect(Collectors.toMap(User::id, u -> u));
        sellers = app.service().adminSellerStatuses(actor);
        List<Product> found = app.service().adminProducts(actor, "").stream()
                .sorted(Comparator.comparingLong(Product::id).reversed()).toList();
        SwingUtilities.invokeLater(() -> { javax.swing.Timer later = new javax.swing.Timer(700, e -> table.repaint()); later.setRepeats(false); later.start(); });
        return found;
    }

    /** One state per listing for the table and chips: Removed, Hidden, Out of stock or Visible. */
    static String state(Product p) {
        if (!p.active()) return "REMOVED";
        if (p.hidden()) return "HIDDEN";
        if (p.stock() <= 0) return "OUT_OF_STOCK";
        return "VISIBLE";
    }

    @Override protected List<Chip<Product>> chips() {
        return List.of(new Chip<>("All", p -> true),
                new Chip<>("Visible", p -> state(p).equals("VISIBLE")),
                new Chip<>("Hidden", p -> state(p).equals("HIDDEN")),
                new Chip<>("Out of stock", p -> state(p).equals("OUT_OF_STOCK")),
                new Chip<>("Removed", p -> state(p).equals("REMOVED")));
    }

    private FoodArt thumb(Product p, int size) {
        return thumbs.computeIfAbsent(p.id() * 100 + size, k -> {
            FoodArt art = new FoodArt(p.imagePath(), p.category(), size, size).radius(8);
            art.setPreferredSize(new Dimension(size, size)); return art;
        });
    }

    @Override protected List<Column<Product>> columns() {
        return List.of(
                new Column<>("Listing", 250, Product::name, pictureCell((p, s) -> thumb(p, s), true)),
                new Column<>("Seller", 170, p -> MarketplacePanel.firstAndInitial(p.sellerName()),
                        pictureCell((p, s) -> Avatars.of(p.sellerId(), p.sellerName(), s, true), false)),
                new Column<>("Category", 100, Product::category),
                new Column<>("Price", 80, p -> Money.whole(p.priceCentavos())),
                new Column<>("Stock", 70, Product::stock),
                new Column<>("State", 130, AdminListingsPanel::state));
    }

    @Override protected String searchable(Product p) { return p.id() + " #" + p.id() + " " + p.name() + " " + p.sellerName() + " " + p.category(); }
    @Override protected long idOf(Product p) { return p.id(); }
    @Override protected String noun() { return "listings"; }
    @Override protected String emptyTitle() { return "No listings yet"; }
    @Override protected String emptyText() { return "Listings appear here once approved sellers post their food."; }

    @Override protected void details(Product p, JPanel content, JPanel actions) {
        int stock = p.stock();
        FoodArt photo = new FoodArt(p.imagePath(), p.category(), 332, 170).radius(12)
                .tag(stock <= 0 ? "Sold out" : stock <= 3 ? "Only " + stock + " left" : stock + " left", stock > 0 && stock <= 3);
        photo.setPreferredSize(new Dimension(332, 170)); photo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        content.add(photo); content.add(Box.createVerticalStrut(16));
        content.add(eyebrow("Listing #" + p.id(), state(p)));
        content.add(Box.createVerticalStrut(4));
        content.add(title(p.name()));
        JLabel price = Theme.label(Money.whole(p.priceCentavos())); price.setFont(Theme.DISPLAY.deriveFont(20f));
        content.add(price); content.add(Box.createVerticalStrut(16));

        User seller = users.get(p.sellerId());
        SellerProfile profile = sellers.get(p.sellerId());
        String sellerNote = seller != null && seller.isSuspended() ? "Seller is suspended"
                : profile == null || !"APPROVED".equals(profile.status()) ? "Seller not verified"
                : profile.shopName() == null || profile.shopName().isBlank() ? "Verified seller" : profile.shopName();
        content.add(person(p.sellerId(), p.sellerName(), sellerNote, 44));
        content.add(Box.createVerticalStrut(18));
        content.add(facts(
                fact("Category", p.category()),
                fact("Stock", stock + (stock == 1 ? " left" : " left")),
                fact("Pickup spots", String.join(", ", p.pickupLocations().stream().map(MarketplacePanel::shortSpot).toList())),
                fact("Shown on Browse food", publicNow(p, seller, profile) ? "Yes" : "No")));
        section(content, "Description", quote(p.description(), Color.decode("#F7F4EE"), Theme.INK));
        if (p.hidden()) section(content, "Why it's hidden (the seller sees this)", quote(p.moderationReason(), Theme.RED_SOFT, Theme.RED));

        JButton action = p.hidden() ? Theme.primary("Restore listing", () -> moderate(p)) : Theme.danger("Hide listing", () -> moderate(p));
        action.setIcon(Icons.of(p.hidden() ? "check" : "eye-off", 16)); action.setIconTextGap(8);
        action.setPreferredSize(new Dimension(200, 44)); action.setEnabled(!busy);
        actions.add(action);
        JLabel note = Theme.caption(p.hidden() ? "Restoring shows it on Browse food again." : "Hiding keeps its orders and stock.");
        note.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        actions.add(note, BorderLayout.SOUTH);
    }

    private static boolean publicNow(Product p, User seller, SellerProfile profile) {
        return p.active() && !p.hidden() && p.stock() > 0 && seller != null && !seller.isSuspended()
                && profile != null && "APPROVED".equals(profile.status());
    }

    private void moderate(Product p) {
        String reason = reason((p.hidden() ? "Restore " : "Hide ") + p.name() + " (#" + p.id() + ")?", !p.hidden());
        if (reason == null) return;
        mutate(() -> { if (p.hidden()) app.service().restoreProduct(actor, p.id(), reason); else app.service().hideProduct(actor, p.id(), reason); return true; });
    }
}

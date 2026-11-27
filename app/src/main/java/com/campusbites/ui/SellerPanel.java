package com.campusbites.ui;

import com.campusbites.model.Product;
import java.awt.*;
import javax.swing.*;

/** Student sellers use their existing account for listings and incoming orders. */
public final class SellerPanel extends JPanel {
    private final AppWindow app;
    private final long actor, screen;
    private final JPanel listings = Theme.column();
    private long request;
    private boolean busy;
    private final JButton refreshButton = Theme.button("Refresh listings", this::refresh);

    public SellerPanel(AppWindow app) {
        super(new BorderLayout(0, 12)); this.app = app;
        actor = app.user().id(); screen = app.screenVersion();
        JPanel heading = new JPanel(new BorderLayout());
        JPanel overview = Theme.column();
        JLabel shop = Theme.heading(app.user().fullName() + "'s shop", 24);
        overview.add(shop); overview.add(Theme.label("Made on campus. Managed by you.")); heading.add(overview);
        Tasks.run(this, () -> app.service().sellerStatus(actor), profile -> {
            if (current()) shop.setText(profile.shopName() == null || profile.shopName().isBlank()
                    ? app.user().fullName() + "'s shop" : profile.shopName());
        });
        heading.add(Theme.primary("+ Add listing", () -> app.edit(null)), BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Incoming orders", new OrdersPanel(app, true, false));
        JPanel listingPage = new JPanel(new BorderLayout(0, 10));
        listingPage.add(Theme.row(Theme.heading("Your food listings", 21), refreshButton), BorderLayout.NORTH);
        listingPage.add(Theme.scroll(listings)); tabs.addTab("My listings", listingPage);
        add(tabs); refresh();
    }

    private boolean current() { return app.user() != null && app.user().id() == actor && app.screenVersion() == screen; }

    private void refresh() {
        if (busy || !current()) return;
        long token = ++request;
        refreshButton.setEnabled(false);
        Tasks.run(this, () -> app.service().productsBySeller(actor), found -> {
            if (!current() || request != token) return;
            listings.removeAll();
            if (found.isEmpty()) listings.add(Theme.empty("Your kitchen is waiting", "Share your first meal, snack, drink or dessert with fellow students.", "+ Add listing", () -> app.edit(null)));
            for (Product product : found) {
                Theme.Card card = new Theme.Card();
                card.add(new FoodArt(product.imagePath(), product.category(), 140, 110), BorderLayout.WEST);
                JPanel description = Theme.column();
                JLabel name = Theme.heading(product.name(), 20); name.putClientProperty("html.disable", true);
                description.add(name); description.add(Theme.heading(Money.format(product.priceCentavos()), 18));
                description.add(Theme.label(product.category() + " · " + product.stock() + " in stock"));
                description.add(Theme.status(product.hidden() ? "Hidden" : product.stock() == 0 ? "Out of stock" : "Visible"));
                if (product.hidden()) {
                    JTextArea reason = Theme.prose("Administrator feedback: " + product.moderationReason());
                    reason.setRows(2); description.add(reason);
                }
                JButton edit = Theme.button("Edit", () -> app.edit(product)), remove = Theme.button("Remove", () -> remove(product));
                edit.setEnabled(!busy); remove.setEnabled(!busy); description.add(Theme.row(edit, remove));
                card.add(description); card.setMaximumSize(new Dimension(Integer.MAX_VALUE, product.hidden() ? 275 : 220));
                listings.add(card); listings.add(Box.createVerticalStrut(12));
            }
            listings.revalidate(); listings.repaint();
        }, () -> refreshButton.setEnabled(true));
    }

    private void remove(Product product) {
        if (!current() || busy) return;
        if (JOptionPane.showConfirmDialog(this, "Remove " + product.name() + "? Existing orders and history will be kept.", "Remove listing", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        busy = true; refreshButton.setEnabled(false);
        Tasks.run(this, () -> { app.service().removeProduct(actor, product.id()); return true; }, removed -> {
            if (current()) { JOptionPane.showMessageDialog(this, "Listing removed. Existing orders are preserved."); busy = false; refresh(); }
        }, () -> { busy = false; refreshButton.setEnabled(true); });
    }
}

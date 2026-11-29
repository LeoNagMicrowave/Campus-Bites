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
        setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout()); heading.setOpaque(false);
        JPanel overview = Theme.column();
        JLabel shop = Theme.heading(app.user().fullName() + "'s shop", 22);
        overview.add(shop); overview.add(Box.createVerticalStrut(2)); overview.add(Theme.muted("Made on campus. Managed by you.")); heading.add(overview);
        Tasks.run(this, () -> app.service().sellerStatus(actor), profile -> {
            if (current()) shop.setText(profile.shopName() == null || profile.shopName().isBlank()
                    ? app.user().fullName() + "'s shop" : profile.shopName());
        });
        JPanel addHolder = new JPanel(new GridBagLayout()); addHolder.setOpaque(false);
        addHolder.add(Theme.primary("+ Add listing", () -> app.edit(null)));
        heading.add(addHolder, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Incoming orders", new OrdersPanel(app, true, false));
        JPanel listingPage = new JPanel(new BorderLayout(0, 12)); listingPage.setOpaque(false);
        JPanel listingTop = new JPanel(new BorderLayout()); listingTop.setOpaque(false);
        listingTop.add(Theme.muted("Hidden and out-of-stock listings don't show on Browse food."), BorderLayout.WEST);
        listingTop.add(refreshButton, BorderLayout.EAST);
        listingPage.add(listingTop, BorderLayout.NORTH);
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
                Theme.Card card = new Theme.Card(new BorderLayout(18, 0), Theme.WHITE);
                card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 18));
                FoodArt art = new FoodArt(product.imagePath(), product.category(), 112, 92).radius(10);
                art.setPreferredSize(new Dimension(112, 92));
                card.add(art, BorderLayout.WEST);
                JPanel description = Theme.column();
                JPanel titleLine = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); titleLine.setOpaque(false);
                titleLine.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
                JLabel name = Theme.label(product.name()); name.setFont(Theme.BOLD.deriveFont(16f)); name.putClientProperty("html.disable", true);
                titleLine.add(name); titleLine.add(Theme.status(product.hidden() ? "Hidden" : product.stock() == 0 ? "Out of stock" : "Visible"));
                description.add(titleLine); description.add(Box.createVerticalStrut(4));
                JLabel price = Theme.label(Money.whole(product.priceCentavos())); price.setFont(Theme.DISPLAY.deriveFont(19f));
                description.add(price); description.add(Box.createVerticalStrut(2));
                description.add(Theme.muted(product.category() + "  ·  " + product.stock() + " in stock  ·  "
                        + String.join(", ", product.pickupLocations().stream().map(MarketplacePanel::shortSpot).toList())));
                if (product.hidden()) {
                    JTextArea reason = Theme.prose("Admin feedback: " + product.moderationReason());
                    reason.setForeground(Theme.RED); reason.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0)); description.add(reason);
                }
                JPanel middle = new JPanel(new BorderLayout()); middle.setOpaque(false); middle.add(description, BorderLayout.CENTER);
                card.add(middle);
                JButton edit = Theme.button("Edit", () -> app.edit(product)), remove = Theme.danger("Remove", () -> remove(product));
                edit.setIcon(Icons.of("edit", 15)); edit.setIconTextGap(6);
                edit.setEnabled(!busy); remove.setEnabled(!busy);
                JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); buttons.setOpaque(false); buttons.add(edit); buttons.add(remove);
                JPanel buttonsHolder = new JPanel(new GridBagLayout()); buttonsHolder.setOpaque(false); buttonsHolder.add(buttons);
                card.add(buttonsHolder, BorderLayout.EAST);
                card.setMaximumSize(new Dimension(Integer.MAX_VALUE, product.hidden() ? 160 : 122));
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

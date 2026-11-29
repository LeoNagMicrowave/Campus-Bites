package com.campusbites.ui;

import com.campusbites.model.Product;
import java.awt.*;
import javax.swing.*;

/** One listing: a large food tile on the left, what it is and how to reserve it on the right. */
public final class FoodDetailsPanel extends JPanel implements Tasks.FailureFeedback {
    private final JLabel feedback = Theme.label(" ");
    private boolean needsRefresh;
    @Override public void failed(String message) {
        needsRefresh = true; feedback.setText("Please refresh availability before trying again.");
        feedback.setForeground(Theme.RED); feedback.setToolTipText(message);
    }
    public FoodDetailsPanel(AppWindow app, Product product) {
        super(new BorderLayout(0, 16));
        setOpaque(false);
        JButton back = Theme.link("← Back to browse", () -> app.navigate("Home / Browse"));
        back.setFont(Theme.MEDIUM.deriveFont(14.5f));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.add(back, BorderLayout.WEST);
        top.add(Theme.button("Refresh availability", () -> app.details(product.id())), BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        Theme.Card card = new Theme.Card(new BorderLayout(28, 0), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 28));
        int stock = product.stock();
        FoodArt art = new FoodArt(product.imagePath(), product.category(), 420, 380).radius(12)
                .tag(stock <= 0 ? "Sold out" : stock <= 3 ? "Only " + stock + " left" : stock + " left", stock > 0 && stock <= 3);
        art.setPreferredSize(new Dimension(420, 380));
        JPanel artHolder = new JPanel(new BorderLayout()); artHolder.setOpaque(false); artHolder.add(art, BorderLayout.NORTH);
        card.add(artHolder, BorderLayout.WEST);

        JPanel info = Theme.column();
        info.add(Theme.status(product.category())); info.add(Box.createVerticalStrut(10));
        JTextArea name = Theme.prose(product.name()); name.setFont(Theme.DISPLAY.deriveFont(30f)); info.add(name);
        info.add(Box.createVerticalStrut(4));
        JLabel price = Theme.label(Money.whole(product.priceCentavos())); price.setFont(Theme.DISPLAY.deriveFont(26f)); info.add(price);
        info.add(Box.createVerticalStrut(6));
        String spots = String.join(", ", product.pickupLocations().stream().map(MarketplacePanel::shortSpot).toList());
        info.add(Theme.muted("by " + product.sellerName() + "  ·  " + stock + " available  ·  " + spots));
        info.add(Box.createVerticalStrut(18)); info.add(Theme.divider()); info.add(Box.createVerticalStrut(16));
        JLabel about = Theme.label("About this food"); about.setFont(Theme.BOLD.deriveFont(15f)); info.add(about);
        info.add(Box.createVerticalStrut(6));
        JTextArea description = Theme.prose(product.description()); description.setFont(Theme.BODY.deriveFont(15f));
        description.setForeground(Color.decode("#4A4740")); info.add(description);
        info.add(Box.createVerticalStrut(20));

        JComboBox<String> pickup = new JComboBox<>(product.pickupLocations().toArray(String[]::new));
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, Math.max(1, stock), 1));
        JPanel controls = new JPanel(new GridLayout(1, 2, 12, 0)); controls.setOpaque(false);
        JPanel locationField = Theme.column(), quantityField = Theme.column();
        AuthPanel.field(locationField, "Pick up at", pickup); AuthPanel.field(quantityField, "Quantity", quantity);
        controls.add(locationField); controls.add(quantityField);
        controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        info.add(controls); info.add(Box.createVerticalStrut(10));
        JLabel cash = Theme.muted("Cash on pickup only. No delivery or online payment.");
        cash.setIcon(new Icons("cash", 15, Theme.MUTED)); cash.setIconTextGap(6);
        info.add(cash); info.add(Box.createVerticalStrut(18));

        JButton order = Theme.primary("Place Order · " + Money.format(product.priceCentavos()), () -> {});
        quantity.addChangeListener(e -> order.setText("Place Order · " + Money.format(Math.multiplyExact(product.priceCentavos(), ((Number) quantity.getValue()).longValue()))));
        boolean own = app.user().id() == product.sellerId();
        order.setEnabled(!own && product.active() && stock > 0);
        order.addActionListener(e -> {
            try { quantity.commitEdit(); } catch (java.text.ParseException ex) { Tasks.error(this, new IllegalArgumentException("Enter a valid quantity.")); return; }
            int count = ((Number) quantity.getValue()).intValue(); String location = (String) pickup.getSelectedItem();
            if (JOptionPane.showConfirmDialog(this, "Order " + count + " × " + product.name() + " for " + Money.format(Math.multiplyExact(product.priceCentavos(), count))
                    + "?\nPickup: " + location + "\nPayment: cash on pickup", "Confirm your order", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            long buyer = app.user().id(), version = app.screenVersion(); order.setEnabled(false);
            Tasks.run(this, () -> app.service().placeOrder(buyer, product.id(), count, location), saved -> {
                if (app.user() != null && app.user().id() == buyer && app.screenVersion() == version) {
                    JOptionPane.showMessageDialog(this, "Order placed. Your seller will confirm a pickup time."); app.navigate("My Orders");
                }
            }, () -> order.setEnabled(!needsRefresh));
        });
        JPanel actions = new JPanel(new GridLayout(1, own ? 1 : 2, 10, 0)); actions.setOpaque(false);
        actions.add(order);
        if (!own) actions.add(Theme.button("Message seller", () -> app.conversation(product.sellerId(), product.id())));
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        info.add(actions);
        if (own) { info.add(Box.createVerticalStrut(8)); info.add(Theme.muted("This is your listing. Manage it from Sell food.")); }
        info.add(Box.createVerticalStrut(8)); info.add(feedback);
        JPanel infoHolder = new JPanel(new BorderLayout()); infoHolder.setOpaque(false); infoHolder.add(info, BorderLayout.NORTH);
        card.add(infoHolder);
        JPanel holder = new JPanel(new BorderLayout()); holder.setOpaque(false); holder.add(card, BorderLayout.NORTH);
        add(Theme.scroll(holder));
    }
}

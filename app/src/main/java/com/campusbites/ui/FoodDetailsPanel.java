package com.campusbites.ui;

import com.campusbites.model.Product;
import java.awt.*;
import javax.swing.*;

public final class FoodDetailsPanel extends JPanel implements Tasks.FailureFeedback {
    private final JLabel feedback = Theme.label(" ");
    private boolean needsRefresh;
    @Override public void failed(String message) {
        needsRefresh = true; feedback.setText("Please refresh availability before trying again.");
        feedback.setForeground(Theme.RED); feedback.setToolTipText(message);
    }
    public FoodDetailsPanel(AppWindow app, Product product) {
        super(new BorderLayout(0, 16));
        add(Theme.row(Theme.button("← Back to menu", () -> app.navigate("Home / Browse")),
                Theme.button("Refresh availability", () -> app.details(product.id()))), BorderLayout.NORTH);
        Theme.Card card = new Theme.Card(new GridLayout(1, 2, 28, 0), Theme.WHITE);
        card.add(new FoodArt(product.imagePath(), product.category(), 400, 400));
        JPanel info = Theme.column(); info.add(Theme.heading(product.name(), 28));
        JLabel price = Theme.heading(Money.format(product.priceCentavos()), 28); price.setForeground(Theme.RED); info.add(price);
        info.add(Theme.label("Made by " + product.sellerName())); info.add(Theme.status(product.stock() + " available · " + product.category()));
        JTextArea description = new JTextArea(product.description()); description.setEditable(false);
        description.setLineWrap(true); description.setWrapStyleWord(true); description.setOpaque(false);
        AuthPanel.field(info, "A little about this bite", Theme.scroll(description));
        JComboBox<String> pickup = new JComboBox<>(product.pickupLocations().toArray(String[]::new));
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, Math.max(1, product.stock()), 1));
        JPanel actions = Theme.column();
        actions.add(feedback);
        JPanel controls = new JPanel(new GridLayout(1, 2, 10, 0)); controls.setOpaque(false);
        JPanel locationField = Theme.column(), quantityField = Theme.column();
        AuthPanel.field(locationField, "Pick up at", pickup); AuthPanel.field(quantityField, "Quantity", quantity);
        controls.add(locationField); controls.add(quantityField);
        controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        actions.add(controls); actions.add(new JLabel("Cash on pickup only"));
        JButton order = Theme.primary("Place Order · " + Money.format(product.priceCentavos()), () -> {});
        quantity.addChangeListener(e -> order.setText("Place Order · " + Money.format(Math.multiplyExact(product.priceCentavos(), ((Number) quantity.getValue()).longValue()))));
        boolean own = app.user().id() == product.sellerId();
        order.setEnabled(!own && product.active() && product.stock() > 0);
        if (own) info.add(new JLabel("This is your listing. Manage it from Sell Food."));
        order.addActionListener(e -> {
            try { quantity.commitEdit(); } catch (java.text.ParseException ex) { Tasks.error(this, new IllegalArgumentException("Enter a valid quantity.")); return; }
            int count = ((Number) quantity.getValue()).intValue(); String location = (String) pickup.getSelectedItem();
            if (JOptionPane.showConfirmDialog(this, "Order " + count + " × " + product.name() + " for " + Money.format(Math.multiplyExact(product.priceCentavos(), count))
                    + "?\nPickup: " + location + "\nPayment: cash on pickup", "Confirm your bite", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            long buyer = app.user().id(), version = app.screenVersion(); order.setEnabled(false);
            Tasks.run(this, () -> app.service().placeOrder(buyer, product.id(), count, location), saved -> {
                if (app.user() != null && app.user().id() == buyer && app.screenVersion() == version) {
                    JOptionPane.showMessageDialog(this, "Order placed! Your seller will confirm it soon."); app.navigate("My Orders");
                }
            }, () -> order.setEnabled(!needsRefresh));
        });
        actions.add(Box.createVerticalStrut(10)); actions.add(order);
        if (!own) {
            actions.add(Box.createVerticalStrut(6));
            actions.add(Theme.button("Message seller", () -> app.conversation(product.sellerId(), product.id())));
        }
        JPanel right = new JPanel(new BorderLayout()); right.setOpaque(false);
        right.add(Theme.scroll(info)); right.add(actions, BorderLayout.SOUTH);
        card.add(right); add(card);
    }
}

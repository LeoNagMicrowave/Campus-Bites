package com.campusbites.ui;

import java.awt.BorderLayout;
import javax.swing.*;

/** Historical rows remain available after listings are removed. */
public final class HistoryPanel extends JPanel {
    public HistoryPanel(AppWindow app) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Purchases", new OrdersPanel(app, false, true));
        JPanel sales = new JPanel(new BorderLayout()); sales.setOpaque(false); sales.add(Theme.label("Checking your seller access…")); tabs.addTab("Sales", sales);
        long actor = app.user().id(), screen = app.screenVersion();
        Tasks.run(this, () -> {
            var profile = app.service().sellerStatus(actor);
            int bought = app.service().buyerOrders(actor).size();
            int sold = profile.status().equals("APPROVED") ? app.service().sellerOrders(actor).size() : 0;
            return new Object[]{profile, bought, sold};
        }, result -> {
            if (app.user() == null || app.user().id() != actor || app.screenVersion() != screen) return;
            var profile = (com.campusbites.model.SellerProfile) result[0];
            tabs.setTitleAt(0, "Purchases  " + result[1]); tabs.setTitleAt(1, "Sales  " + result[2]);
            tabs.getAccessibleContext().setAccessibleDescription(result[1] + " purchases, " + result[2] + " sales");
            sales.removeAll();
            if (profile.status().equals("APPROVED")) sales.add(new OrdersPanel(app, true, true));
            else sales.add(Theme.empty("No sales yet", "Apply to become a verified seller before creating listings. Your purchases are available in the Purchases tab.", "View seller application", () -> app.navigate("Sell Food")), BorderLayout.NORTH);
            sales.revalidate(); sales.repaint();
        });
        add(tabs);
    }
}

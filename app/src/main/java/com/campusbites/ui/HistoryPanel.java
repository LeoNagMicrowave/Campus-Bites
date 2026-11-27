package com.campusbites.ui;

import java.awt.BorderLayout;
import javax.swing.*;

/** Historical rows remain available after listings are removed. */
public final class HistoryPanel extends JPanel {
    public HistoryPanel(AppWindow app) {
        super(new BorderLayout(0, 12));
        JPanel heading = Theme.column(); heading.add(Theme.heading("Your campus food story", 25));
        heading.add(Theme.label("Every purchase and sale stays here, including cancelled or rejected orders."));
        add(heading, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Purchases", new OrdersPanel(app, false, true));
        JPanel sales = new JPanel(new BorderLayout()); sales.add(Theme.label("Checking your seller access…")); tabs.addTab("Sales", sales);
        long actor = app.user().id(), screen = app.screenVersion();
        Tasks.run(this, () -> app.service().sellerStatus(actor), profile -> {
            if (app.user() == null || app.user().id() != actor || app.screenVersion() != screen) return;
            sales.removeAll();
            if (profile.status().equals("APPROVED")) sales.add(new OrdersPanel(app, true, true));
            else sales.add(Theme.empty("Your future sales belong here", "Apply to become a verified seller before creating listings. Your purchases are available in the Purchases tab.", "View seller application", () -> app.navigate("Sell Food")));
            sales.revalidate(); sales.repaint();
        });
        add(tabs);
    }
}

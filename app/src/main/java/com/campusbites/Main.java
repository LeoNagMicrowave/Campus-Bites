package com.campusbites;

import com.campusbites.ui.Theme;
import com.campusbites.ui.AppWindow;
import com.campusbites.ui.Tasks;
import com.campusbites.service.MarketplaceService;
import javax.swing.SwingUtilities;

public final class Main {
    private Main() {}
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            Tasks.run(null, MarketplaceService::openDefault, service -> {
                boolean setup = java.util.Arrays.asList(args).contains("--setup-admin");
                AppWindow app = new AppWindow(service, setup); app.setVisible(true);
            });
        });
    }
}

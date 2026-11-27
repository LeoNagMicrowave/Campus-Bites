package com.campusbites;

import com.campusbites.model.Product;
import com.campusbites.model.ProductDraft;
import com.campusbites.model.OrderStatus;
import com.campusbites.model.User;
import com.campusbites.model.ApplicationDraft;
import com.campusbites.service.MarketplaceService;
import com.campusbites.ui.AppWindow;
import com.campusbites.ui.Theme;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Exercises the actual desktop controls; requires a graphical desktop. */
class SwingSmokeTest {
    @TempDir Path directory;
    private AppWindow app;

    @Test void explicitAdministratorSetupUsesChosenCredentialsAndFitsDesktopSizes() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "A graphical desktop is required for Swing smoke testing");
        MarketplaceService service = new MarketplaceService(directory, "school.test");
        Timer dialogs = edt(() -> {
            Theme.install(); app = new AppWindow(service, true);
            app.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE); app.setVisible(true);
            Timer timer = new Timer(80, event -> {
                for (Window window : Window.getWindows()) if (window instanceof JDialog && window.isShowing())
                    for (JOptionPane pane : components(window, JOptionPane.class)) pane.setValue(JOptionPane.OK_OPTION);
            });
            timer.start(); return timer;
        });
        try {
            await(() -> hasPanel("AdminSetupPanel"));
            capture("campus-bites-admin-setup-1024x650.png", 1024, 650);
            edt(() -> {
                List<JTextField> text = visible(JTextField.class).stream().filter(field -> !(field instanceof JPasswordField)).toList();
                text.get(0).setText("Chosen Campus Administrator"); text.get(1).setText("CHOSEN-ADMIN"); text.get(2).setText("chosen@school.test");
                for (JPasswordField password : visible(JPasswordField.class)) password.setText("ChosenAdminPassword!123");
                buttonExact("Create administrator").doClick(); return null;
            });
            await(() -> hasPanel("AuthPanel"));
            assertTrue(service.hasAdmin()); assertNull(service.currentUser());
            loginThroughControls("CHOSEN-ADMIN", "ChosenAdminPassword!123");
            await(() -> app.user() != null && app.user().isAdmin() && hasPanel("AdminPanel"));
            await(() -> visible(JLabel.class).stream().anyMatch(label -> "Registered students".equals(label.getText())));
            capture("campus-bites-admin-fresh-1280x800.png", 1280, 800);
            capture("campus-bites-admin-fresh-1024x650.png", 1024, 650);
            capture("campus-bites-admin-fresh-1600x900.png", 1600, 900);
            edt(() -> {
                JButton settings = buttonExact("Admin Settings");
                java.awt.Point bottom = SwingUtilities.convertPoint(settings, 0, settings.getHeight(), app.getContentPane());
                assertTrue(bottom.y <= app.getContentPane().getHeight(), "Admin navigation must fit the window");
                assertTrue(buttonExact("Log out").isShowing());
                assertTrue(visibleButtonsContaining("Sell Food").isEmpty());
                return null;
            });
        } finally {
            edt(() -> {
                dialogs.stop();
                for (Window window : Window.getWindows()) if (window == app || window.getOwner() == app) window.dispose();
                return null;
            });
        }
    }

    @Test void buyerCanUseDesktopScreensAtBothSizesAndLogOut() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "A graphical desktop is required for Swing smoke testing");
        MarketplaceService service = new MarketplaceService(directory, "school.test");
        User administrator = service.setupAdmin("Campus Administrator", "ADMIN", "admin@school.test", "CampusBites123".toCharArray());
        User seller = service.register("Sam Seller", "SELLER", "sam@school.test", "CampusBites123".toCharArray());
        User buyer = service.register("Bea Buyer", "BUYER", "bea@school.test", "CampusBites123".toCharArray());
        service.login("SELLER", "CampusBites123".toCharArray());
        var application = service.submitApplication(seller.id(), new ApplicationDraft("Sam's Kitchen", "Fresh campus meals", List.of("Meals", "Snacks", "Drinks", "Desserts"), true));
        MarketplaceService adminClient = new MarketplaceService(directory, "school.test");
        adminClient.login("ADMIN", "CampusBites123".toCharArray());
        adminClient.reviewApplication(administrator.id(), application.id(), true, "Approved for desktop smoke test");
        Product meal = service.saveProduct(seller.id(), new ProductDraft("Adobo Rice Bowl", "Fresh homemade adobo with rice.",
                6500, 8, "Meals", "", List.of("Main Lobby", "Canteen Area")), null);
        service.saveProduct(seller.id(), new ProductDraft("Turon", "Three crispy banana rolls.",
                2500, 12, "Snacks", "", List.of("Main Lobby")), null);
        service.saveProduct(seller.id(), new ProductDraft("Iced Milo", "A chilled chocolate study break.",
                3000, 10, "Drinks", "", List.of("Canteen Area")), null);
        service.saveProduct(seller.id(), new ProductDraft("Ube Cookies", "Soft homemade purple yam cookies.",
                4000, 6, "Desserts", "", List.of("Library Entrance")), null);
        service.logout();
        Timer dialogs = edt(() -> {
            Theme.install();
            app = new AppWindow(service);
            app.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            app.setVisible(true);
            Timer timer = new Timer(80, event -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JDialog && window.isShowing()) {
                        for (JOptionPane pane : components(window, JOptionPane.class)) {
                            if (pane.getWantsInput()) pane.setInputValue("2026-11-21 12:30");
                            for (JTextArea reason : components(pane, JTextArea.class))
                                if (reason.isEditable()) reason.setText("Reviewed during desktop testing");
                            pane.setValue(JOptionPane.YES_OPTION);
                        }
                    }
                }
            });
            timer.start();
            return timer;
        });
        try {
            capture("campus-bites-auth-1024x650.png", 1024, 650);
            edt(() -> { selectTab("Create account"); return null; });
            capture("campus-bites-registration-1024x650.png", 1024, 650);
            edt(() -> { selectTab("Log in"); return null; });
            edt(() -> {
                List<JTextField> fields = visible(JTextField.class);
                fields.stream().filter(field -> !(field instanceof JPasswordField)).findFirst().orElseThrow().setText("BUYER");
                visible(JPasswordField.class).get(0).setText("CampusBites123");
                buttonContaining("Log in").doClick();
                return null;
            });
            await(() -> app.user() != null && !visibleButtonsContaining("Take a look").isEmpty());
            assertEquals(buyer.id(), edt(() -> app.user().id()).longValue());
            capture("campus-bites-1280x800.png", 1280, 800);
            capture("campus-bites-1024x650.png", 1024, 650);
            edt(() -> {
                app.setSize(1280, 800);
                JPanel card = visible(JPanel.class).stream()
                        .filter(panel -> panel.getClass().getSimpleName().equals("ProductCard"))
                        .filter(panel -> components(panel, JLabel.class).stream().anyMatch(label -> meal.name().equals(label.getText())))
                        .findFirst().orElseThrow();
                components(card, JButton.class).get(0).doClick();
                return null;
            });
            await(() -> hasPanel("FoodDetailsPanel"));
            capture("campus-bites-details-1024x650.png", 1024, 650);
            adminClient.suspendUser(administrator.id(), buyer.id(), "Campus identity review required");
            edt(() -> { buttonContaining("Place Order").doClick(); return null; });
            await(() -> hasPanel("RestrictedPanel"));
            assertTrue(edt(() -> visibleButtonsContaining("Home / Browse").isEmpty()));
            assertTrue(edt(() -> visible(JTextArea.class).stream().anyMatch(area -> area.getText().contains("Campus identity review required"))));
            capture("campus-bites-restricted-1024x650.png", 1024, 650);
            assertTrue(adminClient.adminOrders(administrator.id()).isEmpty());
            assertEquals(8, adminClient.adminProducts(administrator.id(), "Adobo").get(0).stock());
            adminClient.reactivateUser(administrator.id(), buyer.id(), "Campus identity verified");
            edt(() -> { buttonExact("Refresh account status").doClick(); return null; });
            await(() -> app.user() != null && !app.user().isSuspended() && hasPanel("MarketplacePanel"));
            edt(() -> { app.details(meal.id()); return null; });
            await(() -> hasPanel("FoodDetailsPanel"));
            edt(() -> {
                visible(JSpinner.class).get(0).setValue(2);
                assertTrue(buttonContaining("Place Order").getText().contains("130"));
                buttonContaining("Place Order").doClick();
                return null;
            });
            await(() -> hasPanel("OrdersPanel") && !visibleButtonsContaining("Cancel order").isEmpty());
            capture("campus-bites-orders-1024x650.png", 1024, 650);
            assertEquals(1, service.buyerOrders(buyer.id()).size());
            assertEquals(6, service.product(meal.id()).stock());

            for (String page : List.of("History", "Sell Food", "Profile", "Messages", "Home / Browse")) {
                edt(() -> { buttonExact(page).doClick(); return null; });
                String expected = switch (page) {
                    case "History" -> "HistoryPanel";
                    case "Sell Food" -> "SellerApplicationPanel";
                    case "Profile" -> "ProfilePanel";
                    case "Messages" -> "MessagingPanel";
                    default -> "MarketplacePanel";
                };
                await(() -> hasPanel(expected));
                if (page.equals("History")) {
                    await(() -> visible(JList.class).stream().anyMatch(list -> list.getModel().getSize() > 0));
                    capture("campus-bites-history-1024x650.png", 1024, 650);
                }
            }

            edt(() -> { buttonExact("Sell Food").doClick(); return null; });
            await(() -> hasPanel("SellerApplicationPanel") && !visibleButtonsContaining("Submit seller application").isEmpty());
            capture("campus-bites-application-1024x650.png", 1024, 650);
            edt(() -> {
                visible(JTextField.class).stream().filter(JTextField::isEditable).findFirst().orElseThrow().setText("Bea's Bake Shop");
                visible(JTextArea.class).stream().filter(JTextArea::isEditable).findFirst().orElseThrow().setText("I would like to share homemade baked snacks.");
                visible(JCheckBox.class).stream().filter(box -> box.getText().equals("Desserts") || box.getText().startsWith("I agree")).forEach(AbstractButton::doClick);
                buttonExact("Submit seller application").doClick(); return null;
            });
            await(() -> visible(JLabel.class).stream().anyMatch(label -> "PENDING".equals(label.getText())));
            assertEquals("PENDING", service.sellerStatus(buyer.id()).status());

            edt(() -> { app.conversation(seller.id(), meal.id()); return null; });
            await(() -> hasPanel("MessagingPanel"));
            edt(() -> {
                visible(JTextArea.class).stream().filter(JTextArea::isEditable).findFirst().orElseThrow().setText("See you at the lobby!");
                buttonExact("Send message").doClick();
                return null;
            });
            await(() -> visible(JTextArea.class).stream().filter(area -> !area.isEditable())
                    .anyMatch(area -> area.getText().contains("See you at the lobby!")));
            assertEquals(1, service.messages(buyer.id(), seller.id()).size());
            capture("campus-bites-messages-1024x650.png", 1024, 650);

            edt(() -> { buttonExact("Profile").doClick(); return null; });
            await(() -> hasPanel("ProfilePanel"));
            edt(() -> {
                visible(JTextField.class).get(0).setText("Bea Updated");
                buttonExact("Save display name").doClick();
                return null;
            });
            await(() -> app.user().fullName().equals("Bea Updated"));
            capture("campus-bites-profile-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Log out").doClick(); return null; });
            await(() -> app.user() == null && hasPanel("AuthPanel"));
            assertTrue(edt(() -> visible(JTextField.class).stream().allMatch(field -> field.getText().isEmpty())));

            edt(() -> {
                visible(JTextField.class).stream().filter(field -> !(field instanceof JPasswordField)).findFirst().orElseThrow().setText("SELLER");
                visible(JPasswordField.class).get(0).setText("CampusBites123");
                buttonContaining("Log in").doClick(); return null;
            });
            await(() -> app.user() != null && app.user().id() == seller.id() && hasPanel("MarketplacePanel"));
            edt(() -> { buttonExact("Sell Food").doClick(); return null; });
            await(() -> hasPanel("SellerPanel") && !visibleButtonsContaining("Accept order").isEmpty());
            capture("campus-bites-seller-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("+ Add listing").doClick(); return null; });
            await(() -> hasPanel("ProductFormPanel"));
            capture("campus-bites-productform-1024x650.png", 1024, 650);
            assertTrue(edt(() -> buttonExact("Save listing").isShowing()));
            assertEquals(3, edt(() -> visible(JCheckBox.class).size()).intValue());
            edt(() -> {
                List<JTextField> fields = visible(JTextField.class).stream().filter(field -> !(field instanceof JFormattedTextField)).toList();
                fields.get(0).setText("Student Brownies"); fields.get(1).setText("35.50");
                visible(JTextArea.class).stream().filter(JTextArea::isEditable).findFirst().orElseThrow().setText("Freshly baked chocolate brownies.");
                visible(JSpinner.class).get(0).setValue(4);
                visible(JComboBox.class).get(0).setSelectedItem("Desserts");
                visible(JCheckBox.class).stream().filter(box -> box.getText().equals("Main Lobby")).findFirst().orElseThrow().doClick();
                buttonExact("Save listing").doClick(); return null;
            });
            await(() -> hasPanel("SellerPanel"));
            edt(() -> { selectTab("My listings"); return null; });
            await(() -> listingCard("Student Brownies") != null);
            edt(() -> { cardButton("Student Brownies", "Edit").doClick(); return null; });
            await(() -> hasPanel("ProductFormPanel"));
            edt(() -> {
                visible(JTextField.class).stream().filter(field -> !(field instanceof JFormattedTextField)).toList().get(1).setText("37.50");
                buttonExact("Save listing").doClick(); return null;
            });
            await(() -> hasPanel("SellerPanel"));
            edt(() -> { selectTab("My listings"); return null; });
            await(() -> listingCard("Student Brownies") != null);
            Product brownie = service.productsBySeller(seller.id()).stream().filter(product -> product.name().equals("Student Brownies")).findFirst().orElseThrow();
            assertEquals(3750, brownie.priceCentavos());
            edt(() -> { cardButton("Student Brownies", "Remove").doClick(); return null; });
            await(() -> listingCard("Student Brownies") == null);
            assertFalse(service.product(brownie.id()).active());
            edt(() -> { selectTab("Incoming orders"); return null; });
            for (String action : List.of("Accept order", "Start preparing", "Mark ready for pickup", "Mark completed")) {
                await(() -> !visibleButtonsContaining(action).isEmpty() && buttonExact(action).isEnabled());
                edt(() -> { buttonExact(action).doClick(); return null; });
            }
            await(() -> visible(JLabel.class).stream().anyMatch(label -> "Completed".equals(label.getText())));
            assertEquals(OrderStatus.COMPLETED, service.sellerOrders(seller.id()).get(0).status());
            assertEquals("2026-11-21 12:30", service.sellerOrders(seller.id()).get(0).pickupTime());
            assertEquals(6, service.product(meal.id()).stock());

            edt(() -> { buttonExact("Log out").doClick(); return null; });
            await(() -> app.user() == null && hasPanel("AuthPanel"));
            loginThroughControls("ADMIN", "CampusBites123");
            await(() -> app.user() != null && app.user().isAdmin() && hasPanel("AdminPanel"));
            await(() -> visible(JLabel.class).stream().anyMatch(label -> "Registered students".equals(label.getText())));
            capture("campus-bites-admin-dashboard-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Seller Applications").doClick(); return null; });
            await(() -> !visible(JTable.class).isEmpty() && visible(JTable.class).get(0).getRowCount() == 2);
            edt(() -> { visible(JTextField.class).get(0).setText("Bea"); return null; });
            await(() -> visible(JTable.class).get(0).getRowCount() == 1 && !visibleButtonsContaining("Approve seller").isEmpty());
            capture("campus-bites-admin-applications-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Approve seller").doClick(); return null; });
            await(() -> tableContains("APPROVED"));
            assertEquals("APPROVED", adminClient.adminSellerStatuses(administrator.id()).get(buyer.id()).status());

            edt(() -> { buttonExact("Students").doClick(); return null; });
            await(() -> !visible(JTable.class).isEmpty() && visible(JTable.class).get(0).getRowCount() == 2);
            edt(() -> { visible(JTextField.class).get(0).setText("Bea"); return null; });
            await(() -> visible(JTable.class).get(0).getRowCount() == 1 && !visibleButtonsContaining("Suspend account").isEmpty());
            edt(() -> { buttonExact("Suspend account").doClick(); return null; });
            await(() -> !visibleButtonsContaining("Reactivate account").isEmpty() && buttonExact("Reactivate account").isEnabled());
            assertTrue(adminClient.adminUsers(administrator.id(), "Bea").get(0).isSuspended());
            capture("campus-bites-admin-students-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Reactivate account").doClick(); return null; });
            await(() -> !visibleButtonsContaining("Suspend account").isEmpty() && buttonExact("Suspend account").isEnabled());

            edt(() -> { buttonExact("Food Listings").doClick(); return null; });
            await(() -> !visible(JTable.class).isEmpty() && visible(JTable.class).get(0).getRowCount() == 5);
            edt(() -> { visible(JTextField.class).get(0).setText("Adobo"); return null; });
            await(() -> visible(JTable.class).get(0).getRowCount() == 1 && !visibleButtonsContaining("Hide listing").isEmpty());
            edt(() -> { buttonExact("Hide listing").doClick(); return null; });
            await(() -> !visibleButtonsContaining("Restore listing").isEmpty() && buttonExact("Restore listing").isEnabled());
            capture("campus-bites-admin-listings-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Restore listing").doClick(); return null; });
            await(() -> !visibleButtonsContaining("Hide listing").isEmpty() && buttonExact("Hide listing").isEnabled());
            assertEquals(6, adminClient.adminProducts(administrator.id(), "Adobo").get(0).stock());
            assertFalse(adminClient.adminProducts(administrator.id(), "Adobo").get(0).hidden());

            edt(() -> { buttonExact("Orders").doClick(); return null; });
            await(() -> !visible(JTable.class).isEmpty() && visible(JTable.class).get(0).getRowCount() == 1);
            assertTrue(edt(() -> visibleButtonsContaining("Mark completed").isEmpty()));
            capture("campus-bites-admin-orders-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Activity Logs").doClick(); return null; });
            await(() -> !visible(JTable.class).isEmpty() && visible(JTable.class).get(0).getRowCount() >= 6);
            capture("campus-bites-admin-logs-1024x650.png", 1024, 650);
            edt(() -> { buttonExact("Admin Settings").doClick(); return null; });
            await(() -> visible(JPasswordField.class).size() == 3);
            capture("campus-bites-admin-settings-1024x650.png", 1024, 650);
            edt(() -> {
                List<JPasswordField> passwords = visible(JPasswordField.class);
                passwords.get(0).setText("CampusBites123");
                passwords.get(1).setText("NewAdminPassword456"); passwords.get(2).setText("NewAdminPassword456");
                buttonExact("Change administrator password").doClick(); return null;
            });
            await(() -> visible(JPasswordField.class).stream().allMatch(field -> field.getPassword().length == 0));
            edt(() -> { buttonExact("Log out").doClick(); return null; });
            await(() -> app.user() == null && hasPanel("AuthPanel"));
            loginThroughControls("ADMIN", "NewAdminPassword456");
            await(() -> app.user() != null && app.user().isAdmin() && hasPanel("AdminPanel"));
        } finally {
            edt(() -> {
                dialogs.stop();
                for (Window window : Window.getWindows()) if (window == app || window.getOwner() == app) window.dispose();
                return null;
            });
        }
    }

    private void capture(String filename, int width, int height) throws Exception {
        edt(() -> { app.setSize(width, height); app.validate(); return null; });
        BufferedImage rendered = edt(() -> {
            app.validate();
            assertEquals(width, app.getWidth()); assertEquals(height, app.getHeight());
            if (app.user() != null && !app.user().isAdmin() && !app.user().isSuspended()) {
                assertTrue(buttonExact("Home / Browse").isShowing());
                assertTrue(buttonExact("Profile").getWidth() > 0);
            } else if (app.user() != null && app.user().isAdmin()) {
                JButton last = buttonExact("Admin Settings");
                java.awt.Point bottom = SwingUtilities.convertPoint(last, 0, last.getHeight(), app.getContentPane());
                assertTrue(bottom.y <= app.getContentPane().getHeight(), "All admin navigation must fit at " + width + "x" + height);
            }
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            try { app.paint(graphics); } finally { graphics.dispose(); }
            return image;
        });
        Path reports = Path.of("build", "reports");
        Files.createDirectories(reports);
        assertTrue(ImageIO.write(rendered, "png", reports.resolve(filename).toFile()));
    }

    private boolean hasPanel(String name) {
        return components(app, JPanel.class).stream().anyMatch(panel -> panel.isShowing() && panel.getClass().getSimpleName().equals(name));
    }
    private void loginThroughControls(String identifier, String password) throws Exception {
        edt(() -> {
            visible(JTextField.class).stream().filter(field -> !(field instanceof JPasswordField)).findFirst().orElseThrow().setText(identifier);
            visible(JPasswordField.class).get(0).setText(password);
            buttonContaining("Log in").doClick(); return null;
        });
    }
    private boolean tableContains(String text) {
        for (JTable table : visible(JTable.class))
            for (int row = 0; row < table.getRowCount(); row++)
                for (int column = 0; column < table.getColumnCount(); column++)
                    if (text.equals(String.valueOf(table.getValueAt(row, column)))) return true;
        return false;
    }
    private void selectTab(String title) {
        for (JTabbedPane tabs : visible(JTabbedPane.class)) {
            int index = tabs.indexOfTab(title);
            if (index >= 0) { tabs.setSelectedIndex(index); return; }
        }
        fail("Missing tab: " + title);
    }
    private JPanel listingCard(String name) {
        return visible(JPanel.class).stream().filter(panel -> panel.getClass().getSimpleName().equals("Card"))
                .filter(panel -> components(panel, JLabel.class).stream().anyMatch(label -> name.equals(label.getText())))
                .findFirst().orElse(null);
    }
    private JButton cardButton(String name, String action) {
        return components(listingCard(name), JButton.class).stream().filter(button -> action.equals(button.getText())).findFirst().orElseThrow();
    }
    private JButton buttonExact(String text) {
        return visible(JButton.class).stream().filter(button -> text.equals(button.getText())).findFirst().orElseThrow();
    }
    private JButton buttonContaining(String text) { return visibleButtonsContaining(text).get(0); }
    private List<JButton> visibleButtonsContaining(String text) {
        return visible(JButton.class).stream().filter(button -> button.getText() != null && button.getText().contains(text)).toList();
    }
    private <T extends Component> List<T> visible(Class<T> type) {
        return components(app, type).stream().filter(Component::isShowing).toList();
    }
    private static <T extends Component> List<T> components(Component root, Class<T> type) {
        List<T> result = new ArrayList<>();
        if (type.isInstance(root)) result.add(type.cast(root));
        if (root instanceof Container container) for (Component child : container.getComponents()) result.addAll(components(child, type));
        return result;
    }
    private void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            if (edt(condition::getAsBoolean)) return;
            Thread.sleep(50);
        }
        fail("Desktop did not reach the expected screen or state within 15 seconds");
    }
    private static <T> T edt(Callable<T> work) throws Exception {
        FutureTask<T> result = new FutureTask<>(work);
        SwingUtilities.invokeLater(result);
        return result.get(20, TimeUnit.SECONDS);
    }
}

package com.campusbites.ui;

import com.campusbites.model.Product;
import com.campusbites.model.ProductDraft;
import com.campusbites.service.MarketplaceService;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Reused for adding and editing; UI only, validation is also enforced by the service. */
public final class ProductFormPanel extends JPanel implements Tasks.FailureFeedback {
    private String imagePath;
    private final JLabel feedback = Theme.label("Required fields are marked *");
    @Override public void failed(String message) { feedback.setForeground(Theme.RED); feedback.setText(message); feedback.setToolTipText(message); }
    public ProductFormPanel(AppWindow app, Product existing) {
        super(new BorderLayout(0, 16));
        long actor = app.user().id(), version = app.screenVersion();
        imagePath = existing == null ? "" : existing.imagePath();
        add(Theme.row(Theme.button("← Seller dashboard", () -> app.navigate("Sell Food"))), BorderLayout.NORTH);
        Theme.Card card = new Theme.Card(new GridLayout(1, 2, 24, 0), Theme.WHITE);
        JPanel picture = new JPanel(new BorderLayout(10, 15)); picture.setOpaque(false);
        JComboBox<String> category = new JComboBox<>(MarketplaceService.CATEGORIES.toArray(String[]::new));
        JButton save = Theme.primary("Save listing", () -> {});
        picture.add(new FoodArt(imagePath, existing == null ? "Meals" : existing.category(), 380, 350));
        JButton photo = Theme.button("+ Add a photo", () -> {});
        photo.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.setFileFilter(new FileNameExtensionFilter("Food photos · JPG, JPEG, PNG", "jpg", "jpeg", "png"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            Path source = chooser.getSelectedFile().toPath(); photo.setEnabled(false); save.setEnabled(false);
            Tasks.run(this, () -> app.service().importImage(source), path -> {
                imagePath = path;
                Component old = ((BorderLayout) picture.getLayout()).getLayoutComponent(BorderLayout.CENTER);
                if (old != null) picture.remove(old);
                picture.add(new FoodArt(path, (String) category.getSelectedItem(), 380, 350)); picture.revalidate(); picture.repaint();
            }, () -> { photo.setEnabled(true); save.setEnabled(true); });
        });
        picture.add(photo, BorderLayout.SOUTH); card.add(picture);
        JPanel form = Theme.column(); form.add(Theme.heading(existing == null ? "What's cooking?" : "Freshen up your listing", 26));
        form.add(feedback);
        if (existing != null && existing.hidden()) {
            form.add(Theme.status("Administratively hidden"));
            form.add(Theme.prose("Administrator's reason: " + existing.moderationReason() + "\nEditing cannot clear this restriction."));
        }
        JTextField name = new JTextField(existing == null ? "" : existing.name());
        JTextArea description = new JTextArea(existing == null ? "" : existing.description()); description.setLineWrap(true); description.setWrapStyleWord(true);
        JTextField price = new JTextField(existing == null ? "" : java.math.BigDecimal.valueOf(existing.priceCentavos(), 2).toPlainString());
        JSpinner stock = new JSpinner(new SpinnerNumberModel(existing == null ? 1 : existing.stock(), 0, 1_000_000, 1));
        if (existing != null) category.setSelectedItem(existing.category());
        AuthPanel.field(form, "Product name *", name); AuthPanel.field(form, "Description *", Theme.scroll(description));
        form.add(Box.createVerticalStrut(16)); form.add(Theme.heading("Pricing & availability", 18));
        AuthPanel.field(form, "Price (₱) *", price); AuthPanel.field(form, "Available stock *", stock); AuthPanel.field(form, "Category *", category);
        form.add(Box.createVerticalStrut(12)); form.add(new JLabel("Available pickup spots *"));
        List<JCheckBox> pickup = new ArrayList<>();
        for (String location : MarketplaceService.PICKUP_LOCATIONS) {
            JCheckBox box = new JCheckBox(location); box.setOpaque(false);
            box.setSelected(existing != null && existing.pickupLocations().contains(location)); pickup.add(box); form.add(box);
        }
        save.addActionListener(e -> {
            try {
                stock.commitEdit();
                ProductDraft draft = new ProductDraft(name.getText(), description.getText(), Money.parse(price.getText()),
                        ((Number) stock.getValue()).intValue(), (String) category.getSelectedItem(), imagePath,
                        pickup.stream().filter(AbstractButton::isSelected).map(AbstractButton::getText).toList());
                save.setEnabled(false);
                feedback.setForeground(Theme.BLUE); feedback.setText("Saving your listing…");
                Tasks.run(this, () -> app.service().saveProduct(actor, draft,
                        existing == null ? null : existing.id(), existing == null ? null : existing.stock()), saved -> {
                    if (app.user() != null && app.user().id() == actor && app.screenVersion() == version) {
                        JOptionPane.showMessageDialog(this, "Your listing is saved. Looking delicious!"); app.navigate("Sell Food");
                    }
                }, () -> save.setEnabled(true));
            } catch (Exception ex) {
                Tasks.error(this, ex instanceof java.text.ParseException ? new IllegalArgumentException("Enter a whole stock quantity.") : ex);
            }
        });
        form.add(Box.createVerticalStrut(14));
        form.add(new JLabel("<html>No photo? A food illustration will appear.<br>Zero stock hides a listing from the marketplace.</html>"));
        JPanel right = new JPanel(new BorderLayout(0, 10)); right.setOpaque(false);
        JPanel actions = new JPanel(new BorderLayout(8, 0)); actions.setOpaque(false);
        actions.add(save); actions.add(Theme.button("Cancel", () -> app.navigate("Sell Food")), BorderLayout.EAST);
        right.add(Theme.scroll(form)); right.add(actions, BorderLayout.SOUTH);
        card.add(right); add(card);
    }
}

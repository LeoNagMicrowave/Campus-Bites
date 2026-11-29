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
        setOpaque(false);
        long actor = app.user().id(), version = app.screenVersion();
        imagePath = existing == null ? "" : existing.imagePath();
        JButton back = Theme.link("← Your shop", () -> app.navigate("Sell Food")); back.setFont(Theme.MEDIUM.deriveFont(14.5f));
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false); top.add(back, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);
        Theme.Card card = new Theme.Card(new GridLayout(1, 2, 28, 0), Theme.WHITE);
        card.setBorder(BorderFactory.createEmptyBorder(22, 22, 22, 26));
        JPanel picture = new JPanel(new BorderLayout(10, 15)); picture.setOpaque(false);
        JComboBox<String> category = new JComboBox<>(MarketplaceService.CATEGORIES.toArray(String[]::new));
        JButton save = Theme.primary("Save listing", () -> {});
        picture.add(new FoodArt(imagePath, existing == null ? "Meals" : existing.category(), 380, 350).radius(12));
        JButton photo = Theme.button("+ Add a photo", () -> {});
        photo.setIcon(Icons.of("image", 16)); photo.setIconTextGap(8);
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
                picture.add(new FoodArt(path, (String) category.getSelectedItem(), 380, 350).radius(12)); picture.revalidate(); picture.repaint();
            }, () -> { photo.setEnabled(true); save.setEnabled(true); });
        });
        picture.add(photo, BorderLayout.SOUTH); card.add(picture);
        JPanel form = Theme.column(); form.add(Theme.heading(existing == null ? "What are you selling?" : "Update your listing", 22));
        form.add(Box.createVerticalStrut(4)); feedback.setForeground(Theme.MUTED); feedback.setFont(Theme.BODY.deriveFont(13f));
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
        form.add(Box.createVerticalStrut(18)); form.add(Theme.divider()); form.add(Box.createVerticalStrut(14));
        JLabel pricing = Theme.label("Price and availability"); pricing.setFont(Theme.BOLD.deriveFont(15f)); form.add(pricing);
        AuthPanel.field(form, "Price (₱) *", price); AuthPanel.field(form, "Available stock *", stock); AuthPanel.field(form, "Category *", category);
        form.add(Box.createVerticalStrut(14)); JLabel spots = Theme.label("Pickup spots *"); spots.setFont(Theme.MEDIUM.deriveFont(13.5f)); form.add(spots);
        form.add(Box.createVerticalStrut(8));
        JPanel spotRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); spotRow.setOpaque(false); spotRow.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        List<JCheckBox> pickup = new ArrayList<>();
        for (String location : MarketplaceService.PICKUP_LOCATIONS) {
            JCheckBox box = Theme.chipCheck(location);
            box.setSelected(existing != null && existing.pickupLocations().contains(location)); pickup.add(box); spotRow.add(box);
        }
        spotRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38)); form.add(spotRow);
        save.addActionListener(e -> {
            try {
                stock.commitEdit();
                ProductDraft draft = new ProductDraft(name.getText(), description.getText(), Money.parse(price.getText()),
                        ((Number) stock.getValue()).intValue(), (String) category.getSelectedItem(), imagePath,
                        pickup.stream().filter(AbstractButton::isSelected).map(AbstractButton::getText).toList());
                save.setEnabled(false);
                feedback.setForeground(Theme.BROWN); feedback.setText("Saving your listing…");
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
        JTextArea hints = Theme.prose("No photo? A food icon is shown instead. Zero stock hides the listing from Browse food.");
        hints.setForeground(Theme.MUTED); hints.setFont(Theme.BODY.deriveFont(13f)); form.add(hints);
        JPanel right = new JPanel(new BorderLayout(0, 10)); right.setOpaque(false);
        JPanel actions = new JPanel(new BorderLayout(8, 0)); actions.setOpaque(false);
        actions.add(save); actions.add(Theme.button("Cancel", () -> app.navigate("Sell Food")), BorderLayout.EAST);
        right.add(Theme.scroll(form)); right.add(actions, BorderLayout.SOUTH);
        card.add(right); add(card);
    }
}

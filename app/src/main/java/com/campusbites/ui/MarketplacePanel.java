package com.campusbites.ui;

import com.campusbites.model.Product;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class MarketplacePanel extends JPanel {
    private final AppWindow app;
    private final JTextField search = new JTextField();
    private final JPanel products = new ProductGrid();
    private String category = "All";
    private long request;
    private final Timer debounce;
    private final JLabel results = Theme.label("Loading the menu…");
    private JToggleButton all;
    private final long actor, generation;

    public MarketplacePanel(AppWindow app) {
        super(new BorderLayout(0, 14)); this.app = app;
        actor = app.user().id(); generation = app.sessionGeneration();
        JPanel top = Theme.column();
        search.putClientProperty("JTextField.placeholderText", "Search food or seller");
        search.getAccessibleContext().setAccessibleName("Search food or seller");
        Theme.searchField(search);
        search.setPreferredSize(new Dimension(500, 46));
        JPanel filters = new JPanel(); filters.setOpaque(false);
        filters.setLayout(new BoxLayout(filters, BoxLayout.X_AXIS));
        search.setPreferredSize(new Dimension(510, 46)); search.setMaximumSize(new Dimension(510, 46)); search.setMinimumSize(new Dimension(180, 46));
        filters.add(search); filters.add(Box.createHorizontalStrut(12));
        JPanel categories = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); categories.setOpaque(false);
        categories.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        ButtonGroup group = new ButtonGroup();
        for (String name : new String[]{"All", "Meals", "Snacks", "Drinks", "Desserts"}) {
            JToggleButton button = Theme.chip(name); button.setSelected(name.equals("All"));
            if (name.equals("All")) all = button;
            group.add(button); categories.add(button);
            button.addActionListener(e -> { category = name; refresh(); });
        }
        categories.setMaximumSize(categories.getPreferredSize());
        filters.add(categories); filters.add(Box.createHorizontalGlue());
        filters.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        top.add(filters); top.add(Box.createVerticalStrut(18));
        JPanel info = new JPanel(new BorderLayout()); info.setOpaque(false);
        results.setFont(Theme.BODY.deriveFont(13f)); results.setForeground(Theme.MUTED);
        info.add(results, BorderLayout.WEST);
        JPanel facts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 18, 0)); facts.setOpaque(false);
        facts.add(fact("cash", "Cash on pickup")); facts.add(fact("pin", "Lobby, canteen or library"));
        info.add(facts, BorderLayout.EAST);
        info.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        top.add(info); top.add(Box.createVerticalStrut(4));
        add(top, BorderLayout.NORTH);
        products.setOpaque(false); JScrollPane scroll = Theme.scroll(products); add(scroll);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                int columns = Math.max(2, Math.min(5, scroll.getViewport().getWidth() / 236));
                GridLayout layout = (GridLayout) products.getLayout();
                if (layout.getColumns() != columns) { layout.setColumns(columns); products.revalidate(); }
            }
        });
        debounce = new Timer(220, e -> refresh()); debounce.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { debounce.restart(); }
            public void removeUpdate(DocumentEvent e) { debounce.restart(); }
            public void changedUpdate(DocumentEvent e) { debounce.restart(); }
        }); refresh();
    }
    private static final class ProductGrid extends JPanel implements Scrollable {
        ProductGrid() { super(new GridLayout(0, 4, 16, 16)); }
        public Dimension getPreferredScrollableViewportSize() { return new Dimension(800, 420); }
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(24, visible.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
    private void refresh() {
        long version = ++request; String query = search.getText(), filter = category;
        results.setText("Finding your next bite…");
        Tasks.run(this, () -> app.service().browse(query, filter), found -> {
            if (version == request && app.sessionGeneration() == generation && app.user() != null && app.user().id() == actor) render(found);
        });
    }
    private void clear() { search.setText(""); category = "All"; all.setSelected(true); debounce.stop(); refresh(); }
    private void render(List<Product> found) {
        products.removeAll();
        results.setText(found.size() + (found.size() == 1 ? " listing" : " listings") + " · campus pickup only");
        if (found.isEmpty()) {
            boolean filtered = !search.getText().isBlank() || !category.equals("All");
            products.add(Theme.empty(filtered ? "No bites match just yet" : "The campus kitchen is warming up",
                    filtered ? "Try another food, seller, or category. You can clear the filters and explore the full menu."
                            : "There are no available listings right now. Check again soon, or apply to share your own homemade food.",
                    filtered ? "Clear filters" : "Explore selling", filtered ? this::clear : () -> app.navigate("Sell Food")));
        }
        for (Product product : found) products.add(new ProductCard(product, () -> app.details(product.id())));
        products.revalidate(); products.repaint();
    }
    private static JLabel fact(String icon, String text) {
        JLabel label = Theme.muted(text); label.setIcon(new Icons(icon, 15, Theme.MUTED)); label.setIconTextGap(6);
        return label;
    }

    /** Browse card from the design: tinted food tile with a stock tag, name and price, seller and spot, then Reserve. */
    static final class ProductCard extends Theme.Card {
        ProductCard(Product product, Runnable open) {
            super(new BorderLayout(0, 0), Theme.WHITE);
            hoverable();
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            JButton reserve = Theme.button("Reserve", open);
            reserve.setFont(Theme.BODY.deriveFont(14.5f));
            int stock = product.stock();
            FoodArt art = new FoodArt(product.imagePath(), product.category(), 220, 128)
                    .tag(stock <= 0 ? "Sold out" : stock <= 3 ? "Only " + stock + " left" : stock + " left", stock > 0 && stock <= 3);
            art.setMinimumSize(new Dimension(120, 128));
            add(art, BorderLayout.NORTH);
            JPanel text = new JPanel(new BorderLayout(10, 2)); text.setOpaque(false);
            text.setBorder(BorderFactory.createEmptyBorder(14, 4, 12, 4));
            JLabel name = Theme.label(product.name()); name.setFont(Theme.BOLD.deriveFont(15f));
            JLabel price = Theme.label(Money.whole(product.priceCentavos())); price.setFont(Theme.BOLD.deriveFont(19f));
            String spot = product.pickupLocations().isEmpty() ? "Campus" : shortSpot(product.pickupLocations().get(0));
            JPanel seller = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); seller.setOpaque(false);
            seller.setBorder(BorderFactory.createEmptyBorder(0, -6, 0, 0));
            seller.add(Avatars.of(product.sellerId(), product.sellerName(), 20, true));
            seller.add(Theme.muted(firstAndInitial(product.sellerName()) + "  ·  " + spot));
            JPanel names = new JPanel(new BorderLayout(0, 4)); names.setOpaque(false);
            names.add(name, BorderLayout.NORTH); names.add(seller, BorderLayout.SOUTH);
            text.add(names, BorderLayout.CENTER);
            JPanel priceBox = new JPanel(new BorderLayout()); priceBox.setOpaque(false); priceBox.add(price, BorderLayout.NORTH);
            text.add(priceBox, BorderLayout.EAST);
            add(text, BorderLayout.CENTER);
            reserve.setEnabled(stock > 0);
            add(reserve, BorderLayout.SOUTH);
            java.awt.event.MouseAdapter click = new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { if (SwingUtilities.isLeftMouseButton(e)) open.run(); }
            };
            addMouseListener(click); art.addMouseListener(click); text.addMouseListener(click);
            setPreferredSize(new Dimension(240, 268));
        }
    }

    /** "Main Lobby" → "Lobby", "Canteen Area" → "Canteen", "Library Entrance" → "Library". */
    static String shortSpot(String location) {
        return switch (location) {
            case "Main Lobby" -> "Lobby";
            case "Canteen Area" -> "Canteen";
            case "Library Entrance" -> "Library";
            default -> location;
        };
    }

    /** "Leo Cruz" → "Leo C." as on the design's cards. */
    static String firstAndInitial(String full) {
        if (full == null || full.isBlank()) return "";
        String[] parts = full.strip().split("\\s+");
        return parts.length == 1 ? parts[0] : parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}

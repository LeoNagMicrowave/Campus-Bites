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
        super(new BorderLayout(0, 16)); this.app = app;
        actor = app.user().id(); generation = app.sessionGeneration();
        JPanel top = Theme.column();
        top.add(Theme.heading("Hi, " + app.user().fullName().split(" ")[0] + "!", 30));
        top.add(Theme.heading("What are you craving?", 22)); top.add(Box.createVerticalStrut(14));
        search.putClientProperty("JTextField.placeholderText", "Search food or seller");
        search.getAccessibleContext().setAccessibleName("Search food or seller");
        search.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); search.setPreferredSize(new Dimension(400, 44));
        top.add(search); JPanel categories = Theme.row(); ButtonGroup group = new ButtonGroup();
        for (String name : new String[]{"All", "Meals", "Snacks", "Drinks", "Desserts"}) {
            JToggleButton button = new JToggleButton(name); button.setSelected(name.equals("All"));
            if (name.equals("All")) all = button;
            button.setMargin(new Insets(9, 18, 9, 18)); group.add(button); categories.add(button);
            button.addActionListener(e -> { category = name; refresh(); });
        }
        top.add(categories);
        categories.add(Theme.button("Clear filters", this::clear));
        top.add(Theme.badge("Pick up on campus — pay cash on pickup", Theme.BLUE)); add(top, BorderLayout.NORTH);
        top.add(Box.createVerticalStrut(8)); results.setFont(Theme.SMALL); top.add(results);
        products.setOpaque(false); JScrollPane scroll = Theme.scroll(products); add(scroll);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent event) {
                int columns = Math.max(2, Math.min(4, scroll.getViewport().getWidth() / 280));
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
        ProductGrid() { super(new GridLayout(0, 3, 14, 14)); }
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
        results.setText(found.size() + (found.size() == 1 ? " fresh find" : " fresh finds") + " · Campus pickup only");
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
    static final class ProductCard extends Theme.Card {
        ProductCard(Product product, Runnable open) {
            super();
            add(new FoodArt(product.imagePath(), product.category(), 225, 145), BorderLayout.NORTH);
            JPanel text = Theme.column(); text.add(Theme.heading(product.name(), 18));
            JLabel price = Theme.heading(Money.format(product.priceCentavos()), 22); price.setForeground(Theme.RED); text.add(price);
            text.add(Theme.label("by " + product.sellerName())); text.add(Box.createVerticalStrut(8));
            text.add(Theme.label(product.category() + "  ·  " + product.stock() + " available")); add(text);
            add(Theme.primary("Take a look →", open), BorderLayout.SOUTH);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 380));
            setPreferredSize(new Dimension(250, 380));
        }
    }
}

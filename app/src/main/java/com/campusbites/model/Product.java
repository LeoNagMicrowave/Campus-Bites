package com.campusbites.model;
import java.util.List;
public record Product(long id, long sellerId, String sellerName, String name, String description,
        long priceCentavos, int stock, String category, String imagePath, boolean active,
        List<String> pickupLocations, boolean hidden, String moderationReason) {
    public Product(long id, long sellerId, String sellerName, String name, String description,
            long priceCentavos, int stock, String category, String imagePath, boolean active,
            List<String> pickupLocations) {
        this(id, sellerId, sellerName, name, description, priceCentavos, stock, category, imagePath,
                active, pickupLocations, false, "");
    }
}

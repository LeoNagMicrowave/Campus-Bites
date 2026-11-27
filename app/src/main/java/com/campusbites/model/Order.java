package com.campusbites.model;
public record Order(long id, long buyerId, long sellerId, long productId, String productName,
        String buyerName, String sellerName, String imagePath, int quantity, long unitPriceCentavos,
        long totalPriceCentavos, String pickupLocation, String pickupTime, OrderStatus status, String createdAt) {}

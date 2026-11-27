package com.campusbites.model;
import java.util.List;
public record ProductDraft(String name, String description, long priceCentavos, int stock,
        String category, String imagePath, List<String> pickupLocations) {}

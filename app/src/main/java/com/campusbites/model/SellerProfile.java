package com.campusbites.model;

/** Read-only seller access summary; approval rows themselves live in seller_profiles. */
public record SellerProfile(long userId, String status, String reviewReason, String shopName, String updatedAt) {}

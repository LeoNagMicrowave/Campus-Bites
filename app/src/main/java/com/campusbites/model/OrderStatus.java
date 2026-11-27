package com.campusbites.model;
public enum OrderStatus {
    PENDING, ACCEPTED, PREPARING, READY_FOR_PICKUP, COMPLETED, CANCELLED, REJECTED;
    @Override public String toString() {
        String text = name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}

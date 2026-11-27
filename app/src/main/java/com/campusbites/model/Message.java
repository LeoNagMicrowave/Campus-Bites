package com.campusbites.model;
public record Message(long id, long senderId, long receiverId, Long productId, String senderName, String text, String sentAt) {}

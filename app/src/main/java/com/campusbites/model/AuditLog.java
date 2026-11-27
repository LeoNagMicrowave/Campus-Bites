package com.campusbites.model;

public record AuditLog(long id, long adminId, String adminName, String action, String targetType,
        long targetId, String reason, String createdAt) {}

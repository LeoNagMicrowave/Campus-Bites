package com.campusbites.model;

import java.util.List;

public record SellerApplication(long id, long userId, String studentName, String studentId,
        String email, String shopName, String reason, List<String> categories, boolean rulesAgreed,
        String status, String rejectionReason, String submittedAt, String reviewedAt, Long reviewedBy) {}

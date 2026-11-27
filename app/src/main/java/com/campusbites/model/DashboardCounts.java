package com.campusbites.model;

public record DashboardCounts(int students, int suspendedStudents, int pendingApplications,
        int approvedSellers, int activeProducts, int hiddenProducts, int orders,
        int pendingOrders, int completedOrders) {}

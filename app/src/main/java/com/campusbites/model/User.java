package com.campusbites.model;
public record User(long id, String studentId, String fullName, String email, String role,
        String accountStatus, String suspensionReason, String createdAt) {
    public User(long id, String studentId, String fullName, String email) {
        this(id, studentId, fullName, email, "STUDENT", "ACTIVE", "", "");
    }

    public boolean isAdmin() { return "ADMIN".equals(role); }
    public boolean isSuspended() { return "SUSPENDED".equals(accountStatus); }
}

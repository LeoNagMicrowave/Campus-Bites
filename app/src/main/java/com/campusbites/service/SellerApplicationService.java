package com.campusbites.service;

import com.campusbites.database.Database;
import com.campusbites.dao.AuditLogDAO;
import com.campusbites.dao.SellerApplicationDAO;
import com.campusbites.dao.Sql;
import com.campusbites.model.ApplicationDraft;
import com.campusbites.model.SellerApplication;
import com.campusbites.model.SellerProfile;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Application history is independent of the authoritative approved seller profile. */
final class SellerApplicationService extends ServiceSupport {
    private final SellerApplicationDAO applications = new SellerApplicationDAO();
    private final AuditLogDAO logs = new AuditLogDAO();

    SellerApplicationService(Database database, AccessPolicy access) {
        super(database, access);
    }

    SellerProfile status(long actor) {
        return read(c -> {
            access.student(c, actor);
            return applications.status(c, actor);
        });
    }

    List<SellerApplication> mine(long actor) {
        return read(c -> {
            access.student(c, actor);
            return applications.list(c, actor, "");
        });
    }

    SellerApplication submit(long actor, ApplicationDraft draft) {
        if (draft == null) {
            throw new IllegalArgumentException("Enter your seller application details.");
        }
        String shop = required(draft.shopName(), "Proposed shop name", 80);
        String reason = required(draft.reason(), "Application reason", 2000);
        if (!draft.rulesAgreed()) {
            throw new IllegalArgumentException("Please agree to the marketplace rules before submitting.");
        }
        if (draft.categories() == null || draft.categories().isEmpty()
                || draft.categories().stream().anyMatch(category -> category == null || !MarketplaceService.CATEGORIES.contains(category))) {
            throw new IllegalArgumentException("Choose at least one food category.");
        }
        List<String> categories = List.copyOf(new LinkedHashSet<>(draft.categories()));
        return write(c -> {
            access.student(c, actor);
            SellerProfile status = applications.status(c, actor);
            if ("APPROVED".equals(status.status())) {
                throw new IllegalArgumentException("You are already an approved seller.");
            }
            if ("PENDING".equals(status.status())) {
                throw new IllegalArgumentException("Your application is already pending review.");
            }
            long id = Sql.insert(c, "INSERT INTO seller_applications(user_id,shop_name,reason,rules_agreed) VALUES(?,?,?,1)", actor, shop, reason);
            for (String category : categories) {
                Sql.insert(c, "INSERT INTO seller_application_categories(application_id,category) VALUES(?,?)", id, category);
            }
            return applications.find(c, id);
        });
    }

    List<SellerApplication> list(long actor, String status) {
        String filter = status == null || status.equalsIgnoreCase("All") ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("", "PENDING", "APPROVED", "REJECTED").contains(filter)) {
            throw new IllegalArgumentException("Choose a valid application status.");
        }
        return read(c -> {
            access.admin(c, actor);
            return applications.list(c, null, filter);
        });
    }

    void review(long actor, long id, boolean approve, String reason) {
        String decisionReason = approve ? (reason == null ? "" : reason.trim()) : required(reason, "Rejection reason", 2000);
        if (decisionReason.length() > 2000) {
            throw new IllegalArgumentException("Review reason must be at most 2000 characters.");
        }
        write(c -> {
            access.admin(c, actor);
            SellerApplication application = applications.find(c, id);
            if (application == null || !"PENDING".equals(application.status())) {
                throw new IllegalArgumentException("Only pending applications can be reviewed. Refresh the list.");
            }
            String status = approve ? "APPROVED" : "REJECTED";
            int updated = Sql.update(c, """
                    UPDATE seller_applications SET status=?,rejection_reason=?,reviewed_at=CURRENT_TIMESTAMP,reviewed_by=?
                    WHERE id=? AND status='PENDING'
                    """, status, approve ? "" : decisionReason, actor, id);
            if (updated != 1) {
                throw new IllegalArgumentException("This application has already been reviewed.");
            }
            if (approve) {
                // Approval grants seller access, but deliberately never clears an account suspension.
                Sql.insert(c, """
                        INSERT INTO seller_profiles(user_id,shop_name,approved_by,application_id,source)
                        VALUES(?,?,?,?,'APPLICATION')
                        """, application.userId(), application.shopName(), actor, id);
            }
            logs.append(c, actor, approve ? "APPROVE_SELLER" : "REJECT_SELLER", "SELLER_APPLICATION", id,
                    decisionReason, "PENDING", status);
            return null;
        });
    }
}

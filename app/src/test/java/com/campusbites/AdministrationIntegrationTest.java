package com.campusbites;

import com.campusbites.database.Database;
import com.campusbites.model.*;
import com.campusbites.service.MarketplaceService;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Uses raw facade instances so role and session failures cannot be masked by fixture switching. */
class AdministrationIntegrationTest {
    @TempDir Path directory;
    private MarketplaceFixture fixture;
    private MarketplaceService admin, buyerClient, sellerClient;
    private User buyer, seller;
    private long administrator;

    @BeforeEach void accounts() {
        fixture = new MarketplaceFixture(directory, "campus.test");
        seller = fixture.register("Sam Seller", "12-14-2525", "seller@campus.test", MarketplaceFixture.password());
        buyer = fixture.register("Bea Buyer", "12-14-2526", "buyer@campus.test", MarketplaceFixture.password());
        admin = fixture.administrator(); administrator = admin.currentUser().id();
        sellerClient = fixture.client(seller.id()); buyerClient = fixture.client(buyer.id());
    }

    @Test void registrationIsBuyerOnlyAndAdminSetupIsOneTimeAndDoesNotAuthenticate() {
        assertFalse(buyer.isAdmin()); assertFalse(seller.isAdmin());
        assertEquals("ACTIVE", buyer.accountStatus());
        assertEquals("NOT_APPLIED", buyerClient.sellerStatus(buyer.id()).status());
        assertThrows(RuntimeException.class, () -> buyerClient.saveProduct(buyer.id(), draft(), null));
        assertThrows(RuntimeException.class, () -> buyerClient.productsBySeller(buyer.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.adminUsers(buyer.id(), ""));
        assertThrows(RuntimeException.class, () -> admin.setupAdmin("Another Admin", "ADMIN2", "admin2@campus.test", MarketplaceFixture.password()));
        MarketplaceService fresh = new MarketplaceService(directory.resolve("fresh-admin"), "campus.test");
        assertFalse(fresh.hasAdmin());
        assertThrows(RuntimeException.class, () -> fresh.setupAdmin("Admin", "ADMIN", "admin@campus.test", "short".toCharArray()));
        assertFalse(fresh.hasAdmin());
        User created = fresh.setupAdmin("Admin", "ADMIN", "admin@campus.test", MarketplaceFixture.password());
        assertTrue(created.isAdmin()); assertTrue(fresh.hasAdmin()); assertNull(fresh.currentUser());
        assertThrows(RuntimeException.class, () -> fresh.adminUsers(created.id(), ""));
        assertTrue(fresh.login("ADMIN", MarketplaceFixture.password()).isAdmin());
    }

    @Test void applicationsValidatePersistRejectReapplyApproveAndRejectStaleDecisions() {
        for (ApplicationDraft invalid : List.of(
                new ApplicationDraft("", "Food", List.of("Meals"), true),
                new ApplicationDraft("Kitchen", "", List.of("Meals"), true),
                new ApplicationDraft("Kitchen", "Food", List.of(), true),
                new ApplicationDraft("Kitchen", "Food", List.of("Unknown"), true),
                new ApplicationDraft("Kitchen", "Food", List.of("Meals"), false))) {
            assertThrows(RuntimeException.class, () -> sellerClient.submitApplication(seller.id(), invalid));
        }
        SellerApplication first = sellerClient.submitApplication(seller.id(), application());
        assertEquals("PENDING", first.status()); assertTrue(first.rulesAgreed());
        assertEquals(java.util.Set.of("Meals", "Desserts"), java.util.Set.copyOf(first.categories()));
        assertEquals("PENDING", sellerClient.sellerStatus(seller.id()).status());
        assertThrows(RuntimeException.class, () -> sellerClient.submitApplication(seller.id(), application()));
        assertThrows(RuntimeException.class, () -> buyerClient.reviewApplication(buyer.id(), first.id(), true, ""));
        assertThrows(RuntimeException.class, () -> admin.reviewApplication(administrator, first.id(), false, "   "));
        assertEquals("PENDING", sellerClient.myApplications(seller.id()).get(0).status());
        admin.reviewApplication(administrator, first.id(), false, "Please describe your food safety plan.");
        assertEquals("REJECTED", sellerClient.sellerStatus(seller.id()).status());
        assertEquals("Please describe your food safety plan.", sellerClient.myApplications(seller.id()).get(0).rejectionReason());
        int auditCount = admin.auditLogs(administrator).size();
        assertThrows(RuntimeException.class, () -> admin.reviewApplication(administrator, first.id(), true, "Stale review"));
        assertEquals(auditCount, admin.auditLogs(administrator).size());
        SellerApplication second = sellerClient.submitApplication(seller.id(), application());
        assertNotEquals(first.id(), second.id());
        admin.reviewApplication(administrator, second.id(), true, "Approved");
        assertEquals("APPROVED", sellerClient.sellerStatus(seller.id()).status());
        assertEquals(2, sellerClient.myApplications(seller.id()).size());
        assertThrows(RuntimeException.class, () -> sellerClient.submitApplication(seller.id(), application()));
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        assertEquals(seller.id(), product.sellerId());
        MarketplaceService reopened = new MarketplaceService(directory, "campus.test");
        reopened.login("12-14-2525", MarketplaceFixture.password());
        assertEquals("APPROVED", reopened.sellerStatus(seller.id()).status());
        assertEquals(2, reopened.myApplications(seller.id()).size());
    }

    @Test void actorIdsCannotImpersonateStudentsOrAdministrators() {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        assertThrows(RuntimeException.class, () -> buyerClient.saveProduct(seller.id(), draft(), product.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.removeProduct(seller.id(), product.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.buyerOrders(seller.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.sellerOrders(seller.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.profileCounts(seller.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.updateName(seller.id(), "Forged"));
        assertThrows(RuntimeException.class, () -> buyerClient.sendMessage(seller.id(), buyer.id(), product.id(), "Forged sender"));
        assertThrows(RuntimeException.class, () -> buyerClient.messages(seller.id(), buyer.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.contacts(seller.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.adminUsers(administrator, ""));
        assertThrows(RuntimeException.class, () -> buyerClient.suspendUser(administrator, seller.id(), "Forged admin"));
        assertThrows(RuntimeException.class, () -> admin.placeOrder(buyer.id(), product.id(), 1, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> admin.placeOrder(administrator, product.id(), 1, "Main Lobby"));
        assertThrows(RuntimeException.class, () -> admin.saveProduct(administrator, draft(), null));
        assertThrows(RuntimeException.class, () -> admin.browse("", "All"));
        assertEquals("Sam Seller", sellerClient.currentUser().fullName());
        assertEquals(0, buyerClient.buyerOrders(buyer.id()).size());
        assertEquals(0, buyerClient.messages(buyer.id(), seller.id()).size());
    }

    @Test void logoutAndFailedLoginClearSessionsAndNewInstancesStartAnonymous() {
        MarketplaceService anonymous = new MarketplaceService(directory, "campus.test");
        assertNull(anonymous.currentUser());
        assertThrows(RuntimeException.class, () -> anonymous.browse("", "All"));
        assertThrows(RuntimeException.class, () -> anonymous.updateName(buyer.id(), "Spoof"));
        buyerClient.logout(); assertNull(buyerClient.currentUser());
        assertThrows(RuntimeException.class, () -> buyerClient.buyerOrders(buyer.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.submitApplication(buyer.id(), application()));
        buyerClient.login("12-14-2526", MarketplaceFixture.password());
        assertThrows(RuntimeException.class, () -> buyerClient.login("12-14-2526", "wrong-password".toCharArray()));
        assertNull(buyerClient.currentUser());
        assertThrows(RuntimeException.class, () -> buyerClient.buyerOrders(buyer.id()));
    }

    @Test void administratorPasswordChangesVerifyCurrentSecretAndStudentsAreDenied() {
        char[] replacement = "NewCampusPassword!456".toCharArray();
        assertThrows(RuntimeException.class, () -> buyerClient.changePassword(buyer.id(), MarketplaceFixture.password(), replacement));
        assertThrows(RuntimeException.class, () -> buyerClient.changePassword(administrator, MarketplaceFixture.password(), replacement));
        assertThrows(RuntimeException.class, () -> admin.changePassword(administrator, "wrong-password".toCharArray(), replacement));
        assertThrows(RuntimeException.class, () -> admin.changePassword(buyer.id(), MarketplaceFixture.password(), replacement));
        assertThrows(RuntimeException.class, () -> admin.changePassword(administrator, MarketplaceFixture.password(), "short".toCharArray()));
        admin.changePassword(administrator, MarketplaceFixture.password(), replacement);
        MarketplaceService reopened = new MarketplaceService(directory, "campus.test");
        assertThrows(RuntimeException.class, () -> reopened.login("ADMIN", MarketplaceFixture.password()));
        assertEquals(administrator, reopened.login("ADMIN", replacement).id());
    }

    @Test void suspendedSessionsAreDeniedButReactivationPreservesSellerApprovalAndHiding() {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        admin.hideProduct(administrator, product.id(), "Photo needs review");
        admin.suspendUser(administrator, seller.id(), "Campus policy review");
        assertTrue(sellerClient.currentUser().isSuspended());
        assertEquals("Campus policy review", sellerClient.currentUser().suspensionReason());
        assertThrows(RuntimeException.class, () -> sellerClient.productsBySeller(seller.id()));
        assertThrows(RuntimeException.class, () -> sellerClient.browse("", "All"));
        assertThrows(RuntimeException.class, () -> sellerClient.messages(seller.id(), buyer.id()));
        assertThrows(RuntimeException.class, () -> sellerClient.sendMessage(seller.id(), buyer.id(), null, "Denied"));
        MarketplaceService reopened = new MarketplaceService(directory, "campus.test");
        assertThrows(RuntimeException.class, () -> reopened.login("12-14-2525", MarketplaceFixture.password()));
        buyerClient.sendMessage(buyer.id(), seller.id(), product.id(), "Please contact me when back.");
        assertEquals("Please contact me when back.", buyerClient.messages(buyer.id(), seller.id()).get(0).text());
        User contact = buyerClient.contacts(buyer.id()).get(0);
        assertEquals(seller.id(), contact.id()); assertEquals(seller.fullName(), contact.fullName());
        assertEquals("", contact.email()); assertEquals("", contact.studentId());
        assertEquals("", contact.suspensionReason()); assertEquals("", contact.accountStatus()); assertEquals("", contact.createdAt());
        assertTrue(buyerClient.browse("", "All").isEmpty());
        admin.reactivateUser(administrator, seller.id(), "Review completed");
        assertFalse(sellerClient.currentUser().isSuspended());
        assertEquals("APPROVED", sellerClient.sellerStatus(seller.id()).status());
        assertTrue(sellerClient.product(product.id()).hidden());
        assertEquals(1, sellerClient.messages(seller.id(), buyer.id()).size());
        assertTrue(buyerClient.browse("", "All").isEmpty());
    }

    @Test void approvingSuspendedApplicantDoesNotReactivateTheirAccount() {
        SellerApplication application = sellerClient.submitApplication(seller.id(), application());
        admin.suspendUser(administrator, seller.id(), "Identity review");
        admin.reviewApplication(administrator, application.id(), true, "Food plan approved");
        assertTrue(sellerClient.currentUser().isSuspended());
        assertThrows(RuntimeException.class, () -> sellerClient.saveProduct(seller.id(), draft(), null));
        admin.reactivateUser(administrator, seller.id(), "Identity verified");
        assertEquals("APPROVED", sellerClient.sellerStatus(seller.id()).status());
        assertNotNull(sellerClient.saveProduct(seller.id(), draft(), null));
    }

    @Test void moderationPreservesReservationsAndDoesNotOverrideVisibilityRules() {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        Order cancelled = buyerClient.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        admin.hideProduct(administrator, product.id(), "Check label");
        assertEquals(3, adminProduct(product.id()).stock());
        assertTrue(buyerClient.browse("", "All").isEmpty());
        assertThrows(RuntimeException.class, () -> buyerClient.product(product.id()));
        assertThrows(RuntimeException.class, () -> buyerClient.placeOrder(buyer.id(), product.id(), 1, "Main Lobby"));
        admin.suspendUser(administrator, seller.id(), "Check account");
        assertThrows(RuntimeException.class, () -> sellerClient.transition(seller.id(), cancelled.id(), OrderStatus.ACCEPTED, "12:30"));
        buyerClient.transition(buyer.id(), cancelled.id(), OrderStatus.CANCELLED, null);
        assertEquals(5, adminProduct(product.id()).stock());
        assertThrows(RuntimeException.class, () -> buyerClient.transition(buyer.id(), cancelled.id(), OrderStatus.CANCELLED, null));
        admin.restoreProduct(administrator, product.id(), "Listing checked");
        assertTrue(buyerClient.browse("", "All").isEmpty(), "Suspended sellers remain excluded after restoring a listing");
        admin.reactivateUser(administrator, seller.id(), "Account checked");
        Order completed = buyerClient.placeOrder(buyer.id(), product.id(), 1, "Main Lobby");
        admin.hideProduct(administrator, product.id(), "Another review");
        for (OrderStatus next : List.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED))
            sellerClient.transition(seller.id(), completed.id(), next, "12:30");
        assertEquals(OrderStatus.COMPLETED, sellerClient.sellerOrders(seller.id()).get(0).status());
        assertEquals(4, adminProduct(product.id()).stock());
        sellerClient.removeProduct(seller.id(), product.id());
        admin.restoreProduct(administrator, product.id(), "Reviewed");
        assertFalse(adminProduct(product.id()).active());
        assertTrue(buyerClient.browse("", "All").isEmpty());
        MarketplaceService reopened = new MarketplaceService(directory, "campus.test");
        reopened.login("12-14-2526", MarketplaceFixture.password());
        assertEquals(2, reopened.buyerOrders(buyer.id()).size());
        reopened.login("ADMIN", MarketplaceFixture.password());
        assertEquals(4, reopened.adminProducts(administrator, "").stream().filter(row -> row.id() == product.id()).findFirst().orElseThrow().stock());
        Product empty = sellerClient.saveProduct(seller.id(), new ProductDraft("Sold out", "No remaining portions", 1000, 0, "Meals", "", List.of("Main Lobby")), null);
        admin.hideProduct(administrator, empty.id(), "Review");
        admin.restoreProduct(administrator, empty.id(), "Reviewed");
        assertTrue(buyerClient.browse("", "All").isEmpty(), "Restoring a listing cannot replenish stock or undo removal");
    }

    @Test void suspendedBuyersCannotCancelUntilReactivatedAndAdminCannotChangeOrderStatus() {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        Order order = buyerClient.placeOrder(buyer.id(), product.id(), 2, "Main Lobby");
        admin.suspendUser(administrator, buyer.id(), "Account check");
        assertThrows(RuntimeException.class, () -> buyerClient.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null));
        assertThrows(RuntimeException.class, () -> admin.transition(seller.id(), order.id(), OrderStatus.COMPLETED, null));
        assertThrows(RuntimeException.class, () -> admin.transition(administrator, order.id(), OrderStatus.CANCELLED, null));
        assertEquals(3, sellerClient.product(product.id()).stock());
        assertEquals(OrderStatus.PENDING, admin.adminOrders(administrator).get(0).status());
        admin.reactivateUser(administrator, buyer.id(), "Account verified");
        buyerClient.transition(buyer.id(), order.id(), OrderStatus.CANCELLED, null);
        assertEquals(5, sellerClient.product(product.id()).stock());
    }

    @Test void allSixAdministrativeMutationsRollbackIfAuditInsertFails() throws Exception {
        fixture.approve(seller.id());
        Product visible = sellerClient.saveProduct(seller.id(), draft(), null);
        Product hidden = sellerClient.saveProduct(seller.id(), draft(), null);
        admin.hideProduct(administrator, hidden.id(), "Hidden before trigger");
        admin.suspendUser(administrator, buyer.id(), "Suspended before trigger");
        User applicant = fixture.register("Applicant", "12-14-2528", "applicant@campus.test", MarketplaceFixture.password());
        MarketplaceService applicantClient = fixture.client(applicant.id());
        SellerApplication pending = applicantClient.submitApplication(applicant.id(), application());
        int initialLogs = admin.auditLogs(administrator).size();
        try (Connection connection = new Database(directory).connect(); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER fail_audit BEFORE INSERT ON admin_logs BEGIN SELECT RAISE(ABORT,'intentional test audit failure'); END");
        }
        assertThrows(RuntimeException.class, () -> admin.reviewApplication(administrator, pending.id(), true, "Approve"));
        assertThrows(RuntimeException.class, () -> admin.reviewApplication(administrator, pending.id(), false, "Reject"));
        assertThrows(RuntimeException.class, () -> admin.suspendUser(administrator, seller.id(), "Suspend"));
        assertThrows(RuntimeException.class, () -> admin.reactivateUser(administrator, buyer.id(), "Reactivate"));
        assertThrows(RuntimeException.class, () -> admin.hideProduct(administrator, visible.id(), "Hide"));
        assertThrows(RuntimeException.class, () -> admin.restoreProduct(administrator, hidden.id(), "Restore"));
        assertFalse(sellerClient.currentUser().isSuspended());
        assertTrue(buyerClient.currentUser().isSuspended());
        assertFalse(sellerClient.product(visible.id()).hidden());
        assertTrue(sellerClient.product(hidden.id()).hidden());
        assertEquals("PENDING", applicantClient.sellerStatus(applicant.id()).status());
        assertEquals("PENDING", applicantClient.myApplications(applicant.id()).get(0).status());
        assertEquals(initialLogs, admin.auditLogs(administrator).size());
    }

    @Test void requiredReasonsAndSelfAdminProtectionLeaveDataUnchanged() {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        int logs = admin.auditLogs(administrator).size();
        assertThrows(RuntimeException.class, () -> admin.hideProduct(administrator, product.id(), "  "));
        assertThrows(RuntimeException.class, () -> admin.suspendUser(administrator, buyer.id(), "  "));
        assertThrows(RuntimeException.class, () -> admin.suspendUser(administrator, administrator, "Self lockout"));
        assertFalse(buyerClient.currentUser().isSuspended());
        assertFalse(sellerClient.product(product.id()).hidden());
        assertEquals(logs, admin.auditLogs(administrator).size());
    }

    @Test void simultaneousApplicationsKeepOnlyOnePendingSubmission() throws Exception {
        MarketplaceService otherSession = new MarketplaceService(directory, "campus.test");
        otherSession.login("12-14-2525", MarketplaceFixture.password());
        assertEquals(1, race(
                () -> { sellerClient.submitApplication(seller.id(), application()); return true; },
                () -> { otherSession.submitApplication(seller.id(), application()); return true; }));
        assertEquals(1, sellerClient.myApplications(seller.id()).size());
        assertEquals("PENDING", sellerClient.sellerStatus(seller.id()).status());
    }

    @Test void competingReviewersCommitOnlyOneDecisionAndOneLog() throws Exception {
        SellerApplication pending = sellerClient.submitApplication(seller.id(), application());
        MarketplaceService otherAdminSession = fixture.administrator();
        int logs = admin.auditLogs(administrator).size();
        assertEquals(1, race(
                () -> { admin.reviewApplication(administrator, pending.id(), true, "Approved"); return true; },
                () -> { otherAdminSession.reviewApplication(administrator, pending.id(), false, "Please revise"); return true; }));
        assertEquals(logs + 1, admin.auditLogs(administrator).size());
        String status = sellerClient.myApplications(seller.id()).get(0).status();
        assertTrue(List.of("APPROVED", "REJECTED").contains(status));
        assertEquals(status, sellerClient.sellerStatus(seller.id()).status());
    }

    @Test void simultaneousAdministratorSetupCreatesExactlyOneAdmin() throws Exception {
        Path freshDirectory = directory.resolve("concurrent-setup");
        MarketplaceService first = new MarketplaceService(freshDirectory, "campus.test");
        MarketplaceService second = new MarketplaceService(freshDirectory, "campus.test");
        assertEquals(1, race(
                () -> { first.setupAdmin("Administrator One", "FIRST", "first@campus.test", MarketplaceFixture.password()); return true; },
                () -> { second.setupAdmin("Administrator Two", "SECOND", "second@campus.test", MarketplaceFixture.password()); return true; }));
        try (var connection = new Database(freshDirectory).connect(); var query = connection.createStatement();
             var result = query.executeQuery("SELECT count(*) FROM users WHERE role='ADMIN'")) {
            assertTrue(result.next()); assertEquals(1, result.getInt(1));
        }
    }

    @Test void dashboardCountsTrackEffectiveAvailabilityAndPersistAcrossRestart() {
        fixture.approve(seller.id());
        Product available = sellerClient.saveProduct(seller.id(), draft(), null);
        sellerClient.saveProduct(seller.id(), new ProductDraft("Out of stock", "Empty", 1000, 0, "Meals", "", List.of("Main Lobby")), null);
        Product removed = sellerClient.saveProduct(seller.id(), draft(), null);
        sellerClient.removeProduct(seller.id(), removed.id());
        Product hidden = sellerClient.saveProduct(seller.id(), draft(), null);
        admin.hideProduct(administrator, hidden.id(), "Check listing");
        DashboardCounts counts = admin.dashboardCounts(administrator);
        assertEquals(2, counts.students()); assertEquals(1, counts.approvedSellers());
        assertEquals(1, counts.activeProducts()); assertEquals(1, counts.hiddenProducts());
        admin.suspendUser(administrator, seller.id(), "Check seller");
        assertEquals(0, admin.dashboardCounts(administrator).activeProducts());
        assertEquals(1, admin.dashboardCounts(administrator).approvedSellers());
        assertEquals(1, admin.dashboardCounts(administrator).suspendedStudents());
        admin.reactivateUser(administrator, seller.id(), "Seller checked");
        Order pending = buyerClient.placeOrder(buyer.id(), available.id(), 5, "Main Lobby");
        assertEquals(0, admin.dashboardCounts(administrator).activeProducts());
        assertEquals(1, admin.dashboardCounts(administrator).pendingOrders());
        buyerClient.transition(buyer.id(), pending.id(), OrderStatus.CANCELLED, null);
        assertEquals(1, admin.dashboardCounts(administrator).activeProducts());
        Order completed = buyerClient.placeOrder(buyer.id(), available.id(), 1, "Main Lobby");
        for (OrderStatus next : List.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP, OrderStatus.COMPLETED))
            sellerClient.transition(seller.id(), completed.id(), next, "12:30");
        counts = admin.dashboardCounts(administrator);
        assertEquals(2, counts.orders()); assertEquals(0, counts.pendingOrders()); assertEquals(1, counts.completedOrders());
        MarketplaceService reopened = new MarketplaceService(directory, "campus.test");
        reopened.login("ADMIN", MarketplaceFixture.password());
        assertEquals(counts, reopened.dashboardCounts(administrator));
    }

    @Test void databaseEnforcesSingleActiveAdministratorAndRequiredModerationReasons() throws Exception {
        fixture.approve(seller.id());
        Product product = sellerClient.saveProduct(seller.id(), draft(), null);
        SellerApplication pending = buyerClient.submitApplication(buyer.id(), application());
        try (var connection = new Database(directory).connect(); var statement = connection.createStatement()) {
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE users SET role='ADMIN' WHERE id=" + buyer.id()));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("INSERT INTO users(student_id,full_name,email,password_hash,role) VALUES('SECOND-ADMIN','Second administrator','second@campus.test','unused-test-hash','ADMIN')"));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE users SET account_status='SUSPENDED',suspension_reason='Attempted admin lockout' WHERE id=" + administrator));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE users SET account_status='SUSPENDED',suspension_reason=' ' WHERE id=" + buyer.id()));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE products SET is_hidden=1,moderation_reason=' ' WHERE id=" + product.id()));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE seller_applications SET status='REJECTED',rejection_reason=' ' WHERE id=" + pending.id()));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE seller_applications SET shop_name=' ' WHERE id=" + pending.id()));
            assertThrows(java.sql.SQLException.class, () -> statement.executeUpdate("UPDATE seller_applications SET reason=' ' WHERE id=" + pending.id()));
        }
        assertFalse(admin.currentUser().isSuspended()); assertFalse(buyerClient.currentUser().isAdmin());
        assertFalse(buyerClient.currentUser().isSuspended()); assertFalse(sellerClient.product(product.id()).hidden());
        assertEquals("PENDING", buyerClient.myApplications(buyer.id()).get(0).status());
    }

    private int race(Callable<Boolean> first, Callable<Boolean> second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        try {
            java.util.function.Function<Callable<Boolean>, Callable<Boolean>> waiting = action -> () -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                try { return action.call(); } catch (RuntimeException expectedConflict) { return false; }
            };
            var firstResult = pool.submit(waiting.apply(first));
            var secondResult = pool.submit(waiting.apply(second));
            assertTrue(ready.await(10, TimeUnit.SECONDS)); start.countDown();
            return (firstResult.get(20, TimeUnit.SECONDS) ? 1 : 0) + (secondResult.get(20, TimeUnit.SECONDS) ? 1 : 0);
        } finally {
            start.countDown(); pool.shutdownNow(); assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private ApplicationDraft application() { return new ApplicationDraft("Sam's Kitchen", "Fresh homemade food and clear pickup times", List.of("Meals", "Desserts"), true); }
    private Product adminProduct(long id) { return admin.adminProducts(administrator, "").stream().filter(row -> row.id() == id).findFirst().orElseThrow(); }
    private ProductDraft draft() { return new ProductDraft("Adobo Rice Bowl", "Homemade", 6500, 5, "Meals", "", List.of("Main Lobby")); }
}

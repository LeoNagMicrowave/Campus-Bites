package com.campusbites.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionContextTest {
    @Test void delayedAuthenticationCannotSignInAfterLogout() {
        SessionContext context = new SessionContext();
        long delayedAttempt = context.beginAuthentication();
        context.clear();
        assertThrows(AccessDeniedException.class, () -> context.authenticate(1, delayedAttempt));
        assertNull(context.userId());
    }

    @Test void anEarlierAuthenticationCannotReplaceTheMoreRecentAccount() {
        SessionContext context = new SessionContext();
        long earlier = context.beginAuthentication();
        long latest = context.beginAuthentication();
        context.authenticate(2, latest);
        assertThrows(AccessDeniedException.class, () -> context.authenticate(1, earlier));
        assertEquals(Long.valueOf(2), context.userId());
    }
}

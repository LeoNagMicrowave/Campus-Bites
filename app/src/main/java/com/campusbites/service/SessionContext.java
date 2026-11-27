package com.campusbites.service;

/** An instance belongs to one application window; callers cannot supply their own principal. */
final class SessionContext {
    private Long userId;
    private long generation;

    synchronized long beginAuthentication() {
        userId = null;
        return ++generation;
    }

    synchronized void authenticate(long id, long attempt) {
        if (generation != attempt) {
            throw new AccessDeniedException("SESSION_EXPIRED", "This sign-in request is no longer current. Please log in again.");
        }
        userId = id;
    }

    synchronized Long userId() {
        return userId;
    }

    synchronized void clear() {
        userId = null;
        ++generation;
    }
}

package com.padelhub.service;

import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Role;

/**
 * The role checks every service uses, kept in one place so all "not allowed" messages look the same.
 * Package-private because only the services need it.
 */
final class RoleCheck {

    private RoleCheck() {
    }

    /** Throws 403 unless the user has one of the allowed roles. */
    static void requireRole(AppUser user, String action, Role... allowedRoles) {
        for (Role allowed : allowedRoles) {
            if (user.hasRole(allowed)) {
                return;
            }
        }
        throw notAllowed(user, action);
    }

    /** Throws 403 unless the user is a receptionist, manager or admin. */
    static void requireStaff(AppUser user, String action) {
        if (!user.getRole().isStaff()) {
            throw notAllowed(user, action);
        }
    }

    private static UnauthorizedActionException notAllowed(AppUser user, String action) {
        return new UnauthorizedActionException("Role " + user.getRole() + " is not allowed to " + action);
    }
}

package com.padelhub.model;

/**
 * What a user is allowed to do in the club. Checked inside the services.
 */
public enum Role {
    MEMBER,
    COACH,
    RECEPTIONIST,
    MANAGER,
    ADMIN;

    /**
     * Staff work for the club and only need a login.
     * Members and coaches also have a club profile (a row in member or coach).
     */
    public boolean isStaff() {
        return this == RECEPTIONIST || this == MANAGER || this == ADMIN;
    }
}

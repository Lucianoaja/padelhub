package com.padelhub.dto;

import com.padelhub.model.AppUser;
import com.padelhub.model.Role;

/**
 * What the API shows about a login. The password is never included.
 */
public record UserResponse(Long id, String username, String fullName, String email, Role role, boolean active) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(),
                user.getRole(), user.isActive());
    }
}

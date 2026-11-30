package com.padelhub.service;

import com.padelhub.dto.CreateUserRequest;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.InvalidRoleException;
import com.padelhub.exception.LoginFailedException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.exception.UnknownUserException;
import com.padelhub.exception.UserNotFoundException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Role;
import com.padelhub.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Logins: finds who is acting, and lets the ADMIN manage staff users and roles.
 */
@Service
public class AppUserService {

    private final AppUserRepository userRepository;

    public AppUserService(AppUserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Finds the user named in the X-Username header. Unknown or deactivated users get 401,
     * so a deactivated account cannot do anything any more.
     */
    public AppUser getActiveUser(String username) {
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UnknownUserException(username));
        if (!user.isActive()) {
            throw new UnknownUserException(username);
        }
        return user;
    }

    /**
     * The sign-in screen of the web UI. A wrong password, an unknown username and a deactivated account
     * all get the same 401, so the answer does not tell anyone which usernames exist.
     * After signing in, the UI sends the username in the X-Username header (real tokens are the Security phase).
     */
    public AppUser login(String username, String password) {
        AppUser user = userRepository.findByUsername(username).orElseThrow(LoginFailedException::new);
        if (!user.isActive() || !user.getPassword().equals(password)) {
            throw new LoginFailedException();
        }
        return user;
    }

    public List<AppUser> getAllUsers(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "see all users", Role.ADMIN);
        return userRepository.findAll();
    }

    /**
     * Admins create staff logins here. Members and coaches also need a club profile,
     * so they are created through their own endpoints (POST /api/members, POST /api/coaches).
     */
    @Transactional
    public AppUser createStaffUser(CreateUserRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "create users", Role.ADMIN);
        if (!request.role().isStaff()) {
            throw new InvalidRoleException("Only RECEPTIONIST, MANAGER or ADMIN users can be created here. "
                    + "Members are registered at /api/members and coaches at /api/coaches");
        }
        checkUsernameIsFree(request.username());

        AppUser user = new AppUser(request.username(), request.password(), request.fullName(),
                request.email(), request.role());
        return userRepository.save(user);
    }

    @Transactional
    public AppUser changeRole(Long userId, Role newRole, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "change roles", Role.ADMIN);
        AppUser user = getUser(userId);
        refuseChangesToYourself(user, currentUser);
        // A member or coach has a profile row; making them staff (or the other way round) would break it
        if (!user.getRole().isStaff() || !newRole.isStaff()) {
            throw new InvalidRoleException("Roles can only change between RECEPTIONIST, MANAGER and ADMIN");
        }

        user.setRole(newRole);
        return userRepository.save(user);
    }

    @Transactional
    public AppUser setActive(Long userId, boolean active, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "activate or deactivate users", Role.ADMIN);
        AppUser user = getUser(userId);
        refuseChangesToYourself(user, currentUser);

        user.setActive(active);
        return userRepository.save(user);
    }

    /** Also used by MemberService, so the "username already taken" rule lives in one place. */
    public void checkUsernameIsFree(String username) {
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateValueException("Username '" + username + "' is already taken");
        }
    }

    private AppUser getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User " + userId + " not found"));
    }

    // Stops an admin from locking themselves out by demoting or deactivating their own account
    private void refuseChangesToYourself(AppUser target, AppUser currentUser) {
        if (target.isSameUserAs(currentUser)) {
            throw new UnauthorizedActionException("Admins cannot change the role or status of their own account");
        }
    }
}

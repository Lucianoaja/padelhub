package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.CreateUserRequest;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.InvalidRoleException;
import com.padelhub.exception.LoginFailedException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.exception.UnknownUserException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Role;
import com.padelhub.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppUserServiceTest {

    @Mock
    private AppUserRepository userRepository;

    @InjectMocks
    private AppUserService userService;

    private final AppUser admin = TestData.user("admin", Role.ADMIN);

    // ---------- who is acting ----------

    @Test
    void getActiveUser_deactivatedAccount_throwsUnknownUser() {
        AppUser blocked = TestData.user("oldreception", Role.RECEPTIONIST);
        blocked.setActive(false);
        when(userRepository.findByUsername("oldreception")).thenReturn(Optional.of(blocked));

        assertThrows(UnknownUserException.class, () -> userService.getActiveUser("oldreception"));
    }

    // ---------- sign-in for the web UI ----------

    @Test
    void login_rightPassword_returnsTheUserWithTheirRole() {
        AppUser manager = TestData.user("manager", Role.MANAGER);
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(manager));

        AppUser signedIn = userService.login("manager", "secret123");

        assertThat(signedIn).isSameAs(manager);
        assertThat(signedIn.getRole()).isEqualTo(Role.MANAGER);
    }

    @Test
    void login_wrongPasswordOrUnknownUser_throwsTheSameLoginFailed() {
        when(userRepository.findByUsername("manager")).thenReturn(Optional.of(TestData.user("manager", Role.MANAGER)));
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        LoginFailedException wrongPassword = assertThrows(LoginFailedException.class,
                () -> userService.login("manager", "wrong-password"));
        LoginFailedException unknownUser = assertThrows(LoginFailedException.class,
                () -> userService.login("nobody", "secret123"));

        // Same message for both, so the sign-in screen never reveals which usernames exist
        assertThat(wrongPassword.getMessage()).isEqualTo(unknownUser.getMessage()).isEqualTo("Wrong username or password");
    }

    // ---------- staff logins ----------

    @Test
    void createStaffUser_asAdmin_savesTheNewManager() {
        CreateUserRequest request = new CreateUserRequest("manager2", "secret123", "New Manager",
                "manager2@padelhub.test", Role.MANAGER);
        when(userRepository.save(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AppUser created = userService.createStaffUser(request, admin);

        assertThat(created.getUsername()).isEqualTo("manager2");
        assertThat(created.getRole()).isEqualTo(Role.MANAGER);
        assertThat(created.isActive()).isTrue();
    }

    @Test
    void createStaffUser_withMemberRole_throwsInvalidRoleAndSavesNothing() {
        CreateUserRequest request = new CreateUserRequest("sneaky", "secret123", "Sneaky Member",
                "sneaky@padelhub.test", Role.MEMBER);

        assertThrows(InvalidRoleException.class, () -> userService.createStaffUser(request, admin));

        verify(userRepository, never()).save(any());
    }

    @Test
    void createStaffUser_usernameAlreadyTaken_throwsDuplicateValue() {
        CreateUserRequest request = new CreateUserRequest("reception", "secret123", "Second Reception",
                "r2@padelhub.test", Role.RECEPTIONIST);
        when(userRepository.existsByUsername("reception")).thenReturn(true);

        assertThrows(DuplicateValueException.class, () -> userService.createStaffUser(request, admin));

        verify(userRepository, never()).save(any());
    }

    // ---------- roles and status ----------

    @Test
    void changeRole_receptionistToManager_isSaved() {
        AppUser reception = TestData.user("reception", Role.RECEPTIONIST);
        when(userRepository.findById(2L)).thenReturn(Optional.of(reception));
        when(userRepository.save(reception)).thenReturn(reception);

        AppUser changed = userService.changeRole(2L, Role.MANAGER, admin);

        assertThat(changed.getRole()).isEqualTo(Role.MANAGER);
    }

    @Test
    void changeRole_memberToStaff_throwsInvalidRole() {
        when(userRepository.findById(5L)).thenReturn(Optional.of(TestData.user("member1", Role.MEMBER)));

        assertThrows(InvalidRoleException.class, () -> userService.changeRole(5L, Role.ADMIN, admin));

        verify(userRepository, never()).save(any());
    }

    @Test
    void setActive_adminDeactivatingThemselves_throwsUnauthorized() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(TestData.user("admin", Role.ADMIN)));

        assertThrows(UnauthorizedActionException.class, () -> userService.setActive(1L, false, admin));

        verify(userRepository, never()).save(any());
    }

    @Test
    void getAllUsers_asManager_throwsUnauthorized() {
        AppUser manager = TestData.user("manager", Role.MANAGER);

        assertThrows(UnauthorizedActionException.class, () -> userService.getAllUsers(manager));
    }
}

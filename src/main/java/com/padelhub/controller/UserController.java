package com.padelhub.controller;

import com.padelhub.dto.ActiveChangeRequest;
import com.padelhub.dto.CreateUserRequest;
import com.padelhub.dto.RoleChangeRequest;
import com.padelhub.dto.UserResponse;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Logins and roles. Only for the ADMIN (X-Username: admin).")
public class UserController {

    private final AppUserService userService;

    public UserController(AppUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all logins (ADMIN)")
    public List<UserResponse> getAll(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return userService.getAllUsers(currentUser).stream().map(UserResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a RECEPTIONIST, MANAGER or ADMIN login (ADMIN)")
    public UserResponse create(@RequestHeader("X-Username") String username,
                               @Valid @RequestBody CreateUserRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return UserResponse.from(userService.createStaffUser(request, currentUser));
    }

    @PatchMapping("/{id}/role")
    @Operation(summary = "Change a staff user's role (ADMIN)")
    public UserResponse changeRole(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                   @Valid @RequestBody RoleChangeRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return UserResponse.from(userService.changeRole(id, request.role(), currentUser));
    }

    @PatchMapping("/{id}/active")
    @Operation(summary = "Activate or deactivate a login (ADMIN)")
    public UserResponse setActive(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                  @Valid @RequestBody ActiveChangeRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return UserResponse.from(userService.setActive(id, request.active(), currentUser));
    }
}

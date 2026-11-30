package com.padelhub.controller;

import com.padelhub.dto.CreateMemberRequest;
import com.padelhub.dto.MemberCardResponse;
import com.padelhub.dto.MemberResponse;
import com.padelhub.dto.UpdateMemberRequest;
import com.padelhub.model.AppUser;
import com.padelhub.service.AppUserService;
import com.padelhub.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Every request says who is acting with the X-Username header (e.g. reception, member1).
 * The controller finds that user, calls one service method and turns the result into a DTO.
 */
@RestController
@RequestMapping("/api/members")
@Tag(name = "Members", description = "Club members. Send the acting user in the X-Username header.")
public class MemberController {

    private final MemberService memberService;
    private final AppUserService userService;

    public MemberController(MemberService memberService, AppUserService userService) {
        this.memberService = memberService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all members (RECEPTIONIST, MANAGER, ADMIN)")
    public List<MemberResponse> getAll(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return memberService.getAllMembers(currentUser).stream().map(MemberResponse::from).toList();
    }

    @GetMapping("/me")
    @Operation(summary = "My own member profile (MEMBER)")
    public MemberResponse getMe(@RequestHeader("X-Username") String username) {
        AppUser currentUser = userService.getActiveUser(username);
        return MemberResponse.from(memberService.getMyProfile(currentUser));
    }

    @GetMapping("/by-code/{memberCode}")
    @Operation(summary = "Find a player by the code on their member card, e.g. MEM-0002, to add them to a booking "
            + "(MEMBER, RECEPTIONIST). Shows only the code and the name")
    public MemberCardResponse findByCode(@RequestHeader("X-Username") String username,
                                         @PathVariable String memberCode) {
        AppUser currentUser = userService.getActiveUser(username);
        return MemberCardResponse.from(memberService.findPlayerByCode(memberCode, currentUser));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One member (staff, or the member themselves)")
    public MemberResponse getOne(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        return MemberResponse.from(memberService.getMember(id, currentUser));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new member; the member code is generated (RECEPTIONIST)")
    public MemberResponse register(@RequestHeader("X-Username") String username,
                                   @Valid @RequestBody CreateMemberRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return MemberResponse.from(memberService.registerMember(request, currentUser));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update contact details and plan (RECEPTIONIST)")
    public MemberResponse update(@RequestHeader("X-Username") String username, @PathVariable Long id,
                                 @Valid @RequestBody UpdateMemberRequest request) {
        AppUser currentUser = userService.getActiveUser(username);
        return MemberResponse.from(memberService.updateMember(id, request, currentUser));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a member; their history is kept (RECEPTIONIST)")
    public void deactivate(@RequestHeader("X-Username") String username, @PathVariable Long id) {
        AppUser currentUser = userService.getActiveUser(username);
        memberService.deactivateMember(id, currentUser);
    }
}

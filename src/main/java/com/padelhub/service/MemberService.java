package com.padelhub.service;

import com.padelhub.dto.CreateMemberRequest;
import com.padelhub.dto.UpdateMemberRequest;
import com.padelhub.exception.InvalidBookingException;
import com.padelhub.exception.MemberNotFoundException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.Role;
import com.padelhub.repository.MemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/**
 * Club members. The RECEPTIONIST registers, updates and deactivates them.
 * Staff can see every member; a MEMBER can only see their own profile.
 */
@Service
public class MemberService {

    private static final String CODE_PREFIX = "MEM-";

    private final MemberRepository memberRepository;
    private final MembershipPlanService planService;
    private final AppUserService userService;

    public MemberService(MemberRepository memberRepository, MembershipPlanService planService,
                         AppUserService userService) {
        this.memberRepository = memberRepository;
        this.planService = planService;
        this.userService = userService;
    }

    /** Creates the MEMBER login and the club profile with the next member code, in one transaction. */
    @Transactional
    public Member registerMember(CreateMemberRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "register members", Role.RECEPTIONIST);
        userService.checkUsernameIsFree(request.username());
        MembershipPlan plan = planService.getPlan(request.planId());

        AppUser login = new AppUser(request.username(), request.password(), request.fullName(),
                request.email(), Role.MEMBER);
        Member member = new Member(generateNextMemberCode(), login, request.phone(), LocalDate.now(), plan);
        return memberRepository.save(member);
    }

    /**
     * Codes are given in order, so the newest member has the highest number.
     * The next code is that number + 1, padded to 4 digits: MEM-0006 becomes MEM-0007.
     */
    public String generateNextMemberCode() {
        int nextNumber = 1;
        Optional<Member> newest = memberRepository.findTopByOrderByIdDesc();
        if (newest.isPresent()) {
            String digits = newest.get().getMemberCode().substring(CODE_PREFIX.length());
            nextNumber = Integer.parseInt(digits) + 1;
        }
        return CODE_PREFIX + String.format("%04d", nextNumber);
    }

    public List<Member> getAllMembers(AppUser currentUser) {
        RoleCheck.requireStaff(currentUser, "see the member list");
        return memberRepository.findAll();
    }

    public Member getMember(Long id, AppUser currentUser) {
        Member member = findMember(id);
        if (!member.getUser().isSameUserAs(currentUser)) {
            RoleCheck.requireStaff(currentUser, "see other members");
        }
        return member;
    }

    public Member getMyProfile(AppUser currentUser) {
        return memberRepository.findByUserUsername(currentUser.getUsername())
                .orElseThrow(() -> new MemberNotFoundException("User '" + currentUser.getUsername()
                        + "' has no member profile"));
    }

    @Transactional
    public Member updateMember(Long id, UpdateMemberRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "update members", Role.RECEPTIONIST);
        Member member = findMember(id);
        MembershipPlan plan = planService.getPlan(request.planId());

        member.getUser().setFullName(request.fullName());
        member.getUser().setEmail(request.email());
        member.setPhone(request.phone());
        member.setPlan(plan);
        return memberRepository.save(member);
    }

    /** Members are never deleted because their invoices and reservations must stay. We only block the login. */
    @Transactional
    public void deactivateMember(Long id, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "deactivate members", Role.RECEPTIONIST);
        Member member = findMember(id);
        member.getUser().setActive(false);
        memberRepository.save(member);
    }

    /**
     * The players of a court booking or lesson, in the order given. Each one must exist, be active
     * and appear only once. No role check here: the booking and lesson services make their own.
     */
    public List<Member> findPlayers(List<Long> memberIds) {
        // A Set keeps each id only once, so a smaller Set means some id was sent twice
        if (new HashSet<>(memberIds).size() < memberIds.size()) {
            throw new InvalidBookingException("Each player can only appear once");
        }
        List<Member> players = new ArrayList<>();
        for (Long memberId : memberIds) {
            players.add(findActivePlayer(memberId));
        }
        return players;
    }

    /** A member who is going to play. A deactivated member cannot be added to anything new. */
    public Member findActivePlayer(Long memberId) {
        return requireActive(findMember(memberId));
    }

    /**
     * A member adds a friend to a booking with the code on the friend's member card, e.g. "MEM-0002".
     * Members can't list other members, so this is how they find a friend's id. Lower case and spaces are fine.
     */
    public Member findPlayerByCode(String memberCode, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "look up players", Role.MEMBER, Role.RECEPTIONIST);
        String code = memberCode.trim().toUpperCase();
        Member member = memberRepository.findByMemberCode(code)
                .orElseThrow(() -> new MemberNotFoundException("There is no member with code '" + code + "'"));
        return requireActive(member);
    }

    private Member requireActive(Member member) {
        if (!member.getUser().isActive()) {
            throw new InvalidBookingException("Member " + member.getMemberCode() + " is deactivated and cannot play");
        }
        return member;
    }

    private Member findMember(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new MemberNotFoundException("Member " + id + " not found"));
    }
}

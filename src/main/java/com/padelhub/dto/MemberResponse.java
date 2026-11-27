package com.padelhub.dto;

import com.padelhub.model.Member;

import java.time.LocalDate;

/**
 * What the API shows about a member. The password is never included.
 */
public record MemberResponse(Long id, String memberCode, String username, String fullName, String email,
                             String phone, LocalDate joinDate, Long planId, String planName, boolean active) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getMemberCode(), member.getUser().getUsername(),
                member.getUser().getFullName(), member.getUser().getEmail(), member.getPhone(),
                member.getJoinDate(), member.getPlan().getId(), member.getPlan().getName(),
                member.getUser().isActive());
    }
}

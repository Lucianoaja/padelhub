package com.padelhub.dto;

import com.padelhub.model.Member;

/**
 * What is printed on a member card: the code and the name. A member uses it to add a friend to a booking,
 * so it shows nothing private (no email, phone or plan).
 */
public record MemberCardResponse(Long memberId, String memberCode, String fullName) {

    public static MemberCardResponse from(Member member) {
        return new MemberCardResponse(member.getId(), member.getMemberCode(), member.getUser().getFullName());
    }
}

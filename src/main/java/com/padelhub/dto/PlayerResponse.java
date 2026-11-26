package com.padelhub.dto;

import com.padelhub.model.PlayerShare;

import java.math.BigDecimal;

/**
 * One player of a reservation and their part of the price.
 */
public record PlayerResponse(Long memberId, String memberCode, String fullName, BigDecimal shareAmount,
                             BigDecimal amountPaid) {

    public static PlayerResponse from(PlayerShare share) {
        return new PlayerResponse(share.getMember().getId(), share.getMember().getMemberCode(),
                share.getMember().getUser().getFullName(), share.getShareAmount(), share.getAmountPaid());
    }
}

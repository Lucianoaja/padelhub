package com.padelhub.repository;

import com.padelhub.model.PlayerShare;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlayerShareRepository extends JpaRepository<PlayerShare, Long> {

    /** All the reservations a member plays in, through their shares. */
    List<PlayerShare> findByMemberId(Long memberId);
}

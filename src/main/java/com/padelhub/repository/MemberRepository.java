package com.padelhub.repository;

import com.padelhub.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByMemberCode(String memberCode);

    Optional<Member> findByUserUsername(String username);

    /** The most recently registered member, used to work out the next member code. */
    Optional<Member> findTopByOrderByIdDesc();

    boolean existsByPlanId(Long planId);
}

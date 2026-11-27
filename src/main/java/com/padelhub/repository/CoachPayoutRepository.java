package com.padelhub.repository;

import com.padelhub.model.Coach;
import com.padelhub.model.CoachPayout;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface CoachPayoutRepository extends JpaRepository<CoachPayout, Long> {

    List<CoachPayout> findByCoachIdOrderByPeriodStart(Long coachId);

    /**
     * How many earlier payouts of this coach share at least one day with [start, end].
     * Two periods overlap when each one starts before (or on the day) the other one ends.
     */
    @Query("""
            select count(p) from CoachPayout p
            where p.coach = :coach and p.periodStart <= :end and p.periodEnd >= :start""")
    long countOverlappingPayouts(@Param("coach") Coach coach, @Param("start") LocalDate start,
                                 @Param("end") LocalDate end);
}

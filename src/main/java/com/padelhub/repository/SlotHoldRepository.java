package com.padelhub.repository;

import com.padelhub.model.Court;
import com.padelhub.model.SlotHold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SlotHoldRepository extends JpaRepository<SlotHold, Long> {

    Optional<SlotHold> findByCourtAndStartTime(Court court, LocalDateTime startTime);

    List<SlotHold> findByCourtAndStartTimeBetween(Court court, LocalDateTime from, LocalDateTime to);

    /**
     * Deletes every hold that has run out. A bulk delete runs straight away in the database,
     * so a new hold for the same slot can be inserted right after it in the same transaction.
     */
    @Modifying
    @Query("delete from SlotHold h where h.expiresAt <= :now")
    int deleteExpiredHolds(@Param("now") LocalDateTime now);
}

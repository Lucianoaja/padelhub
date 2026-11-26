package com.padelhub.repository;

import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.GroupClinic;
import com.padelhub.model.Lesson;
import com.padelhub.model.Member;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Returns CourtBooking, PrivateLesson or GroupClinic objects depending on the res_type column.
 */
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    /** Everything on one court in a time range (cancelled ones too), used for the conflict check and the timetable. */
    List<Reservation> findByCourtAndStartTimeBetweenOrderByStartTime(Court court, LocalDateTime from,
                                                                     LocalDateTime to);

    /** Every reservation of every court in a time range, e.g. one day for the reception desk. */
    List<Reservation> findByStartTimeBetweenOrderByStartTime(LocalDateTime from, LocalDateTime to);

    /** Reservations in this status that start in a time range, e.g. the confirmed ones of the next 24 hours. */
    List<Reservation> findByStatusAndStartTimeBetweenOrderByStartTime(ReservationStatus status, LocalDateTime from,
                                                                      LocalDateTime to);

    /** Reservations a member plays in ("players.member" goes through the PlayerShare list). */
    List<Reservation> findByPlayersMemberOrderByStartTime(Member member);

    /**
     * The lessons a coach teaches in a time range, cancelled ones too, for the coach conflict check.
     * Every row is a Lesson; the list type is Reservation so it works with the same overlap check as courts.
     */
    @Query("""
            select l from Lesson l
            where l.coach = :coach and l.startTime between :from and :to
            order by l.startTime""")
    List<Reservation> findLessonsOfCoachBetween(@Param("coach") Coach coach, @Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to);

    /**
     * Every lesson of a coach that starts in a time range, whatever its status, for a coach payout.
     * PayoutService then decides which of them count (only COMPLETED and fully paid ones).
     */
    @Query("""
            select l from Lesson l
            where l.coach = :coach and l.startTime between :from and :to
            order by l.startTime""")
    List<Lesson> findLessonsForPayout(@Param("coach") Coach coach, @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    /** Every lesson taught by the coach with this login, for a coach's "my reservations". */
    @Query("select l from Lesson l where l.coach.user = :user order by l.startTime")
    List<Reservation> findLessonsTaughtBy(@Param("user") AppUser user);

    /** Confirmed group clinics starting after the given time, full ones too (the service leaves those out). */
    @Query("""
            select c from GroupClinic c
            where c.status = com.padelhub.model.ReservationStatus.CONFIRMED and c.startTime > :now
            order by c.startTime""")
    List<GroupClinic> findUpcomingClinics(@Param("now") LocalDateTime now);

    /**
     * How many court bookings a user made themselves in [from, to), not counting cancelled ones.
     * Used for the monthly quota of the member's plan. Only CourtBooking rows are counted, not lessons.
     */
    @Query("""
            select count(b) from CourtBooking b
            where b.createdBy = :user
              and b.status <> com.padelhub.model.ReservationStatus.CANCELLED
              and b.startTime >= :from and b.startTime < :to""")
    long countActiveCourtBookingsMadeBy(@Param("user") AppUser user, @Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to);
}

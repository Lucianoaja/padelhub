package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.exception.CoachUnavailableException;
import com.padelhub.exception.CourtUnavailableException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.PrivateLesson;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private SlotHoldService slotHoldService;
    @Mock
    private CourtService courtService;

    @InjectMocks
    private AvailabilityService availabilityService;

    private final Court court = TestData.indoorCourt();
    private final AppUser member1 = TestData.user("member1", Role.MEMBER);
    private final LocalDate tomorrow = LocalDate.now().plusDays(1);
    private final LocalDateTime tomorrowEvening = tomorrow.atTime(18, 30);

    /** The reservations the repository returns for this court on any day. */
    private void courtHasReservations(Reservation... reservations) {
        when(reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(eq(court), any(), any()))
                .thenReturn(List.of(reservations));
    }

    // ---------- slots and opening hours ----------

    // ---------- court conflict ----------

    @Test
    void checkCourtIsFree_activeReservationOnTheSameSlot_throwsCourtUnavailable() {
        courtHasReservations(new CourtBooking(court, tomorrowEvening, member1));

        CourtUnavailableException error = assertThrows(CourtUnavailableException.class,
                () -> availabilityService.checkCourtIsFree(court, tomorrowEvening, null));

        assertThat(error.getMessage()).contains("already has a court booking").contains("from 18:30 to 20:00");
    }

    // ---------- coach conflict ----------

    /** The lessons the repository returns for this coach on any day. */
    private void coachHasLessons(Coach coach, Reservation... lessons) {
        when(reservationRepository.findLessonsOfCoachBetween(eq(coach), any(), any())).thenReturn(List.of(lessons));
    }

    @Test
    void checkCoachIsFree_coachTeachingOnAnotherCourtAtTheSameTime_throwsCoachUnavailable() {
        Coach coach1 = TestData.coach("coach1");
        Reservation otherLesson = new PrivateLesson(TestData.outdoorCourt(), tomorrowEvening, member1, coach1);
        coachHasLessons(coach1, otherLesson);

        CoachUnavailableException error = assertThrows(CoachUnavailableException.class,
                () -> availabilityService.checkCoachIsFree(coach1, tomorrowEvening, null));

        assertThat(error.getMessage()).isEqualTo("Coach Test coach1 already has a private lesson on "
                + tomorrow + " from 18:30 to 20:00");
    }

    // ---------- lock first, check second ----------

    // ---------- timetable of a day ----------
}

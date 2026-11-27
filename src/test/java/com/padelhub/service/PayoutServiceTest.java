package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.PayoutRequest;
import com.padelhub.exception.InvalidRuleException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.Coach;
import com.padelhub.model.CoachPayout;
import com.padelhub.model.CommissionType;
import com.padelhub.model.Lesson;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.PrivateLesson;
import com.padelhub.model.ReservationStatus;
import com.padelhub.model.Role;
import com.padelhub.repository.CoachPayoutRepository;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayoutServiceTest {

    @Mock
    private CoachPayoutRepository payoutRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private CoachService coachService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private PayoutService payoutService;

    private final AppUser manager = TestData.user("manager", Role.MANAGER);
    private final Coach coach1 = TestData.coach("coach1");
    private final LocalDate start = LocalDate.now().minusDays(30);
    private final LocalDate end = LocalDate.now();

    // ---------- helpers ----------

    /** A 45.00 private lesson of coach1 three days ago, in this state, where member1 has paid this much. */
    private Lesson lesson(ReservationStatus status, String paid) {
        Lesson lesson = new PrivateLesson(TestData.indoorCourt(), TestData.slot(-3, 9, 30), manager, coach1);
        lesson.setTotalPrice(new BigDecimal("45.00"));
        PlayerShare share = new PlayerShare(TestData.member("member1"), new BigDecimal("45.00"));
        share.setAmountPaid(new BigDecimal(paid));
        lesson.addPlayer(share);
        lesson.setStatus(status);
        return lesson;
    }

    private Lesson completedAndPaid() {
        return lesson(ReservationStatus.COMPLETED, "45.00");
    }

    private PayoutRequest request(CommissionType type, String rate) {
        return new PayoutRequest(1L, start, end, type, new BigDecimal(rate));
    }

    /** Coach 1 exists and these are their lessons in the period. */
    private void givenLessonsOfCoach1(Lesson... lessons) {
        when(coachService.getCoach(1L)).thenReturn(coach1);
        when(reservationRepository.findLessonsForPayout(eq(coach1), any(), any())).thenReturn(List.of(lessons));
    }

    private void saveReturnsThePayout() {
        when(payoutRepository.save(any(CoachPayout.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ---------- creating a payout ----------

    @Test
    void createPayout_percentage_isThatPartOfEveryCompletedAndPaidLesson() {
        givenLessonsOfCoach1(completedAndPaid(), completedAndPaid());
        saveReturnsThePayout();

        CoachPayout payout = payoutService.createPayout(request(CommissionType.PERCENTAGE, "60"), manager);

        // 60% of 45.00, twice
        assertThat(payout.getAmount()).isEqualByComparingTo("54.00");
        assertThat(payout.getRuleUsed()).isEqualTo("60% of lesson revenue");
        assertThat(payout.getCoach()).isSameAs(coach1);
        assertThat(payout.getPeriodStart()).isEqualTo(start);
        assertThat(payout.getPeriodEnd()).isEqualTo(end);
        assertThat(payout.getCreatedAt()).isNotNull();
        verify(auditService).record(manager, AuditAction.PAYOUT_CREATED, null, null,
                "54.00 to Test coach1 for " + start + " to " + end + " (60% of lesson revenue)");
    }

    @Test
    void createPayout_hourlyFee_paysEveryEligibleLessonForItsNinetyMinutes() {
        givenLessonsOfCoach1(completedAndPaid(), completedAndPaid());
        saveReturnsThePayout();

        CoachPayout payout = payoutService.createPayout(request(CommissionType.HOURLY_FEE, "20.00"), manager);

        // 20.00 x 1.5 hours, twice
        assertThat(payout.getAmount()).isEqualByComparingTo("60.00");
        assertThat(payout.getRuleUsed()).isEqualTo("20.00 per hour taught");
    }

    @Test
    void createPayout_leavesOutLessonsThatWereNotCompleted() {
        givenLessonsOfCoach1(completedAndPaid(), lesson(ReservationStatus.CONFIRMED, "45.00"),
                lesson(ReservationStatus.NO_SHOW, "45.00"), lesson(ReservationStatus.CANCELLED, "45.00"));
        saveReturnsThePayout();

        CoachPayout payout = payoutService.createPayout(request(CommissionType.PERCENTAGE, "60"), manager);

        assertThat(payout.getAmount()).isEqualByComparingTo("27.00");
    }

    // ---------- invalid rules and periods ----------

    @Test
    void createPayout_percentageAboveOneHundred_throwsInvalidRuleBeforeLookingAtLessons() {
        PayoutRequest request = request(CommissionType.PERCENTAGE, "120");

        assertThrows(InvalidRuleException.class, () -> payoutService.createPayout(request, manager));

        verifyNoInteractions(reservationRepository, payoutRepository);
    }

    // ---------- roles ----------

    @Test
    void createPayout_asCoach_throwsUnauthorized() {
        PayoutRequest request = request(CommissionType.PERCENTAGE, "100");

        assertThrows(UnauthorizedActionException.class, () -> payoutService.createPayout(request, coach1.getUser()));

        verifyNoInteractions(payoutRepository);
    }
}

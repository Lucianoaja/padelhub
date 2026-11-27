package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.LessonRequest;
import com.padelhub.dto.SlotRequest;
import com.padelhub.exception.CoachUnavailableException;
import com.padelhub.exception.LessonFullException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.GroupClinic;
import com.padelhub.model.Lesson;
import com.padelhub.model.LessonType;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.PrivateLesson;
import com.padelhub.model.Role;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LessonServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private CoachService coachService;
    @Mock
    private CourtService courtService;
    @Mock
    private AvailabilityService availabilityService;
    @Mock
    private InvoiceService invoiceService;
    // The real price split, so the shares in these tests are real amounts
    @Spy
    private PricingService pricingService = TestData.pricingService();

    @InjectMocks
    private LessonService lessonService;

    // TestData coaches earn 30.00 an hour: a private lesson costs 45.00 and a clinic place 24.00
    private final Coach coach1 = TestData.coach("coach1");
    private final Court court = TestData.indoorCourt();
    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);
    private final Member member1 = TestData.member("member1", "MEM-0001");
    private final Member member2 = TestData.member("member2", "MEM-0002");
    private final Member member3 = TestData.member("member3", "MEM-0003");
    private final LocalDateTime tomorrowMorning = TestData.slot(1, 9, 30);

    // ---------- helpers ----------

    /** A lesson request for court 1 and coach 1; member ids 1, 2, 3... are the players. */
    private LessonRequest request(LessonType type, Long... memberIds) {
        return new LessonRequest(type, 1L, tomorrowMorning, 1L, List.of(memberIds));
    }

    private void givenCoachCourtAndPlayers(Member... players) {
        when(coachService.findActiveCoach(1L)).thenReturn(coach1);
        when(courtService.getCourt(1L)).thenReturn(court);
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= players.length; i++) {
            ids.add((long) i);
        }
        when(memberService.findPlayers(ids)).thenReturn(List.of(players));
    }

    /** coach1's clinic tomorrow morning with these players, each paying one place. */
    private GroupClinic clinicWith(Member... players) {
        GroupClinic clinic = new GroupClinic(court, tomorrowMorning, receptionist, coach1);
        for (Member player : players) {
            clinic.addPlayer(new PlayerShare(player, clinic.getPlacePrice()));
        }
        clinic.setTotalPrice(clinic.calculatePrice(players.length));
        return clinic;
    }

    // ---------- creating lessons ----------

    @Test
    void createLesson_privateLessonWithFreeCoach_savesItAndChargesTheStudent() {
        givenCoachCourtAndPlayers(member1);
        when(reservationRepository.save(any(Lesson.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Lesson lesson = lessonService.createLesson(request(LessonType.PRIVATE_LESSON, 1L), receptionist);

        // A private lesson costs the coach's 30.00 an hour x 1.5 = 45.00, all paid by the only student
        assertThat(lesson).isInstanceOf(PrivateLesson.class);
        assertThat(lesson.getCoach()).isSameAs(coach1);
        assertThat(lesson.getTotalPrice()).isEqualByComparingTo("45.00");
        assertThat(lesson.getPlayers()).extracting(PlayerShare::getShareAmount)
                .containsExactly(new BigDecimal("45.00"));
        verify(availabilityService).checkCoachIsFree(coach1, tomorrowMorning, null);
        verify(invoiceService).chargePlayers(lesson);
    }

    @Test
    void createLesson_coachAlreadyTeaching_throwsCoachUnavailableAndSavesNothing() {
        givenCoachCourtAndPlayers(member1);
        doThrow(new CoachUnavailableException("Coach Test coach1 already has a private lesson"))
                .when(availabilityService).checkCoachIsFree(coach1, tomorrowMorning, null);
        LessonRequest request = request(LessonType.PRIVATE_LESSON, 1L);

        assertThrows(CoachUnavailableException.class, () -> lessonService.createLesson(request, receptionist));

        verify(reservationRepository, never()).save(any());
        verify(invoiceService, never()).chargePlayers(any());
    }

    // ---------- joining a group clinic ----------

    @Test
    void joinClinic_freePlace_addsTheMemberAndChargesTheirPlace() {
        GroupClinic clinic = clinicWith(member2);
        when(reservationRepository.findById(4L)).thenReturn(Optional.of(clinic));
        when(memberService.findActivePlayer(1L)).thenReturn(member1);
        when(reservationRepository.save(clinic)).thenReturn(clinic);

        GroupClinic saved = lessonService.joinClinic(4L, 1L, member1.getUser());

        // Every clinic place costs 30.00 x 0.80 = 24.00, so two players make 48.00
        assertThat(saved.getPlayers()).hasSize(2);
        assertThat(saved.getTotalPrice()).isEqualByComparingTo("48.00");
        verify(invoiceService).chargePlayer(clinic, member1, new BigDecimal("24.00"));
    }

    @Test
    void joinClinic_fullClinic_throwsLessonFull() {
        Member member4 = TestData.member("member4", "MEM-0004");
        Member member5 = TestData.member("member5", "MEM-0005");
        GroupClinic fullClinic = clinicWith(member2, member3, member4, member5);
        when(reservationRepository.findById(4L)).thenReturn(Optional.of(fullClinic));
        when(memberService.findActivePlayer(1L)).thenReturn(member1);

        LessonFullException error = assertThrows(LessonFullException.class,
                () -> lessonService.joinClinic(4L, 1L, member1.getUser()));

        assertThat(error.getMessage()).isEqualTo("Group clinic 4 is full: all 4 places are taken");
    }

    // ---------- moving a lesson ----------

    @Test
    void rescheduleLesson_anotherCoachsLesson_throwsUnauthorizedAndMovesNothing() {
        PrivateLesson coach1Lesson = new PrivateLesson(court, tomorrowMorning, receptionist, coach1);
        when(reservationRepository.findById(6L)).thenReturn(Optional.of(coach1Lesson));
        AppUser coach2 = TestData.user("coach2", Role.COACH);
        SlotRequest laterSlot = new SlotRequest(1L, TestData.slot(1, 11, 0));

        UnauthorizedActionException error = assertThrows(UnauthorizedActionException.class,
                () -> lessonService.rescheduleLesson(6L, laterSlot, coach2));

        assertThat(error.getMessage()).isEqualTo("Coaches can only manage their own lessons");
        assertThat(coach1Lesson.getStartTime()).isEqualTo(tomorrowMorning);
        verify(reservationRepository, never()).save(any());
    }

    // ---------- open clinics ----------
}

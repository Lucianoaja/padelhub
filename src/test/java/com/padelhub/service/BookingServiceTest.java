package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.BookingRequest;
import com.padelhub.dto.PriceQuoteResponse;
import com.padelhub.exception.BookingWindowException;
import com.padelhub.exception.CourtUnavailableException;
import com.padelhub.exception.QuotaExceededException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Court;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.IndoorCourt;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.ReservationStatus;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private CourtService courtService;
    @Mock
    private AvailabilityService availabilityService;
    @Mock
    private InvoiceService invoiceService;
    // A spy is the real object: prices and shares in these tests come from the real pricing rules and split
    @Spy
    private PricingService pricingService = TestData.pricingService();

    @InjectMocks
    private BookingService bookingService;

    // 24.00 per slot, 30.00 from 18:00. Members use the Standard plan: 8 bookings a month, up to 7 days ahead,
    // 5% discount
    private final Court court = TestData.indoorCourt();
    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);
    private final Member member1 = TestData.member("member1", "MEM-0001");
    private final Member member2 = TestData.member("member2", "MEM-0002");
    private final Member member3 = TestData.member("member3", "MEM-0003");
    private final LocalDateTime tomorrowEvening = TestData.slot(1, 18, 30);

    // ---------- helpers ----------

    /** Court 1 exists, and the request's member ids 1, 2, 3... belong to these members in this order. */
    private void givenCourtAndPlayers(Court theCourt, Member... players) {
        when(courtService.getCourt(1L)).thenReturn(theCourt);
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= players.length; i++) {
            ids.add((long) i);
        }
        when(memberService.findPlayers(ids)).thenReturn(List.of(players));
    }

    /** The member is acting and has already made this many bookings in the month of the slot. */
    private void givenMemberIsActing(Member member, long bookingsThisMonth) {
        when(memberService.getMyProfile(member.getUser())).thenReturn(member);
        when(reservationRepository.countActiveCourtBookingsMadeBy(eq(member.getUser()), any(), any()))
                .thenReturn(bookingsThisMonth);
    }

    private void saveReturnsTheBooking() {
        when(reservationRepository.save(any(CourtBooking.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private BookingRequest request(LocalDateTime start, Long... memberIds) {
        return new BookingRequest(1L, start, List.of(memberIds));
    }

    // ---------- booking: normal cases ----------

    @Test
    void bookCourt_memberWithTwoFriends_savesConfirmedBookingWithSplitPrice() {
        Court tenEuroCourt = new IndoorCourt("Indoor 9", new BigDecimal("10.00"));
        givenCourtAndPlayers(tenEuroCourt, member1, member2, member3);
        givenMemberIsActing(member1, 0);
        saveReturnsTheBooking();

        CourtBooking booking = bookingService.bookCourt(request(tomorrowEvening, 1L, 2L, 3L), member1.getUser());

        assertThat(booking.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(booking.getCourt()).isSameAs(tenEuroCourt);
        assertThat(booking.getEndTime()).isEqualTo(tomorrowEvening.plusMinutes(90));
        assertThat(booking.getCreatedBy()).isSameAs(member1.getUser());
        // 10.00 + 25% peak = 12.50, minus 5% (0.63) = 11.87; split 3.95 each and the 2 cents left go to member1
        assertThat(booking.getTotalPrice()).isEqualByComparingTo("11.87");
        assertThat(booking.getPlayers()).extracting(PlayerShare::getShareAmount)
                .containsExactly(new BigDecimal("3.97"), new BigDecimal("3.95"), new BigDecimal("3.95"));
        assertThat(booking.getPlayers().get(0).getMember()).isSameAs(member1);
    }

    // ---------- booking: price ----------

    @Test
    void quotePrice_eveningSlot_showsEveryStepAndMatchesWhatBookingCharges() {
        when(courtService.getCourt(1L)).thenReturn(court);
        when(memberService.getMyProfile(member1.getUser())).thenReturn(member1);

        PriceQuoteResponse quote = bookingService.quotePrice(1L, tomorrowEvening, member1.getUser());

        // 24.00 court price -> 30.00 with the +25% peak rule -> 28.50 after the Standard plan's 5%
        assertThat(quote.courtPrice()).isEqualByComparingTo("24.00");
        assertThat(quote.timePrice()).isEqualByComparingTo("30.00");
        assertThat(quote.planName()).isEqualTo("Standard");
        assertThat(quote.totalPrice()).isEqualByComparingTo("28.50");
        verify(reservationRepository, never()).save(any());
    }

    // ---------- booking: roles and players ----------

    // ---------- booking: slot, court conflict and holds ----------

    @Test
    void bookCourt_courtAlreadyTaken_throwsCourtUnavailableAndSavesNothing() {
        givenCourtAndPlayers(court, member1);
        when(availabilityService.lockFreeSlot(court, tomorrowEvening, receptionist, null))
                .thenThrow(new CourtUnavailableException("Court 'Indoor 1' already has a court booking"));

        assertThrows(CourtUnavailableException.class,
                () -> bookingService.bookCourt(request(tomorrowEvening, 1L), receptionist));

        verify(reservationRepository, never()).save(any());
        verify(invoiceService, never()).chargePlayers(any());
    }

    // ---------- plan rules: booking window and monthly quota ----------

    @Test
    void bookCourt_furtherAheadThanThePlanAllows_throwsBookingWindow() {
        givenCourtAndPlayers(court, member1);
        when(memberService.getMyProfile(member1.getUser())).thenReturn(member1);
        LocalDateTime inEightDays = TestData.slot(8, 9, 30);

        BookingWindowException error = assertThrows(BookingWindowException.class,
                () -> bookingService.bookCourt(request(inEightDays, 1L), member1.getUser()));

        assertThat(error.getMessage()).contains("lets you book up to 7 days ahead");
        verify(availabilityService, never()).lockFreeSlot(any(), any(), any(), any());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void bookCourt_monthlyQuotaUsedUp_throwsQuotaExceeded() {
        givenCourtAndPlayers(court, member1);
        givenMemberIsActing(member1, 8);

        QuotaExceededException error = assertThrows(QuotaExceededException.class,
                () -> bookingService.bookCourt(request(tomorrowEvening, 1L), member1.getUser()));

        assertThat(error.getMessage()).contains("already made 8 of the 8 bookings");
        verify(reservationRepository, never()).save(any());
    }

    // ---------- holding a slot ----------

    // ---------- rescheduling ----------
}

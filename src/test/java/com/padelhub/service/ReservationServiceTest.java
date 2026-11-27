package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.repository.ReservationRepository;
import com.padelhub.rule.CancellationPolicy;
import com.padelhub.rule.StandardCancellationPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private InvoiceService invoiceService;
    // The real policy, so the fees in these tests are the real ones
    @Spy
    private CancellationPolicy cancellationPolicy = new StandardCancellationPolicy();

    @InjectMocks
    private ReservationService reservationService;

    private final LocalDateTime tomorrowEvening = TestData.slot(1, 18, 30);
    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);
    private final Member member1 = TestData.member("member1", "MEM-0001");
    private final Member member2 = TestData.member("member2", "MEM-0002");
    // ---------- one reservation: who can see it ----------

    // ---------- lists ----------

    // ---------- attendance ----------

    // ---------- cancelling ----------

    /** A court booking that member1 made for member1 and member2, who owe 7.50 each. */
    private Reservation bookingMadeByMember1(LocalDateTime start) {
        Reservation booking = new CourtBooking(TestData.indoorCourt(), start, member1.getUser());
        booking.setTotalPrice(new BigDecimal("15.00"));
        booking.addPlayer(new PlayerShare(member1, new BigDecimal("7.50")));
        booking.addPlayer(new PlayerShare(member2, new BigDecimal("7.50")));
        return booking;
    }

    @Test
    void cancelReservation_lessThan24HoursBefore_everyPlayerPaysHalfTheirShare() {
        Reservation booking = bookingMadeByMember1(LocalDateTime.now().plusHours(3));
        when(reservationRepository.findById(1L)).thenReturn(Optional.of(booking));

        reservationService.cancelReservation(1L, member1.getUser());

        BigDecimal halfOf750 = new BigDecimal("3.75");
        verify(invoiceService).replaceChargeWithFee(booking, booking.getPlayers().get(0), halfOf750,
                member1.getUser());
        verify(invoiceService).replaceChargeWithFee(booking, booking.getPlayers().get(1), halfOf750,
                member1.getUser());
    }

    @Test
    void cancelReservation_memberCannotCancelABookingSomeoneElseMade() {
        Reservation bookedByReception = new CourtBooking(TestData.indoorCourt(), TestData.slot(2, 18, 30),
                receptionist);
        bookedByReception.addPlayer(new PlayerShare(member1, new BigDecimal("24.00")));
        when(reservationRepository.findById(1L)).thenReturn(Optional.of(bookedByReception));

        UnauthorizedActionException error = assertThrows(UnauthorizedActionException.class,
                () -> reservationService.cancelReservation(1L, member1.getUser()));

        assertThat(error.getMessage()).startsWith("Members can only cancel the court bookings they made");
    }
}

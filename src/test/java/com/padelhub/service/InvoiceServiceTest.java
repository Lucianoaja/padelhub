package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.AccountResponse;
import com.padelhub.dto.PaymentRequest;
import com.padelhub.exception.InvalidPaymentException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.Invoice;
import com.padelhub.model.InvoiceType;
import com.padelhub.model.Member;
import com.padelhub.model.Payment;
import com.padelhub.model.PaymentMethod;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private MemberService memberService;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private InvoiceService invoiceService;

    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);
    private final Member member1 = TestData.member("member1", "MEM-0001");
    private final Member member2 = TestData.member("member2", "MEM-0002");
    private final LocalDateTime now = LocalDateTime.now();

    // ---------- helpers ----------

    /** A booking tomorrow evening where member1 and member2 each owe 7.50. */
    private Reservation bookingForTwo() {
        Reservation booking = new CourtBooking(TestData.indoorCourt(), TestData.slot(1, 18, 30), member1.getUser());
        booking.setTotalPrice(new BigDecimal("15.00"));
        booking.addPlayer(new PlayerShare(member1, new BigDecimal("7.50")));
        booking.addPlayer(new PlayerShare(member2, new BigDecimal("7.50")));
        return booking;
    }

    private Invoice invoice(Member member, Reservation reservation, InvoiceType type, String amount) {
        return new Invoice(member, reservation, type, new BigDecimal(amount), now);
    }

    private void paid(Invoice invoice, String amount) {
        invoice.addPayment(new Payment(new BigDecimal(amount), PaymentMethod.CASH, now, receptionist));
    }

    private void saveReturnsTheInvoice() {
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private PaymentRequest card(String amount) {
        return new PaymentRequest(new BigDecimal(amount), PaymentMethod.CARD);
    }

    // ---------- charges ----------

    // ---------- cancellation fees and refunds ----------

    // ---------- payments ----------

    @Test
    void recordPayment_partOfACharge_isAddedToTheInvoiceAndToThePlayersShare() {
        Reservation booking = bookingForTwo();
        Invoice charge = invoice(member1, booking, InvoiceType.CHARGE, "7.50");
        when(invoiceRepository.findById(10L)).thenReturn(Optional.of(charge));
        saveReturnsTheInvoice();

        Invoice result = invoiceService.recordPayment(10L, card("5.00"), receptionist);

        assertThat(result.getTotalPaid()).isEqualByComparingTo("5.00");
        assertThat(result.getOutstanding()).isEqualByComparingTo("2.50");
        Payment payment = result.getPayments().get(0);
        assertThat(payment.getMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(payment.getRecordedBy()).isSameAs(receptionist);
        assertThat(booking.getShareOf(member1).getAmountPaid()).isEqualByComparingTo("5.00");
        assertThat(booking.getShareOf(member2).getAmountPaid()).isEqualByComparingTo("0.00");
    }

    @Test
    void recordPayment_moreThanIsStillOwed_throwsInvalidPaymentAndRecordsNothing() {
        Reservation booking = bookingForTwo();
        Invoice charge = invoice(member1, booking, InvoiceType.CHARGE, "7.50");
        paid(charge, "5.00");
        when(invoiceRepository.findById(10L)).thenReturn(Optional.of(charge));
        PaymentRequest tooMuch = card("2.51");

        InvalidPaymentException error = assertThrows(InvalidPaymentException.class,
                () -> invoiceService.recordPayment(10L, tooMuch, receptionist));

        assertThat(error.getMessage()).startsWith("A payment of 2.51 is more than the 2.50 still owed on invoice");
        assertThat(charge.getPayments()).hasSize(1);
        verify(invoiceRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    // ---------- balance ----------

    @Test
    void getMyAccount_outstandingBalanceIsTotalInvoicedMinusTotalPaid() {
        Reservation booking = bookingForTwo();
        Invoice paidCharge = invoice(member1, booking, InvoiceType.CHARGE, "7.50");
        paid(paidCharge, "7.50");
        Invoice lessonCharge = invoice(member1, booking, InvoiceType.CHARGE, "45.00");
        paid(lessonCharge, "20.00");
        Invoice unpaidFee = invoice(member1, booking, InvoiceType.CANCELLATION_FEE, "14.25");
        when(memberService.getMyProfile(member1.getUser())).thenReturn(member1);
        when(invoiceRepository.findByMemberIdOrderByIssuedAtAscIdAsc(member1.getId()))
                .thenReturn(List.of(paidCharge, lessonCharge, unpaidFee));

        AccountResponse account = invoiceService.getMyAccount(member1.getUser());

        assertThat(account.memberCode()).isEqualTo("MEM-0001");
        assertThat(account.totalInvoiced()).isEqualByComparingTo("66.75");
        assertThat(account.totalPaid()).isEqualByComparingTo("27.50");
        assertThat(account.outstandingBalance()).isEqualByComparingTo("39.25");
        assertThat(account.invoices()).hasSize(3);
    }

    // ---------- who can see whose invoices ----------

    @Test
    void getAccount_memberAskingForAnotherMembersInvoices_throwsUnauthorized() {
        when(memberService.getMyProfile(member1.getUser())).thenReturn(member1);

        UnauthorizedActionException error = assertThrows(UnauthorizedActionException.class,
                () -> invoiceService.getAccount(2L, member1.getUser()));

        assertThat(error.getMessage()).isEqualTo("Members can only see their own invoices");
        verifyNoInteractions(invoiceRepository);
    }
}

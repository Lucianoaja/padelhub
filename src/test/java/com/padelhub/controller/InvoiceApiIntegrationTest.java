package com.padelhub.controller;

import com.padelhub.model.Court;
import com.padelhub.model.Invoice;
import com.padelhub.model.InvoiceType;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.repository.CourtRepository;
import com.padelhub.repository.InvoiceRepository;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 6 end to end: prices, invoices, payments, balances, cancellations and no-shows with the demo data.
 * member1's demo invoices: 7.14 for tomorrow's split booking (paid), 45.00 for coach1's lesson in two days
 * (20.00 paid), the 28.50 charge of the cancelled booking (replaced by a 14.25 fee) and 20.00 for the clinic.
 * @Transactional rolls every test back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InvoiceApiIntegrationTest {

    private final MockMvc mockMvc;
    private final CourtRepository courtRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final InvoiceRepository invoiceRepository;

    private final LocalDate today = LocalDate.now();

    @Autowired
    InvoiceApiIntegrationTest(MockMvc mockMvc, CourtRepository courtRepository, MemberRepository memberRepository,
                              ReservationRepository reservationRepository, InvoiceRepository invoiceRepository) {
        this.mockMvc = mockMvc;
        this.courtRepository = courtRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.invoiceRepository = invoiceRepository;
    }

    // ---------- helpers ----------

    private Court court(String name) {
        return courtRepository.findAll().stream().filter(court -> court.getName().equals(name)).findFirst()
                .orElseThrow();
    }

    private Long memberId(String memberCode) {
        return memberRepository.findByMemberCode(memberCode).orElseThrow().getId();
    }

    private Reservation reservationAt(String courtName, LocalDateTime start) {
        return reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(court(courtName), start, start)
                .get(0);
    }

    /** The id of the member's CHARGE invoice for that reservation. */
    private Long chargeOf(String memberCode, Reservation reservation) {
        for (Invoice invoice : invoiceRepository.findByMemberIdOrderByIssuedAtAscIdAsc(memberId(memberCode))) {
            if (invoice.getType() == InvoiceType.CHARGE && invoice.getReservation() == reservation) {
                return invoice.getId();
            }
        }
        throw new IllegalStateException("No charge for " + memberCode);
    }

    /** The next slot that has not started yet, so it is always less than 24 hours away. */
    private LocalDateTime nextSlot() {
        LocalDateTime soon = LocalDateTime.now().plusMinutes(5);
        for (int day = 0; day <= 1; day++) {
            LocalDateTime slot = today.plusDays(day).atTime(8, 0);
            while (!slot.toLocalTime().isAfter(LocalTime.of(21, 30))) {
                if (slot.isAfter(soon)) {
                    return slot;
                }
                slot = slot.plusMinutes(90);
            }
        }
        throw new IllegalStateException("There is always a slot within the next day");
    }

    private ResultActions myInvoices(String username) throws Exception {
        return mockMvc.perform(get("/api/me/invoices").header("X-Username", username));
    }

    private ResultActions pay(String username, Long invoiceId, String amount, String method) throws Exception {
        String body = """
                {"amount": %s, "method": "%s"}
                """.formatted(amount, method);
        return mockMvc.perform(post("/api/invoices/" + invoiceId + "/payments").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions cancel(String username, Reservation reservation) throws Exception {
        return mockMvc.perform(post("/api/reservations/" + reservation.getId() + "/cancel")
                .header("X-Username", username));
    }

    private ResultActions book(String username, String courtName, LocalDateTime start, Long... memberIds)
            throws Exception {
        // Arrays.toString gives "[1, 2]", which is also a JSON array
        String body = """
                {"courtId": %d, "startTime": "%s", "playerMemberIds": %s}
                """.formatted(court(courtName).getId(), start, Arrays.toString(memberIds));
        return mockMvc.perform(post("/api/bookings").header("X-Username", username)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // ---------- balance and who can see it ----------

    @Test
    void myInvoices_member1_balanceIsTotalInvoicedMinusTotalPaid() throws Exception {
        // 7.14 + 45.00 + 14.25 + 20.00 invoiced, 7.14 + 20.00 paid. The cancelled booking's charge does not count.
        myInvoices("member1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCode").value("MEM-0001"))
                .andExpect(jsonPath("$.totalInvoiced").value(86.39))
                .andExpect(jsonPath("$.totalPaid").value(27.14))
                .andExpect(jsonPath("$.outstandingBalance").value(59.25))
                .andExpect(jsonPath("$.totalRefunded").value(0.00))
                .andExpect(jsonPath("$.invoices", hasSize(5)))
                .andExpect(jsonPath("$.invoices[0].type").value("CHARGE"))
                .andExpect(jsonPath("$.invoices[0].payments[0].method").value("CARD"))
                .andExpect(jsonPath("$.invoices[2].payable").value(false))
                .andExpect(jsonPath("$.invoices[3].type").value("CANCELLATION_FEE"));
    }

    // ---------- payments ----------

    @Test
    void payment_receptionPaysTheRestOfMember1sLesson_invoiceShareAndBalanceAreUpdated() throws Exception {
        Reservation lesson = reservationAt("Indoor 2", today.plusDays(2).atTime(11, 0));

        pay("reception", chargeOf("MEM-0001", lesson), "25.00", "CASH")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(45.00))
                .andExpect(jsonPath("$.paid").value(45.00))
                .andExpect(jsonPath("$.outstanding").value(0.00))
                .andExpect(jsonPath("$.payments", hasSize(2)))
                .andExpect(jsonPath("$.payments[1].method").value("CASH"))
                .andExpect(jsonPath("$.payments[1].recordedBy").value("reception"));

        mockMvc.perform(get("/api/reservations/" + lesson.getId()).header("X-Username", "reception"))
                .andExpect(jsonPath("$.players[0].amountPaid").value(45.00));
        myInvoices("member1").andExpect(jsonPath("$.outstandingBalance").value(34.25));
    }

    // ---------- cancelling ----------

    @Test
    void cancel_lessThan24HoursAhead_everyPlayerPaysHalfTheirShare() throws Exception {
        LocalDateTime soon = nextSlot();
        book("reception", "Indoor 2", soon, memberId("MEM-0001"), memberId("MEM-0002"))
                .andExpect(status().isCreated());
        Reservation booking = reservationAt("Indoor 2", soon);
        PlayerShare firstShare = booking.getPlayers().get(0);
        BigDecimal halfShare = firstShare.getShareAmount().multiply(new BigDecimal("0.50"))
                .setScale(2, RoundingMode.HALF_UP);

        cancel("reception", booking)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].type").value("CANCELLATION_FEE"))
                .andExpect(jsonPath("$[0].memberCode").value("MEM-0001"))
                .andExpect(jsonPath("$[0].amount").value(halfShare.doubleValue()))
                .andExpect(jsonPath("$[1].memberCode").value("MEM-0002"));
    }

    // ---------- no-show and clinics ----------
}

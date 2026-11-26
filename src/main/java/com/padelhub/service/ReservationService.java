package com.padelhub.service;

import com.padelhub.exception.InvalidBookingException;
import com.padelhub.exception.ReservationNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.Invoice;
import com.padelhub.model.Lesson;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.ReservationStatus;
import com.padelhub.model.Role;
import com.padelhub.repository.ReservationRepository;
import com.padelhub.rule.CancellationPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Reservations of every kind (court bookings, private lessons, group clinics): reading them, cancelling them
 * and marking attendance. Staff see everything, a member only the reservations they play in,
 * a coach only the lessons they teach. Fees for cancelling and for not showing up come from the CancellationPolicy.
 */
@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final MemberService memberService;
    private final InvoiceService invoiceService;
    private final CancellationPolicy cancellationPolicy;

    public ReservationService(ReservationRepository reservationRepository, MemberService memberService,
                              InvoiceService invoiceService, CancellationPolicy cancellationPolicy) {
        this.reservationRepository = reservationRepository;
        this.memberService = memberService;
        this.invoiceService = invoiceService;
        this.cancellationPolicy = cancellationPolicy;
    }

    public Reservation getReservation(Long id, AppUser currentUser) {
        Reservation reservation = findReservation(id);
        boolean canSee = currentUser.getRole().isStaff() || reservation.hasPlayer(currentUser)
                || isTaughtBy(reservation, currentUser);
        if (!canSee) {
            throw new UnauthorizedActionException("You can only see reservations you play in or teach");
        }
        return reservation;
    }

    /**
     * In date order: for a member every reservation they play in (cancelled ones too, so they see their history),
     * for a coach every lesson they teach.
     */
    public List<Reservation> getMyReservations(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "list their own reservations (only members and coaches have them)",
                Role.MEMBER, Role.COACH);
        if (currentUser.hasRole(Role.COACH)) {
            return reservationRepository.findLessonsTaughtBy(currentUser);
        }
        Member me = memberService.getMyProfile(currentUser);
        return reservationRepository.findByPlayersMemberOrderByStartTime(me);
    }

    /** The reception desk's list for one day: every reservation on every court. */
    public List<Reservation> getReservationsOn(LocalDate date, AppUser currentUser) {
        RoleCheck.requireStaff(currentUser, "see every reservation of the day");
        return reservationRepository.findByStartTimeBetweenOrderByStartTime(
                date.atTime(AvailabilityService.OPENING_TIME), date.atTime(AvailabilityService.CLOSING_TIME));
    }

    /**
     * Cancels a reservation that has not started yet and frees its court. Each player pays the fee of the
     * CancellationPolicy (free with 24 hours' notice, 50% later). When a coach cancels their own lesson it is
     * always free, because the players did nothing wrong. Returns the fee and refund invoices it issued:
     * an empty list means it was free and nobody had paid yet.
     */
    @Transactional
    public List<Invoice> cancelReservation(Long id, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "cancel reservations", Role.MEMBER, Role.COACH, Role.RECEPTIONIST);
        Reservation reservation = findReservation(id);
        checkCanCancel(reservation, currentUser);
        ReservationCheck.requireUpcoming(reservation, "cancelled");

        LocalDateTime now = LocalDateTime.now();
        List<Invoice> issued = new ArrayList<>();
        for (PlayerShare share : reservation.getPlayers()) {
            BigDecimal fee = new BigDecimal("0.00");
            if (!currentUser.hasRole(Role.COACH)) {
                fee = cancellationPolicy.cancellationFee(share.getShareAmount(), reservation.getStartTime(), now);
            }
            issued.addAll(invoiceService.replaceChargeWithFee(reservation, share, fee, currentUser));
        }
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservationRepository.save(reservation);
        return issued;
    }

    /**
     * Once a reservation has started, records what happened: COMPLETED (it took place) or NO_SHOW
     * (the players did not come). It can be marked only once. The RECEPTIONIST can mark any reservation,
     * a COACH only the lessons they teach. A NO_SHOW costs every player the no-show fee of the
     * CancellationPolicy (100%). Coach payouts later count only COMPLETED lessons.
     */
    @Transactional
    public Reservation markAttendance(Long id, ReservationStatus result, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "mark attendance", Role.RECEPTIONIST, Role.COACH);
        Reservation reservation = findReservation(id);
        if (currentUser.hasRole(Role.COACH) && !isTaughtBy(reservation, currentUser)) {
            throw new UnauthorizedActionException("Coaches can only mark attendance for the lessons they teach");
        }
        if (result != ReservationStatus.COMPLETED && result != ReservationStatus.NO_SHOW) {
            throw new InvalidBookingException("Attendance is COMPLETED (it took place) or NO_SHOW (nobody came), not "
                    + result);
        }
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new InvalidBookingException("Reservation " + id + " is " + reservation.getStatus()
                    + ". Attendance can only be marked once, on a confirmed reservation");
        }
        LocalDateTime start = reservation.getStartTime();
        if (start.isAfter(LocalDateTime.now())) {
            throw new InvalidBookingException("Reservation " + id + " starts on " + start.toLocalDate() + " at "
                    + start.toLocalTime() + ". Attendance is marked once it has started");
        }

        reservation.setStatus(result);
        if (result == ReservationStatus.NO_SHOW) {
            for (PlayerShare share : reservation.getPlayers()) {
                BigDecimal fee = cancellationPolicy.noShowFee(share.getShareAmount());
                invoiceService.replaceChargeWithFee(reservation, share, fee, currentUser);
            }
        }
        return reservationRepository.save(reservation);
    }

    /**
     * A MEMBER cancels only the court bookings they made themselves, a COACH only the lessons they teach,
     * and the RECEPTIONIST anything (for example when a player phones the club).
     */
    private void checkCanCancel(Reservation reservation, AppUser currentUser) {
        if (currentUser.hasRole(Role.MEMBER)) {
            boolean madeIt = reservation instanceof CourtBooking
                    && reservation.getCreatedBy().isSameUserAs(currentUser);
            if (!madeIt) {
                throw new UnauthorizedActionException("Members can only cancel the court bookings they made. "
                        + "For lessons and other bookings, ask at reception");
            }
        }
        if (currentUser.hasRole(Role.COACH) && !isTaughtBy(reservation, currentUser)) {
            throw new UnauthorizedActionException("Coaches can only cancel the lessons they teach");
        }
    }

    private Reservation findReservation(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ReservationNotFoundException("Reservation " + id + " not found"));
    }

    // Pattern matching: only lessons have a coach, so a court booking is never "taught" by anyone
    private boolean isTaughtBy(Reservation reservation, AppUser user) {
        return reservation instanceof Lesson lesson && lesson.isTaughtBy(user);
    }
}

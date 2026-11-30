package com.padelhub.service;

import com.padelhub.dto.BookingRequest;
import com.padelhub.dto.PriceQuoteResponse;
import com.padelhub.dto.SlotRequest;
import com.padelhub.exception.BookingWindowException;
import com.padelhub.exception.InvalidBookingException;
import com.padelhub.exception.QuotaExceededException;
import com.padelhub.exception.ReservationNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Court;
import com.padelhub.model.CourtBooking;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.model.SlotHold;
import com.padelhub.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/**
 * Court bookings: holding a slot, booking it and moving it to another slot.
 * A MEMBER books for themselves (friends can play too) within their plan rules.
 * The RECEPTIONIST books and moves bookings for anyone, without plan limits.
 * The organiser is the member who books: the acting member, or the first player when the receptionist books.
 * Their plan gives the discount, and every player gets a CHARGE invoice for their share.
 */
@Service
public class BookingService {

    private final ReservationRepository reservationRepository;
    private final MemberService memberService;
    private final CourtService courtService;
    private final AvailabilityService availabilityService;
    private final PricingService pricingService;
    private final InvoiceService invoiceService;

    public BookingService(ReservationRepository reservationRepository, MemberService memberService,
                          CourtService courtService, AvailabilityService availabilityService,
                          PricingService pricingService, InvoiceService invoiceService) {
        this.reservationRepository = reservationRepository;
        this.memberService = memberService;
        this.courtService = courtService;
        this.availabilityService = availabilityService;
        this.pricingService = pricingService;
        this.invoiceService = invoiceService;
    }

    /**
     * Optional first step: keep a free slot for 5 minutes while the user gets ready to book it.
     * Members can only hold slots that their plan would let them book.
     */
    @Transactional
    public SlotHold holdSlot(SlotRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "hold slots", Role.MEMBER, Role.RECEPTIONIST);
        Court court = courtService.getCourt(request.courtId());
        availabilityService.checkSlot(request.startTime());
        checkPlanRules(currentUser, request.startTime());

        return availabilityService.lockFreeSlot(court, request.startTime(), currentUser, null);
    }

    /**
     * Books a court for one slot. Works with or without an earlier hold:
     * the user's own hold is used and then released, a hold by somebody else blocks the booking.
     */
    @Transactional
    public CourtBooking bookCourt(BookingRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "book courts", Role.MEMBER, Role.RECEPTIONIST);
        Court court = courtService.getCourt(request.courtId());
        LocalDateTime start = request.startTime();
        availabilityService.checkSlot(start);
        List<Member> players = findPlayers(request.playerMemberIds());
        Member organiser = findOrganiser(players, currentUser);
        checkPlanRules(currentUser, start);

        SlotHold hold = availabilityService.lockFreeSlot(court, start, currentUser, null);
        CourtBooking booking = new CourtBooking(court, start, currentUser);
        BigDecimal price = pricingService.calculateCourtPrice(court, start, organiser.getPlan());
        pricingService.sharePrice(booking, price, players);
        CourtBooking saved = reservationRepository.save(booking);
        invoiceService.chargePlayers(saved);
        availabilityService.releaseSlot(hold);
        return saved;
    }

    /**
     * What a slot would cost the acting member, so the web UI can show the price before they book.
     * It uses the same PricingService as bookCourt, so the quote and the real price can never disagree.
     */
    public PriceQuoteResponse quotePrice(Long courtId, LocalDateTime start, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "get a price quote (it uses the member's own plan)", Role.MEMBER);
        Court court = courtService.getCourt(courtId);
        availabilityService.checkSlot(start);
        MembershipPlan plan = memberService.getMyProfile(currentUser).getPlan();

        return new PriceQuoteResponse(court.getId(), court.getName(), start, court.calculateBasePrice(),
                pricingService.calculateTimePrice(court, start), plan.getName(), plan.getDiscountPercent(),
                pricingService.calculateCourtPrice(court, start, plan));
    }

    /** The RECEPTIONIST moves a confirmed booking to another court and/or time. The agreed price does not change. */
    @Transactional
    public CourtBooking rescheduleBooking(Long bookingId, SlotRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "reschedule bookings", Role.RECEPTIONIST);
        CourtBooking booking = findCourtBooking(bookingId);
        ReservationCheck.requireUpcoming(booking, "moved");
        Court newCourt = courtService.getCourt(request.courtId());
        availabilityService.checkSlot(request.startTime());

        SlotHold hold = availabilityService.lockFreeSlot(newCourt, request.startTime(), currentUser, booking);
        booking.moveTo(newCourt, request.startTime());
        availabilityService.releaseSlot(hold);
        return reservationRepository.save(booking);
    }

    private List<Member> findPlayers(List<Long> memberIds) {
        if (memberIds.isEmpty() || memberIds.size() > CourtBooking.MAX_PLAYERS) {
            throw new InvalidBookingException("A court booking needs 1 to " + CourtBooking.MAX_PLAYERS + " players");
        }
        return memberService.findPlayers(memberIds);
    }

    /**
     * The member whose plan discount the booking gets. A member books for themselves (friends may join them),
     * never only for other people, so they must be one of the players. The receptionist lists the organiser first.
     */
    private Member findOrganiser(List<Member> players, AppUser currentUser) {
        if (!currentUser.hasRole(Role.MEMBER)) {
            return players.get(0);
        }
        for (Member player : players) {
            if (player.getUser().isSameUserAs(currentUser)) {
                return player;
            }
        }
        throw new UnauthorizedActionException("Members can only book courts they play in. "
                + "Add your own member id to playerMemberIds");
    }

    /** Plan rules limit what members book themselves. A receptionist booking for a member can make an exception. */
    private void checkPlanRules(AppUser currentUser, LocalDateTime start) {
        if (!currentUser.hasRole(Role.MEMBER)) {
            return;
        }
        MembershipPlan plan = memberService.getMyProfile(currentUser).getPlan();
        checkBookingWindow(plan, start);
        checkMonthlyQuota(plan, currentUser, start);
    }

    // Counted in whole days: with 7 days ahead, any slot up to and including today + 7 is fine
    private void checkBookingWindow(MembershipPlan plan, LocalDateTime start) {
        LocalDate lastAllowedDay = LocalDate.now().plusDays(plan.getAdvanceBookingDays());
        if (start.toLocalDate().isAfter(lastAllowedDay)) {
            throw new BookingWindowException("Your " + plan.getName() + " plan lets you book up to "
                    + plan.getAdvanceBookingDays() + " days ahead, so until " + lastAllowedDay);
        }
    }

    // The quota is per calendar month: a slot on 3 December is counted with the other December bookings
    private void checkMonthlyQuota(MembershipPlan plan, AppUser member, LocalDateTime start) {
        YearMonth month = YearMonth.from(start);
        long used = reservationRepository.countActiveCourtBookingsMadeBy(member,
                month.atDay(1).atStartOfDay(), month.plusMonths(1).atDay(1).atStartOfDay());
        if (used >= plan.getMonthlyBookingQuota()) {
            throw new QuotaExceededException("You have already made " + used + " of the "
                    + plan.getMonthlyBookingQuota() + " bookings your " + plan.getName()
                    + " plan allows in " + month);
        }
    }

    private CourtBooking findCourtBooking(Long id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ReservationNotFoundException("Reservation " + id + " not found"));
        if (reservation instanceof CourtBooking booking) {
            return booking;
        }
        throw new ReservationNotFoundException("Reservation " + id + " is a "
                + reservation.getDisplayName().toLowerCase() + ", not a court booking");
    }
}

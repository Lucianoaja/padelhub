package com.padelhub.service;

import com.padelhub.dto.SlotResponse;
import com.padelhub.exception.CoachUnavailableException;
import com.padelhub.exception.CourtUnavailableException;
import com.padelhub.exception.InvalidSlotException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.Reservation;
import com.padelhub.model.SlotHold;
import com.padelhub.model.SlotStatus;
import com.padelhub.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Answers "can this court (and this coach) be used at this time?". It knows the opening hours and the
 * 90-minute slots, and looks for overlapping reservations. Court bookings and lessons ask it before saving.
 */
@Service
public class AvailabilityService {

    public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
    public static final LocalTime CLOSING_TIME = LocalTime.of(23, 0);
    // The last slot has to end at closing time, so it starts 90 minutes before: 21:30
    public static final LocalTime LAST_SLOT_START = CLOSING_TIME.minusMinutes(Reservation.SLOT_MINUTES);

    private final ReservationRepository reservationRepository;
    private final SlotHoldService slotHoldService;
    private final CourtService courtService;

    public AvailabilityService(ReservationRepository reservationRepository, SlotHoldService slotHoldService,
                               CourtService courtService) {
        this.reservationRepository = reservationRepository;
        this.slotHoldService = slotHoldService;
        this.courtService = courtService;
    }

    /** The start times of every slot of a day: 08:00, 09:30, 11:00 ... 21:30 (10 slots). */
    public List<LocalTime> getSlotStartTimes() {
        List<LocalTime> starts = new ArrayList<>();
        LocalTime start = OPENING_TIME;
        // We stop after the last start time (not at closing time) so the clock never wraps past midnight
        while (!start.isAfter(LAST_SLOT_START)) {
            starts.add(start);
            start = start.plusMinutes(Reservation.SLOT_MINUTES);
        }
        return starts;
    }

    /** A reservation must start exactly on one of the slot times, and in the future. */
    public void checkSlot(LocalDateTime start) {
        if (!getSlotStartTimes().contains(start.toLocalTime())) {
            throw new InvalidSlotException(start.toLocalTime() + " is not a slot start time. Slots last 90 minutes "
                    + "and start every 90 minutes from " + OPENING_TIME + " to " + LAST_SLOT_START
                    + " (the club closes at " + CLOSING_TIME + ")");
        }
        if (!start.isAfter(LocalDateTime.now())) {
            throw new InvalidSlotException("The slot on " + start.toLocalDate() + " at " + start.toLocalTime()
                    + " has already started. Pick a slot in the future");
        }
    }

    /**
     * The court must be open (not in MAINTENANCE or CLOSED_WEATHER) and no active reservation may overlap.
     * beingMoved is the reservation being rescheduled, so it does not clash with itself; null for a new one.
     */
    public void checkCourtIsFree(Court court, LocalDateTime start, Reservation beingMoved) {
        if (!court.isBookable()) {
            throw new CourtUnavailableException("Court '" + court.getName() + "' is " + court.getStatus()
                    + " and cannot be booked");
        }
        Optional<Reservation> conflict = findOverlapping(findReservationsOn(court, start.toLocalDate()),
                start, beingMoved);
        if (conflict.isPresent()) {
            Reservation other = conflict.get();
            throw new CourtUnavailableException("Court '" + court.getName() + "' already has a "
                    + other.getDisplayName().toLowerCase() + " on " + start.toLocalDate() + " from "
                    + other.getStartTime().toLocalTime() + " to " + other.getEndTime().toLocalTime());
        }
    }

    /**
     * A lesson also needs its coach to be free: nobody can teach two lessons at once, even on different courts.
     * beingMoved works like in checkCourtIsFree.
     */
    public void checkCoachIsFree(Coach coach, LocalDateTime start, Reservation beingMoved) {
        LocalDate day = start.toLocalDate();
        List<Reservation> lessons = reservationRepository.findLessonsOfCoachBetween(coach,
                day.atTime(OPENING_TIME), day.atTime(CLOSING_TIME));
        Optional<Reservation> conflict = findOverlapping(lessons, start, beingMoved);
        if (conflict.isPresent()) {
            Reservation other = conflict.get();
            throw new CoachUnavailableException("Coach " + coach.getUser().getFullName() + " already has a "
                    + other.getDisplayName().toLowerCase() + " on " + day + " from "
                    + other.getStartTime().toLocalTime() + " to " + other.getEndTime().toLocalTime());
        }
    }

    /**
     * Lock first, check second: holds the slot for the user, then checks the court is free.
     * While we hold the slot nobody else can hold or book it, so the check stays true until the
     * reservation is saved. Court bookings and lessons both use it; afterwards they call releaseSlot.
     */
    @Transactional
    public SlotHold lockFreeSlot(Court court, LocalDateTime start, AppUser user, Reservation beingMoved) {
        SlotHold hold = slotHoldService.holdSlot(court, start, user);
        checkCourtIsFree(court, start, beingMoved);
        return hold;
    }

    /** The reservation is saved, so the slot is booked now and the hold is not needed any more. */
    @Transactional
    public void releaseSlot(SlotHold hold) {
        slotHoldService.releaseHold(hold);
    }

    /**
     * The timetable of one court for one day, for anyone to read: each slot is FREE, HELD, BOOKED or CLOSED.
     * Held slots are visible (read-only) with the time they are free again; only the holder can book them.
     */
    public List<SlotResponse> getDaySlots(Long courtId, LocalDate date) {
        Court court = courtService.getCourt(courtId);
        List<Reservation> reservations = findReservationsOn(court, date);
        List<SlotHold> holds = slotHoldService.getActiveHolds(court, date.atTime(OPENING_TIME),
                date.atTime(CLOSING_TIME));

        List<SlotResponse> slots = new ArrayList<>();
        for (LocalTime time : getSlotStartTimes()) {
            slots.add(describeSlot(court, date.atTime(time), reservations, holds));
        }
        return slots;
    }

    // A booking is shown even on a closed court, so staff can see who is affected by maintenance
    private SlotResponse describeSlot(Court court, LocalDateTime start, List<Reservation> reservations,
                                      List<SlotHold> holds) {
        LocalDateTime end = start.plusMinutes(Reservation.SLOT_MINUTES);
        if (findOverlapping(reservations, start, null).isPresent()) {
            return new SlotResponse(start, end, SlotStatus.BOOKED, null);
        }
        if (!court.isBookable() || !start.isAfter(LocalDateTime.now())) {
            return new SlotResponse(start, end, SlotStatus.CLOSED, null);
        }
        for (SlotHold hold : holds) {
            if (hold.getStartTime().equals(start)) {
                return new SlotResponse(start, end, SlotStatus.HELD, hold.getExpiresAt());
            }
        }
        return new SlotResponse(start, end, SlotStatus.FREE, null);
    }

    /** The first active (not cancelled) reservation that overlaps the slot starting at start, if there is one. */
    private Optional<Reservation> findOverlapping(List<Reservation> reservations, LocalDateTime start,
                                                  Reservation beingMoved) {
        LocalDateTime end = start.plusMinutes(Reservation.SLOT_MINUTES);
        for (Reservation other : reservations) {
            // != on purpose: JPA gives one object per database row, so the booking being moved is this same object
            if (other != beingMoved && other.isActive() && other.overlaps(start, end)) {
                return Optional.of(other);
            }
        }
        return Optional.empty();
    }

    private List<Reservation> findReservationsOn(Court court, LocalDate date) {
        return reservationRepository.findByCourtAndStartTimeBetweenOrderByStartTime(court,
                date.atTime(OPENING_TIME), date.atTime(CLOSING_TIME));
    }
}

package com.padelhub.service;

import com.padelhub.exception.SlotHeldException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Court;
import com.padelhub.model.SlotHold;
import com.padelhub.repository.SlotHoldRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The record lock on a slot. While a user finishes a booking (for example while they ask their friends),
 * they can hold the slot for 5 minutes and nobody else can hold or book it.
 * <p>
 * Design choice: a held slot stays visible to everyone as HELD (read-only), with the time it is free again.
 * We do not hide it, because then other users would think it is free and only find out when booking fails.
 * <p>
 * The table has a unique (court_id, start_time) constraint, so even two clicks at the same millisecond
 * cannot create two holds: the database lets one in and refuses the other.
 */
@Service
public class SlotHoldService {

    public static final int HOLD_MINUTES = 5;

    private final SlotHoldRepository slotHoldRepository;

    public SlotHoldService(SlotHoldRepository slotHoldRepository) {
        this.slotHoldRepository = slotHoldRepository;
    }

    /**
     * Holds the slot for this user for 5 minutes. If the user already holds it, their hold is returned unchanged.
     * Expired holds count as free: they are deleted first, so they never block anyone.
     */
    @Transactional
    public SlotHold holdSlot(Court court, LocalDateTime start, AppUser user) {
        LocalDateTime now = LocalDateTime.now();
        slotHoldRepository.deleteExpiredHolds(now);

        Optional<SlotHold> existing = slotHoldRepository.findByCourtAndStartTime(court, start);
        if (existing.isPresent()) {
            return keepOwnHold(existing.get(), user);
        }

        // Whole seconds are enough for an expiry time and read better in the JSON
        LocalDateTime expiresAt = now.plusMinutes(HOLD_MINUTES).withNano(0);
        try {
            return slotHoldRepository.save(new SlotHold(court, start, user, expiresAt));
        } catch (DataIntegrityViolationException e) {
            // Someone else inserted a hold for this slot a moment ago; the unique constraint refused ours
            throw new SlotHeldException("Court '" + court.getName() + "' on " + start.toLocalDate() + " at "
                    + start.toLocalTime() + " was just taken by another user. Please pick another slot");
        }
    }

    /** Confirming a booking calls this: the slot is booked now, so the hold is not needed any more. */
    @Transactional
    public void releaseHold(SlotHold hold) {
        slotHoldRepository.delete(hold);
    }

    /** The holds on one court that have not expired yet (expired ones count as free), for slots between from and to. */
    public List<SlotHold> getActiveHolds(Court court, LocalDateTime from, LocalDateTime to) {
        LocalDateTime now = LocalDateTime.now();
        List<SlotHold> active = new ArrayList<>();
        for (SlotHold hold : slotHoldRepository.findByCourtAndStartTimeBetween(court, from, to)) {
            if (!hold.isExpired(now)) {
                active.add(hold);
            }
        }
        return active;
    }

    // Clicking "hold" twice is fine for the same user; anyone else has to wait until the hold expires
    private SlotHold keepOwnHold(SlotHold hold, AppUser user) {
        if (!hold.isHeldBy(user)) {
            LocalDateTime start = hold.getStartTime();
            throw new SlotHeldException("Court '" + hold.getCourt().getName() + "' on " + start.toLocalDate()
                    + " at " + start.toLocalTime() + " is being booked by another user until "
                    + hold.getExpiresAt().toLocalTime() + ". Try again after that or pick another slot");
        }
        return hold;
    }
}

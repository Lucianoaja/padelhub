package com.padelhub.service;

import com.padelhub.dto.LessonRequest;
import com.padelhub.dto.SlotRequest;
import com.padelhub.exception.InvalidBookingException;
import com.padelhub.exception.LessonFullException;
import com.padelhub.exception.ReservationNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Court;
import com.padelhub.model.GroupClinic;
import com.padelhub.model.Lesson;
import com.padelhub.model.Member;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.PrivateLesson;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.model.SlotHold;
import com.padelhub.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lessons: private lessons (1-2 students) and group clinics (up to 4 players).
 * A COACH creates and moves only their own lessons; the RECEPTIONIST does it for any coach.
 * Members join group clinics. Like a court booking a lesson needs a free court, and it also needs a free coach.
 * Lesson prices come from the coach's hourly rate (no peak hours or plan discounts), and every player
 * gets a CHARGE invoice for their share.
 */
@Service
public class LessonService {

    private final ReservationRepository reservationRepository;
    private final MemberService memberService;
    private final CoachService coachService;
    private final CourtService courtService;
    private final AvailabilityService availabilityService;
    private final PricingService pricingService;
    private final InvoiceService invoiceService;

    public LessonService(ReservationRepository reservationRepository, MemberService memberService,
                         CoachService coachService, CourtService courtService,
                         AvailabilityService availabilityService, PricingService pricingService,
                         InvoiceService invoiceService) {
        this.reservationRepository = reservationRepository;
        this.memberService = memberService;
        this.coachService = coachService;
        this.courtService = courtService;
        this.availabilityService = availabilityService;
        this.pricingService = pricingService;
        this.invoiceService = invoiceService;
    }

    /**
     * Creates a private lesson or a group clinic. Same steps as a court booking (valid slot, lock the slot,
     * court free), plus the coach conflict check: the coach cannot teach two lessons at the same time.
     */
    @Transactional
    public Lesson createLesson(LessonRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "create lessons", Role.COACH, Role.RECEPTIONIST);
        Coach coach = coachService.findActiveCoach(request.coachId());
        checkCoachActsForThemselves(coach, currentUser);
        Court court = courtService.getCourt(request.courtId());
        LocalDateTime start = request.startTime();
        availabilityService.checkSlot(start);

        Lesson lesson = switch (request.type()) {
            case PRIVATE_LESSON -> new PrivateLesson(court, start, currentUser, coach);
            case GROUP_CLINIC -> new GroupClinic(court, start, currentUser, coach);
        };
        List<Member> players = findPlayers(lesson, request.playerMemberIds());

        SlotHold hold = availabilityService.lockFreeSlot(court, start, currentUser, null);
        availabilityService.checkCoachIsFree(coach, start, null);
        // An empty clinic costs nothing until members join it
        if (!players.isEmpty()) {
            pricingService.sharePrice(lesson, lesson.calculatePrice(players.size()), players);
        }
        Lesson saved = reservationRepository.save(lesson);
        invoiceService.chargePlayers(saved);
        availabilityService.releaseSlot(hold);
        return saved;
    }

    /**
     * A MEMBER joins a group clinic themselves; the RECEPTIONIST can add any member.
     * Every place costs the same, and the new player gets a CHARGE invoice for their place.
     */
    @Transactional
    public GroupClinic joinClinic(Long lessonId, Long memberId, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "add players to clinics", Role.MEMBER, Role.RECEPTIONIST);
        GroupClinic clinic = findClinic(lessonId);
        ReservationCheck.requireUpcoming(clinic, "joined");
        Member member = memberService.findActivePlayer(memberId);
        if (currentUser.hasRole(Role.MEMBER) && !member.getUser().isSameUserAs(currentUser)) {
            throw new UnauthorizedActionException("Members can only add themselves to a clinic");
        }
        if (clinic.hasPlayer(member.getUser())) {
            throw new InvalidBookingException("Member " + member.getMemberCode() + " is already in this clinic");
        }
        if (clinic.isFull()) {
            throw new LessonFullException("Group clinic " + lessonId + " is full: all "
                    + clinic.getMaxPlayers() + " places are taken");
        }

        clinic.addPlayer(new PlayerShare(member, clinic.getPlacePrice()));
        clinic.setTotalPrice(clinic.calculatePrice(clinic.getPlayers().size()));
        GroupClinic saved = reservationRepository.save(clinic);
        invoiceService.chargePlayer(saved, member, clinic.getPlacePrice());
        return saved;
    }

    /**
     * Moves a lesson to another court and/or time. The new slot needs a free court and a free coach;
     * the lesson itself does not count as a conflict. The price does not change.
     */
    @Transactional
    public Lesson rescheduleLesson(Long lessonId, SlotRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "reschedule lessons", Role.COACH, Role.RECEPTIONIST);
        Lesson lesson = findLesson(lessonId);
        checkCoachActsForThemselves(lesson.getCoach(), currentUser);
        ReservationCheck.requireUpcoming(lesson, "moved");
        Court newCourt = courtService.getCourt(request.courtId());
        availabilityService.checkSlot(request.startTime());

        SlotHold hold = availabilityService.lockFreeSlot(newCourt, request.startTime(), currentUser, lesson);
        availabilityService.checkCoachIsFree(lesson.getCoach(), request.startTime(), lesson);
        lesson.moveTo(newCourt, request.startTime());
        availabilityService.releaseSlot(hold);
        return reservationRepository.save(lesson);
    }

    /** Upcoming group clinics with at least one free place, for members looking for a clinic to join. */
    public List<GroupClinic> getOpenClinics() {
        List<GroupClinic> open = new ArrayList<>();
        for (GroupClinic clinic : reservationRepository.findUpcomingClinics(LocalDateTime.now())) {
            if (!clinic.isFull()) {
                open.add(clinic);
            }
        }
        return open;
    }

    // Each kind of lesson says how many players it takes: 1-2 for a private lesson, 0-4 for a clinic
    private List<Member> findPlayers(Lesson lesson, List<Long> memberIds) {
        if (memberIds.size() < lesson.getMinPlayers() || memberIds.size() > lesson.getMaxPlayers()) {
            throw new InvalidBookingException("A " + lesson.getDisplayName().toLowerCase() + " needs "
                    + lesson.getMinPlayers() + " to " + lesson.getMaxPlayers() + " players");
        }
        return memberService.findPlayers(memberIds);
    }

    // A coach can only create or change their own lessons; the receptionist can do it for any coach
    private void checkCoachActsForThemselves(Coach coach, AppUser currentUser) {
        if (currentUser.hasRole(Role.COACH) && !coach.getUser().isSameUserAs(currentUser)) {
            throw new UnauthorizedActionException("Coaches can only manage their own lessons");
        }
    }

    private Lesson findLesson(Long id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ReservationNotFoundException("Reservation " + id + " not found"));
        if (reservation instanceof Lesson lesson) {
            return lesson;
        }
        throw new ReservationNotFoundException("Reservation " + id + " is a "
                + reservation.getDisplayName().toLowerCase() + ", not a lesson");
    }

    private GroupClinic findClinic(Long id) {
        Lesson lesson = findLesson(id);
        if (lesson instanceof GroupClinic clinic) {
            return clinic;
        }
        throw new InvalidBookingException("Only group clinics can be joined. Reservation " + id + " is a "
                + lesson.getDisplayName().toLowerCase() + ", whose students are chosen when it is created");
    }
}

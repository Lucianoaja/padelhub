package com.padelhub.service;

import com.padelhub.dto.PayoutRequest;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.InvalidPeriodException;
import com.padelhub.exception.LessonNotEligibleException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.Coach;
import com.padelhub.model.CoachPayout;
import com.padelhub.model.CommissionType;
import com.padelhub.model.Lesson;
import com.padelhub.model.ReservationStatus;
import com.padelhub.model.Role;
import com.padelhub.repository.CoachPayoutRepository;
import com.padelhub.repository.ReservationRepository;
import com.padelhub.rule.CommissionRule;
import com.padelhub.rule.HourlyFeeCommission;
import com.padelhub.rule.PercentageCommission;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Coach payouts: what the club pays a coach for the lessons they taught in a period.
 * The MANAGER creates them with a CommissionRule (a percentage of lesson revenue or a fee per hour).
 * Only COMPLETED and fully paid lessons count, and two payouts of the same coach never share a day,
 * so no lesson is paid twice. A COACH can see their own payouts. Every payout, with the rule used,
 * is written to the audit log.
 */
@Service
public class PayoutService {

    private final CoachPayoutRepository payoutRepository;
    private final ReservationRepository reservationRepository;
    private final CoachService coachService;
    private final AuditService auditService;

    public PayoutService(CoachPayoutRepository payoutRepository, ReservationRepository reservationRepository,
                         CoachService coachService, AuditService auditService) {
        this.payoutRepository = payoutRepository;
        this.reservationRepository = reservationRepository;
        this.coachService = coachService;
        this.auditService = auditService;
    }

    /** Adds up what the rule gives the coach for every eligible lesson in the period, and saves it. */
    @Transactional
    public CoachPayout createPayout(PayoutRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "create coach payouts", Role.MANAGER);
        CommissionRule rule = createRule(request.ruleType(), request.rate());
        Coach coach = coachService.getCoach(request.coachId());
        LocalDate start = request.periodStart();
        LocalDate end = request.periodEnd();
        checkPeriod(coach, start, end);

        List<Lesson> lessons = reservationRepository.findLessonsForPayout(coach,
                start.atTime(AvailabilityService.OPENING_TIME), end.atTime(AvailabilityService.CLOSING_TIME));
        BigDecimal amount = new BigDecimal("0.00");
        int lessonsPaid = 0;
        for (Lesson lesson : lessons) {
            if (isEligible(lesson)) {
                amount = amount.add(rule.calculate(lesson));
                lessonsPaid++;
            }
        }
        if (lessonsPaid == 0) {
            throw new LessonNotEligibleException(coach.getUser().getFullName() + " has no COMPLETED and fully paid "
                    + "lesson from " + start + " to " + end + ", so there is nothing to pay out ("
                    + lessons.size() + " lesson(s) in the period)");
        }
        CoachPayout saved = payoutRepository.save(new CoachPayout(coach, start, end, amount, rule.describe(),
                LocalDateTime.now()));
        auditService.record(currentUser, AuditAction.PAYOUT_CREATED, saved.getId(), null, amount + " to "
                + coach.getUser().getFullName() + " for " + start + " to " + end + " (" + rule.describe() + ")");
        return saved;
    }

    /** The MANAGER sees the payouts of any coach; a COACH only their own. */
    public List<CoachPayout> getPayouts(Long coachId, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "see coach payouts", Role.MANAGER, Role.COACH);
        Coach coach = coachService.getCoach(coachId);
        if (currentUser.hasRole(Role.COACH) && !coach.getUser().isSameUserAs(currentUser)) {
            throw new UnauthorizedActionException("Coaches can only see their own payouts");
        }
        return payoutRepository.findByCoachIdOrderByPeriodStart(coachId);
    }

    public List<CoachPayout> getMyPayouts(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "list their own payouts (only coaches have them)", Role.COACH);
        Coach me = coachService.getMyProfile(currentUser);
        return payoutRepository.findByCoachIdOrderByPeriodStart(me.getId());
    }

    // The lesson took place and every player paid their whole share. A NO_SHOW is not a lesson the coach gave.
    private boolean isEligible(Lesson lesson) {
        return lesson.getStatus() == ReservationStatus.COMPLETED && lesson.isFullyPaid();
    }

    /** Builds the rule the manager chose. The rule checks its own rate and throws InvalidRuleException. */
    private CommissionRule createRule(CommissionType type, BigDecimal rate) {
        return switch (type) {
            case PERCENTAGE -> new PercentageCommission(rate);
            case HOURLY_FEE -> new HourlyFeeCommission(rate);
        };
    }

    // A period cannot end before it starts, and it cannot share a day with an earlier payout of the same coach
    private void checkPeriod(Coach coach, LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new InvalidPeriodException("The period ends on " + end + ", before it starts on " + start);
        }
        if (payoutRepository.countOverlappingPayouts(coach, start, end) > 0) {
            throw new DuplicateValueException(coach.getUser().getFullName() + " already has a payout covering "
                    + "some of the days from " + start + " to " + end + ". Each lesson is paid out only once");
        }
    }
}

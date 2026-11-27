package com.padelhub.service;

import com.padelhub.dto.PlanRequest;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.PlanInUseException;
import com.padelhub.exception.PlanNotFoundException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.Role;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.MembershipPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Membership plans. Anyone can read them (they are the club's price list);
 * only the MANAGER changes them because fees and discounts are finance. Every change goes to the audit log.
 */
@Service
public class MembershipPlanService {

    private final MembershipPlanRepository planRepository;
    private final MemberRepository memberRepository;
    private final AuditService auditService;

    public MembershipPlanService(MembershipPlanRepository planRepository, MemberRepository memberRepository,
                                 AuditService auditService) {
        this.planRepository = planRepository;
        this.memberRepository = memberRepository;
        this.auditService = auditService;
    }

    public List<MembershipPlan> getAllPlans() {
        return planRepository.findAll();
    }

    public MembershipPlan getPlan(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new PlanNotFoundException("Plan " + id + " not found"));
    }

    @Transactional
    public MembershipPlan createPlan(PlanRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "create plans", Role.MANAGER);
        checkNameIsFree(request.name());

        MembershipPlan plan = new MembershipPlan(request.name(), request.monthlyFee(),
                request.monthlyBookingQuota(), request.advanceBookingDays(), request.discountPercent());
        MembershipPlan saved = planRepository.save(plan);
        auditService.record(currentUser, AuditAction.PLAN_CREATED, saved.getId(), null, describe(saved));
        return saved;
    }

    @Transactional
    public MembershipPlan updatePlan(Long id, PlanRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "change plans", Role.MANAGER);
        MembershipPlan plan = getPlan(id);
        // Keeping the same name is fine; only a new name must not belong to another plan
        if (!plan.getName().equals(request.name())) {
            checkNameIsFree(request.name());
        }

        String oldValue = describe(plan);
        plan.setName(request.name());
        plan.setMonthlyFee(request.monthlyFee());
        plan.setMonthlyBookingQuota(request.monthlyBookingQuota());
        plan.setAdvanceBookingDays(request.advanceBookingDays());
        plan.setDiscountPercent(request.discountPercent());
        MembershipPlan saved = planRepository.save(plan);
        auditService.record(currentUser, AuditAction.PLAN_CHANGED, saved.getId(), oldValue, describe(saved));
        return saved;
    }

    /** A plan can only be deleted when no member uses it, otherwise those members would have no plan. */
    @Transactional
    public void deletePlan(Long id, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "delete plans", Role.MANAGER);
        MembershipPlan plan = getPlan(id);
        if (memberRepository.existsByPlanId(id)) {
            throw new PlanInUseException("Plan '" + plan.getName()
                    + "' still has members. Move them to another plan first");
        }
        planRepository.delete(plan);
        auditService.record(currentUser, AuditAction.PLAN_DELETED, id, describe(plan), null);
    }

    // One line with everything that matters about the plan, for the audit log
    private String describe(MembershipPlan plan) {
        return plan.getName() + ": " + plan.getMonthlyFee() + " a month, " + plan.getMonthlyBookingQuota()
                + " bookings a month, " + plan.getAdvanceBookingDays() + " days ahead, "
                + plan.getDiscountPercent() + "% discount";
    }

    private void checkNameIsFree(String name) {
        if (planRepository.existsByName(name)) {
            throw new DuplicateValueException("A plan called '" + name + "' already exists");
        }
    }
}

package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.PlanRequest;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.PlanInUseException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.Role;
import com.padelhub.repository.MemberRepository;
import com.padelhub.repository.MembershipPlanRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MembershipPlanServiceTest {

    @Mock
    private MembershipPlanRepository planRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private MembershipPlanService planService;

    private final AppUser manager = TestData.user("manager", Role.MANAGER);

    private PlanRequest planRequest(String name, String discountPercent) {
        return new PlanRequest(name, new BigDecimal("59.90"), 10, 10, new BigDecimal(discountPercent));
    }

    // ---------- create ----------

    @Test
    void createPlan_asManager_savesThePlanAndAuditsIt() {
        when(planRepository.save(any(MembershipPlan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MembershipPlan plan = planService.createPlan(planRequest("Gold", "7.5"), manager);

        assertThat(plan.getName()).isEqualTo("Gold");
        assertThat(plan.getDiscountPercent()).isEqualByComparingTo("7.5");
        verify(auditService).record(eq(manager), eq(AuditAction.PLAN_CREATED), any(), eq(null), anyString());
    }

    @Test
    void createPlan_asReceptionist_throwsUnauthorized() {
        AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);

        assertThrows(UnauthorizedActionException.class,
                () -> planService.createPlan(planRequest("Gold", "5"), receptionist));

        verify(planRepository, never()).save(any());
    }

    // ---------- update ----------

    @Test
    void updatePlan_keepingTheSameName_doesNotCountAsDuplicate() {
        MembershipPlan standard = TestData.standardPlan();
        when(planRepository.findById(2L)).thenReturn(Optional.of(standard));
        when(planRepository.save(standard)).thenReturn(standard);

        planService.updatePlan(2L, planRequest("Standard", "8"), manager);

        assertThat(standard.getDiscountPercent()).isEqualByComparingTo("8");
        verify(planRepository, never()).existsByName(any());
        verify(auditService).record(eq(manager), eq(AuditAction.PLAN_CHANGED), any(), anyString(), anyString());
    }

    @Test
    void updatePlan_renamedToAnotherPlansName_throwsDuplicateValue() {
        when(planRepository.findById(2L)).thenReturn(Optional.of(TestData.standardPlan()));
        when(planRepository.existsByName("Premium")).thenReturn(true);

        assertThrows(DuplicateValueException.class,
                () -> planService.updatePlan(2L, planRequest("Premium", "5"), manager));

        verify(planRepository, never()).save(any());
    }

    // ---------- delete ----------

    @Test
    void deletePlan_withoutMembers_deletesAndAuditsIt() {
        MembershipPlan premium = TestData.premiumPlan();
        when(planRepository.findById(3L)).thenReturn(Optional.of(premium));
        when(memberRepository.existsByPlanId(3L)).thenReturn(false);

        planService.deletePlan(3L, manager);

        verify(planRepository).delete(premium);
        verify(auditService).record(eq(manager), eq(AuditAction.PLAN_DELETED), eq(3L), anyString(), eq(null));
    }

    @Test
    void deletePlan_stillUsedByMembers_throwsPlanInUseAndDeletesNothing() {
        when(planRepository.findById(2L)).thenReturn(Optional.of(TestData.standardPlan()));
        when(memberRepository.existsByPlanId(2L)).thenReturn(true);

        assertThrows(PlanInUseException.class, () -> planService.deletePlan(2L, manager));

        verify(planRepository, never()).delete(any());
    }
}

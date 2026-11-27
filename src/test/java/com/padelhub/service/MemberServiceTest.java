package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.CreateMemberRequest;
import com.padelhub.exception.MemberNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Member;
import com.padelhub.model.MembershipPlan;
import com.padelhub.model.Role;
import com.padelhub.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;
    @Mock
    private MembershipPlanService planService;
    @Mock
    private AppUserService userService;

    @InjectMocks
    private MemberService memberService;

    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);

    private CreateMemberRequest newMemberRequest() {
        return new CreateMemberRequest("newplayer", "secret123", "New Player", "new@padelhub.test",
                "+34 600 111 222", 1L);
    }

    // ---------- register + member codes ----------

    @Test
    void registerMember_asReceptionist_createsMemberLoginWithNextCode() {
        MembershipPlan plan = TestData.standardPlan();
        when(planService.getPlan(1L)).thenReturn(plan);
        when(memberRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(TestData.member("member6", "MEM-0006")));
        when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Member member = memberService.registerMember(newMemberRequest(), receptionist);

        assertThat(member.getMemberCode()).isEqualTo("MEM-0007");
        assertThat(member.getUser().getUsername()).isEqualTo("newplayer");
        assertThat(member.getUser().getRole()).isEqualTo(Role.MEMBER);
        assertThat(member.getUser().isActive()).isTrue();
        assertThat(member.getPlan()).isSameAs(plan);
        assertThat(member.getJoinDate()).isEqualTo(LocalDate.now());
        verify(userService).checkUsernameIsFree("newplayer");
    }

    @Test
    void registerMember_asMember_throwsUnauthorized() {
        AppUser member = TestData.user("member1", Role.MEMBER);

        assertThrows(UnauthorizedActionException.class,
                () -> memberService.registerMember(newMemberRequest(), member));

        verify(memberRepository, never()).save(any());
    }

    // ---------- who can see members ----------

    @Test
    void getMember_withUnknownId_throwsMemberNotFound() {
        when(memberRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(MemberNotFoundException.class, () -> memberService.getMember(99L, receptionist));
    }

    // ---------- update + deactivate ----------

    // ---------- players for bookings and lessons ----------
}

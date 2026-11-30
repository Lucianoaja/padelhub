package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.CreateMemberRequest;
import com.padelhub.dto.UpdateMemberRequest;
import com.padelhub.exception.InvalidBookingException;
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
import java.util.List;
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

    @Test
    void getMember_anotherMembersProfile_throwsUnauthorized() {
        when(memberRepository.findById(2L)).thenReturn(Optional.of(TestData.member("member2", "MEM-0002")));
        AppUser member1 = TestData.user("member1", Role.MEMBER);

        assertThrows(UnauthorizedActionException.class, () -> memberService.getMember(2L, member1));
    }

    // ---------- update + deactivate ----------

    @Test
    void updateMember_asReceptionist_changesContactDetailsAndPlan() {
        Member member = TestData.member("member1");
        MembershipPlan premium = TestData.premiumPlan();
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(planService.getPlan(3L)).thenReturn(premium);
        when(memberRepository.save(member)).thenReturn(member);

        memberService.updateMember(1L,
                new UpdateMemberRequest("Lucia F.", "lucia@padelhub.test", "+34 611 222 333", 3L), receptionist);

        assertThat(member.getUser().getFullName()).isEqualTo("Lucia F.");
        assertThat(member.getPhone()).isEqualTo("+34 611 222 333");
        assertThat(member.getPlan()).isSameAs(premium);
    }

    @Test
    void deactivateMember_blocksTheLoginButKeepsTheMember() {
        Member member = TestData.member("member1");
        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

        memberService.deactivateMember(1L, receptionist);

        assertThat(member.getUser().isActive()).isFalse();
        verify(memberRepository).save(member);
        verify(memberRepository, never()).delete(any());
    }

    // ---------- players for bookings and lessons ----------

    @Test
    void findPlayers_sameMemberTwice_throwsInvalidBooking() {
        assertThrows(InvalidBookingException.class, () -> memberService.findPlayers(List.of(1L, 2L, 1L)));

        verify(memberRepository, never()).findById(any());
    }

    @Test
    void findPlayers_deactivatedMember_throwsInvalidBooking() {
        Member inactive = TestData.member("member3", "MEM-0003");
        inactive.getUser().setActive(false);
        when(memberRepository.findById(1L)).thenReturn(Optional.of(TestData.member("member1")));
        when(memberRepository.findById(3L)).thenReturn(Optional.of(inactive));

        assertThrows(InvalidBookingException.class, () -> memberService.findPlayers(List.of(1L, 3L)));
    }

    @Test
    void findPlayerByCode_memberTypesFriendsCodeInLowerCase_findsTheFriend() {
        Member friend = TestData.member("member2", "MEM-0002");
        when(memberRepository.findByMemberCode("MEM-0002")).thenReturn(Optional.of(friend));
        AppUser member1 = TestData.user("member1", Role.MEMBER);

        Member found = memberService.findPlayerByCode(" mem-0002 ", member1);

        assertThat(found).isSameAs(friend);
    }

    @Test
    void findPlayerByCode_unknownCode_throwsMemberNotFound() {
        when(memberRepository.findByMemberCode("MEM-0099")).thenReturn(Optional.empty());
        AppUser member1 = TestData.user("member1", Role.MEMBER);

        MemberNotFoundException error = assertThrows(MemberNotFoundException.class,
                () -> memberService.findPlayerByCode("MEM-0099", member1));

        assertThat(error.getMessage()).isEqualTo("There is no member with code 'MEM-0099'");
    }

    @Test
    void generateNextMemberCode_noMembersYet_startsAtOne() {
        when(memberRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());

        assertThat(memberService.generateNextMemberCode()).isEqualTo("MEM-0001");
    }
}

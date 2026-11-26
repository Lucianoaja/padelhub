package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.exception.SlotHeldException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Court;
import com.padelhub.model.Role;
import com.padelhub.model.SlotHold;
import com.padelhub.repository.SlotHoldRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SlotHoldServiceTest {

    @Mock
    private SlotHoldRepository slotHoldRepository;

    @InjectMocks
    private SlotHoldService slotHoldService;

    private final Court court = TestData.indoorCourt();
    private final LocalDateTime start = TestData.slot(1, 18, 30);
    private final AppUser member1 = TestData.user("member1", Role.MEMBER);
    private final AppUser member2 = TestData.user("member2", Role.MEMBER);

    @Test
    void holdSlot_freeSlot_createsHoldThatExpiresInFiveMinutes() {
        when(slotHoldRepository.findByCourtAndStartTime(court, start)).thenReturn(Optional.empty());
        when(slotHoldRepository.save(any(SlotHold.class))).thenAnswer(invocation -> invocation.getArgument(0));
        LocalDateTime before = LocalDateTime.now();

        SlotHold hold = slotHoldService.holdSlot(court, start, member1);

        assertThat(hold.isHeldBy(member1)).isTrue();
        assertThat(hold.getCourt()).isSameAs(court);
        assertThat(hold.getStartTime()).isEqualTo(start);
        // the expiry is rounded down to whole seconds
        assertThat(hold.getExpiresAt())
                .isBetween(before.plusMinutes(5).withNano(0), LocalDateTime.now().plusMinutes(5));
        assertThat(hold.getExpiresAt().getNano()).isZero();
    }

    @Test
    void holdSlot_heldByAnotherUser_throwsSlotHeld() {
        SlotHold othersHold = new SlotHold(court, start, member2, LocalDateTime.now().plusMinutes(3));
        when(slotHoldRepository.findByCourtAndStartTime(court, start)).thenReturn(Optional.of(othersHold));

        SlotHeldException error = assertThrows(SlotHeldException.class,
                () -> slotHoldService.holdSlot(court, start, member1));

        assertThat(error.getMessage()).contains("is being booked by another user until");
        verify(slotHoldRepository, never()).save(any());
    }

    @Test
    void holdSlot_deletesExpiredHoldsBeforeLookingForOne() {
        when(slotHoldRepository.findByCourtAndStartTime(court, start)).thenReturn(Optional.empty());
        when(slotHoldRepository.save(any(SlotHold.class))).thenAnswer(invocation -> invocation.getArgument(0));

        slotHoldService.holdSlot(court, start, member1);

        // Expired holds must be gone first, otherwise an old hold could still block the slot
        InOrder order = inOrder(slotHoldRepository);
        order.verify(slotHoldRepository).deleteExpiredHolds(any(LocalDateTime.class));
        order.verify(slotHoldRepository).findByCourtAndStartTime(court, start);
        order.verify(slotHoldRepository).save(any(SlotHold.class));
    }

    @Test
    void releaseHold_deletesTheHold() {
        SlotHold hold = new SlotHold(court, start, member1, LocalDateTime.now().plusMinutes(5));

        slotHoldService.releaseHold(hold);

        verify(slotHoldRepository).delete(hold);
    }
}

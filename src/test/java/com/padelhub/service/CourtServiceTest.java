package com.padelhub.service;

import com.padelhub.TestData;
import com.padelhub.dto.CreateCourtRequest;
import com.padelhub.dto.UpdateCourtRequest;
import com.padelhub.exception.CourtNotFoundException;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.InvalidCourtStatusException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.Court;
import com.padelhub.model.CourtStatus;
import com.padelhub.model.CourtType;
import com.padelhub.model.OutdoorCourt;
import com.padelhub.model.Role;
import com.padelhub.repository.CourtRepository;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourtServiceTest {

    @Mock
    private CourtRepository courtRepository;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private CourtService courtService;

    private final AppUser manager = TestData.user("manager", Role.MANAGER);
    private final AppUser receptionist = TestData.user("reception", Role.RECEPTIONIST);

    // ---------- create ----------

    @Test
    void createCourt_outdoor_buildsAnOutdoorCourtAndAuditsIt() {
        CreateCourtRequest request = new CreateCourtRequest("Outdoor 3", CourtType.OUTDOOR, new BigDecimal("24.00"));
        when(courtRepository.save(any(Court.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Court court = courtService.createCourt(request, manager);

        assertThat(court).isInstanceOf(OutdoorCourt.class);
        assertThat(court.isAffectedByWeather()).isTrue();
        verify(auditService).record(eq(manager), eq(AuditAction.COURT_CREATED), any(), eq(null), anyString());
    }

    @Test
    void createCourt_nameAlreadyUsed_throwsDuplicateValueAndSavesNothing() {
        CreateCourtRequest request = new CreateCourtRequest("Indoor 1", CourtType.INDOOR, new BigDecimal("24.00"));
        when(courtRepository.existsByName("Indoor 1")).thenReturn(true);

        assertThrows(DuplicateValueException.class, () -> courtService.createCourt(request, manager));

        verify(courtRepository, never()).save(any());
    }

    @Test
    void createCourt_asReceptionist_throwsUnauthorized() {
        CreateCourtRequest request = new CreateCourtRequest("Indoor 9", CourtType.INDOOR, new BigDecimal("24.00"));

        assertThrows(UnauthorizedActionException.class, () -> courtService.createCourt(request, receptionist));
    }

    // ---------- prices ----------

    @Test
    void updateCourt_newPrice_isAuditedWithOldAndNewValue() {
        Court court = TestData.indoorCourt();
        when(courtRepository.findById(1L)).thenReturn(Optional.of(court));
        when(courtRepository.save(court)).thenReturn(court);

        courtService.updateCourt(1L, new UpdateCourtRequest("Indoor 1", new BigDecimal("28.00")), manager);

        assertThat(court.getBasePricePerSlot()).isEqualByComparingTo("28.00");
        verify(auditService).record(manager, AuditAction.COURT_PRICE_CHANGED, null, "24.00", "28.00");
    }

    @Test
    void updateCourt_onlyNewName_isNotAudited() {
        Court court = TestData.indoorCourt();
        when(courtRepository.findById(1L)).thenReturn(Optional.of(court));
        when(courtRepository.save(court)).thenReturn(court);

        courtService.updateCourt(1L, new UpdateCourtRequest("Centre Court", new BigDecimal("24.00")), manager);

        assertThat(court.getName()).isEqualTo("Centre Court");
        verifyNoInteractions(auditService);
    }

    // ---------- status ----------

    @Test
    void changeStatus_outdoorCourtClosedForWeather_isSaved() {
        Court court = TestData.outdoorCourt();
        when(courtRepository.findById(5L)).thenReturn(Optional.of(court));
        when(courtRepository.save(court)).thenReturn(court);

        courtService.changeStatus(5L, CourtStatus.CLOSED_WEATHER, receptionist);

        assertThat(court.getStatus()).isEqualTo(CourtStatus.CLOSED_WEATHER);
    }

    @Test
    void changeStatus_indoorCourtClosedForWeather_throwsInvalidCourtStatus() {
        when(courtRepository.findById(1L)).thenReturn(Optional.of(TestData.indoorCourt()));

        assertThrows(InvalidCourtStatusException.class,
                () -> courtService.changeStatus(1L, CourtStatus.CLOSED_WEATHER, receptionist));

        verify(courtRepository, never()).save(any());
    }

    @Test
    void getCourt_withUnknownId_throwsCourtNotFound() {
        when(courtRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(CourtNotFoundException.class, () -> courtService.getCourt(99L));
    }
}

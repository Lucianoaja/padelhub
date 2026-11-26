package com.padelhub.service;

import com.padelhub.dto.CreateCourtRequest;
import com.padelhub.dto.UpdateCourtRequest;
import com.padelhub.exception.CourtNotFoundException;
import com.padelhub.exception.DuplicateValueException;
import com.padelhub.exception.InvalidCourtStatusException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.Court;
import com.padelhub.model.CourtStatus;
import com.padelhub.model.IndoorCourt;
import com.padelhub.model.OutdoorCourt;
import com.padelhub.model.Role;
import com.padelhub.repository.CourtRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Courts. Anyone can see them. The MANAGER creates courts and sets prices (finance);
 * the RECEPTIONIST or MANAGER can put a court in maintenance or close it for weather.
 * Courts are never deleted because old reservations point to them; use MAINTENANCE instead.
 * New courts and price changes are written to the audit log.
 */
@Service
public class CourtService {

    private final CourtRepository courtRepository;
    private final AuditService auditService;

    public CourtService(CourtRepository courtRepository, AuditService auditService) {
        this.courtRepository = courtRepository;
        this.auditService = auditService;
    }

    public List<Court> getAllCourts() {
        return courtRepository.findAll();
    }

    public Court getCourt(Long id) {
        return courtRepository.findById(id)
                .orElseThrow(() -> new CourtNotFoundException("Court " + id + " not found"));
    }

    @Transactional
    public Court createCourt(CreateCourtRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "create courts", Role.MANAGER);
        checkNameIsFree(request.name());

        Court court = switch (request.type()) {
            case INDOOR -> new IndoorCourt(request.name(), request.basePricePerSlot());
            case OUTDOOR -> new OutdoorCourt(request.name(), request.basePricePerSlot());
        };
        Court saved = courtRepository.save(court);
        auditService.record(currentUser, AuditAction.COURT_CREATED, saved.getId(), null,
                saved.getName() + " (" + saved.getType() + "): " + saved.getBasePricePerSlot() + " per slot");
        return saved;
    }

    @Transactional
    public Court updateCourt(Long id, UpdateCourtRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "change court names or prices", Role.MANAGER);
        Court court = getCourt(id);
        if (!court.getName().equals(request.name())) {
            checkNameIsFree(request.name());
        }

        BigDecimal oldPrice = court.getBasePricePerSlot();
        court.setName(request.name());
        court.setBasePricePerSlot(request.basePricePerSlot());
        Court saved = courtRepository.save(court);
        // Only the price is money; a new name alone is not audited
        if (oldPrice.compareTo(saved.getBasePricePerSlot()) != 0) {
            auditService.record(currentUser, AuditAction.COURT_PRICE_CHANGED, saved.getId(),
                    oldPrice.toPlainString(), saved.getBasePricePerSlot().toPlainString());
        }
        return saved;
    }

    @Transactional
    public Court changeStatus(Long id, CourtStatus newStatus, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "change court status", Role.RECEPTIONIST, Role.MANAGER);
        Court court = getCourt(id);
        // Each court type answers this itself (polymorphism): only outdoor courts are affected by weather
        if (newStatus == CourtStatus.CLOSED_WEATHER && !court.isAffectedByWeather()) {
            throw new InvalidCourtStatusException("Court '" + court.getName()
                    + "' is indoor and cannot be closed for weather");
        }

        court.setStatus(newStatus);
        return courtRepository.save(court);
    }

    private void checkNameIsFree(String name) {
        if (courtRepository.existsByName(name)) {
            throw new DuplicateValueException("A court called '" + name + "' already exists");
        }
    }
}

package com.padelhub.service;

import com.padelhub.dto.CreateCoachRequest;
import com.padelhub.exception.CoachNotFoundException;
import com.padelhub.exception.InvalidBookingException;
import com.padelhub.model.AppUser;
import com.padelhub.model.Coach;
import com.padelhub.model.Role;
import com.padelhub.repository.CoachRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Coaches. Anyone can see them, with the level and hourly rate that lesson prices are based on.
 * The ADMIN registers new coaches, because that creates a login with the COACH role.
 */
@Service
public class CoachService {

    private final CoachRepository coachRepository;
    private final AppUserService userService;

    public CoachService(CoachRepository coachRepository, AppUserService userService) {
        this.coachRepository = coachRepository;
        this.userService = userService;
    }

    public List<Coach> getAllCoaches() {
        return coachRepository.findAll();
    }

    public Coach getCoach(Long id) {
        return coachRepository.findById(id)
                .orElseThrow(() -> new CoachNotFoundException("Coach " + id + " not found"));
    }

    /** The coach profile of the user who is acting, e.g. for a coach's own payouts. */
    public Coach getMyProfile(AppUser currentUser) {
        return coachRepository.findByUserUsername(currentUser.getUsername())
                .orElseThrow(() -> new CoachNotFoundException("User '" + currentUser.getUsername()
                        + "' has no coach profile"));
    }

    /** A coach who is going to teach a new lesson. A deactivated coach cannot get new lessons. */
    public Coach findActiveCoach(Long id) {
        Coach coach = getCoach(id);
        if (!coach.getUser().isActive()) {
            throw new InvalidBookingException("Coach " + coach.getUser().getFullName()
                    + " is deactivated and cannot teach new lessons");
        }
        return coach;
    }

    /** Creates the COACH login and the coach profile together (the login is saved by cascade). */
    @Transactional
    public Coach registerCoach(CreateCoachRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "register coaches", Role.ADMIN);
        userService.checkUsernameIsFree(request.username());

        AppUser login = new AppUser(request.username(), request.password(), request.fullName(),
                request.email(), Role.COACH);
        return coachRepository.save(new Coach(login, request.level(), request.hourlyRate()));
    }
}

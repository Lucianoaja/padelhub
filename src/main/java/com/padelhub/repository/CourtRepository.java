package com.padelhub.repository;

import com.padelhub.model.Court;
import com.padelhub.model.CourtStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Returns IndoorCourt or OutdoorCourt objects: Hibernate reads the court_type column to pick the class.
 */
public interface CourtRepository extends JpaRepository<Court, Long> {

    List<Court> findByStatus(CourtStatus status);

    boolean existsByName(String name);
}

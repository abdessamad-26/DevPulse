package com.devpulse.repository;

import com.devpulse.entity.IncidentActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidentActivityRepository extends JpaRepository<IncidentActivity, Long> {
    List<IncidentActivity> findByIncident_IdOrderByCreatedAtAscIdAsc(Long incidentId);
}

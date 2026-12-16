package com.devpulse.controller;

import com.devpulse.dto.IncidentCreateRequest;
import com.devpulse.dto.IncidentActivityResponse;
import com.devpulse.dto.IncidentAssignmentRequest;
import com.devpulse.dto.IncidentCommentRequest;
import com.devpulse.dto.IncidentDeploymentCorrelationResponse;
import com.devpulse.dto.IncidentUpdateRequest;
import com.devpulse.dto.IncidentResponse;
import com.devpulse.dto.PageResponse;
import com.devpulse.entity.Incident;
import com.devpulse.service.IncidentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Manual/administrative incident endpoints. Automated incident creation
 * (from the AI/anomaly-detection pipeline) will reuse {@link IncidentService}
 * directly once that pipeline exists - see docs/architecture.md#16.
 */
@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> create(@Valid @RequestBody IncidentCreateRequest request, Authentication authentication) {
        Incident incident = incidentService.createIncident(authentication, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.from(incident));
    }

    @GetMapping
    public ResponseEntity<PageResponse<IncidentResponse>> listForProject(
            @RequestParam Long projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return ResponseEntity.ok(PageResponse.from(
                incidentService.listIncidentsForProject(projectId, authentication, page, size).map(IncidentResponse::from)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidentResponse> get(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(IncidentResponse.from(incidentService.getIncident(id, authentication)));
    }

    @GetMapping("/{id}/activity")
    public ResponseEntity<List<IncidentActivityResponse>> activity(
            @PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(incidentService.listActivity(id, authentication).stream()
                .map(IncidentActivityResponse::from)
                .toList());
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<IncidentActivityResponse> addComment(
            @PathVariable Long id,
            @Valid @RequestBody IncidentCommentRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                IncidentActivityResponse.from(incidentService.addComment(id, authentication, request.getComment())));
    }

    @PutMapping("/{id}/assignee")
    public ResponseEntity<IncidentResponse> assign(
            @PathVariable Long id,
            @Valid @RequestBody IncidentAssignmentRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(IncidentResponse.from(
                incidentService.assignIncident(id, authentication, request.getAssigneeUserId())));
    }

    @DeleteMapping("/{id}/assignee")
    public ResponseEntity<IncidentResponse> unassign(
            @PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(IncidentResponse.from(incidentService.unassignIncident(id, authentication)));
    }

    @GetMapping("/{id}/correlated-deployments")
    public ResponseEntity<IncidentDeploymentCorrelationResponse> correlateDeployments(
            @PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(incidentService.correlateDeployments(id, authentication));
    }

    @PostMapping("/{id}/analyze")
    public ResponseEntity<IncidentResponse> analyze(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(IncidentResponse.from(incidentService.analyzeIncident(id, authentication)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<IncidentResponse> update(@PathVariable Long id,
                                            @Valid @RequestBody IncidentUpdateRequest request,
                                            Authentication authentication) {
        return ResponseEntity.ok(IncidentResponse.from(incidentService.updateIncident(id, authentication, request)));
    }
}

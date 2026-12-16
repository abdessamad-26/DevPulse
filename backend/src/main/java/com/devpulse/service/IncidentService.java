package com.devpulse.service;

import com.devpulse.dto.IncidentAnalysisRequest;
import com.devpulse.dto.IncidentAnalysisResponse;
import com.devpulse.dto.IncidentCreateRequest;
import com.devpulse.dto.IncidentDeploymentCorrelationResponse;
import com.devpulse.dto.DeploymentResponse;
import com.devpulse.dto.IncidentUpdateRequest;
import com.devpulse.entity.Deployment;
import com.devpulse.entity.Incident;
import com.devpulse.entity.IncidentActivity;
import com.devpulse.entity.Project;
import com.devpulse.entity.User;
import com.devpulse.entity.ServiceEntity;
import com.devpulse.exception.ApiException;
import com.devpulse.repository.IncidentRepository;
import com.devpulse.repository.IncidentActivityRepository;
import com.devpulse.repository.DeploymentRepository;
import com.devpulse.repository.ServiceRepository;
import com.devpulse.util.PageRequestSupport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class IncidentService {

    private static final Set<String> VALID_SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> VALID_STATUSES = Set.of("OPEN", "INVESTIGATING", "RESOLVED");
    private static final int DEPLOYMENT_CORRELATION_WINDOW_HOURS = 24;
    private static final int MAX_CORRELATED_DEPLOYMENTS = 10;

    private final IncidentRepository incidentRepository;
    private final IncidentActivityRepository activityRepository;
    private final DeploymentRepository deploymentRepository;
    private final ServiceRepository serviceRepository;
    private final ProjectAccessService projectAccessService;
    private final AiAnalysisService aiAnalysisService;

    public IncidentService(IncidentRepository incidentRepository,
                            IncidentActivityRepository activityRepository,
                            DeploymentRepository deploymentRepository,
                            ServiceRepository serviceRepository,
                            ProjectAccessService projectAccessService,
                            AiAnalysisService aiAnalysisService) {
        this.incidentRepository = incidentRepository;
        this.activityRepository = activityRepository;
        this.deploymentRepository = deploymentRepository;
        this.serviceRepository = serviceRepository;
        this.projectAccessService = projectAccessService;
        this.aiAnalysisService = aiAnalysisService;
    }

    @Transactional
    public Incident createIncident(Authentication authentication, IncidentCreateRequest request) {
        Project project = projectAccessService.requireWritableProject(request.getProjectId(), authentication);

        String severity = request.getSeverity().toUpperCase();
        if (!VALID_SEVERITIES.contains(severity)) {
            throw new ApiException("severity must be one of " + VALID_SEVERITIES);
        }

        ServiceEntity serviceRef = null;
        if (request.getServiceId() != null) {
            serviceRef = serviceRepository.findById(request.getServiceId())
                    .filter(s -> s.getProject().getId().equals(project.getId()))
                    .orElseThrow(() -> new ApiException("Service not found in this project", HttpStatus.NOT_FOUND));
        }

        Incident incident = new Incident();
        incident.setProject(project);
        incident.setServiceRef(serviceRef);
        incident.setServiceName(serviceRef != null ? serviceRef.getName() : request.getServiceName());
        incident.setTitle(request.getTitle());
        incident.setDescription(request.getDescription());
        incident.setSeverity(severity);
        incident.setStatus("OPEN");
        incident.setStartedAt(request.getStartedAt() != null ? request.getStartedAt() : LocalDateTime.now());

        Incident saved = incidentRepository.save(incident);
        recordActivity(saved, authentication, "CREATED", null, null, "OPEN");
        return saved;
    }

    public Page<Incident> listIncidentsForProject(Long projectId, Authentication authentication, int page, int size) {
        projectAccessService.requireAccessibleProject(projectId, authentication);
        return incidentRepository.findByProject_IdOrderByCreatedAtDescIdDesc(
                projectId, PageRequestSupport.of(page, size));
    }

    @Transactional
    public Incident updateIncident(Long incidentId, Authentication authentication, IncidentUpdateRequest request) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ApiException("Incident not found", HttpStatus.NOT_FOUND));

        if (incident.getProject() != null) {
            projectAccessService.requireWritableProject(incident.getProject().getId(), authentication);
        } else {
            projectAccessService.requireAdminForUnscopedResource(authentication);
        }

        String status = request.getStatus().toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            throw new ApiException("status must be one of " + VALID_STATUSES);
        }

        Double confidenceScore = request.getConfidenceScore();
        if (confidenceScore != null
                && (!Double.isFinite(confidenceScore) || confidenceScore < 0.0 || confidenceScore > 1.0)) {
            throw new ApiException("confidenceScore must be between 0 and 1", HttpStatus.BAD_REQUEST);
        }

        String previousStatus = incident.getStatus();
        incident.setStatus(status);
        incident.setUpdatedAt(LocalDateTime.now());
        if ("RESOLVED".equals(status)) {
            if (incident.getResolvedAt() == null) {
                incident.setResolvedAt(LocalDateTime.now());
            }
        } else {
            // Reopening an incident starts a new response cycle; do not retain
            // the previous resolution timestamp as if the incident were closed.
            incident.setResolvedAt(null);
        }
        if (request.getRootCause() != null) {
            incident.setRootCause(request.getRootCause());
        }
        if (request.getRecommendations() != null) {
            incident.setRecommendations(request.getRecommendations());
        }
        if (confidenceScore != null) {
            incident.setConfidenceScore(confidenceScore);
        }

        Incident saved = incidentRepository.save(incident);
        if (!status.equals(previousStatus)) {
            recordActivity(saved, authentication, "STATUS_CHANGED", null, previousStatus, status);
        }
        return saved;
    }

    public Incident getIncident(Long incidentId, Authentication authentication) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ApiException("Incident not found", HttpStatus.NOT_FOUND));
        if (incident.getProject() != null) {
            projectAccessService.requireAccessibleProject(incident.getProject().getId(), authentication);
        } else {
            projectAccessService.requireAdminForUnscopedResource(authentication);
        }
        return incident;
    }

    public List<IncidentActivity> listActivity(Long incidentId, Authentication authentication) {
        getIncident(incidentId, authentication);
        return activityRepository.findByIncident_IdOrderByCreatedAtAscIdAsc(incidentId);
    }

    @Transactional
    public IncidentActivity addComment(Long incidentId, Authentication authentication, String comment) {
        Incident incident = getIncident(incidentId, authentication);
        requireWritableIncident(incident, authentication);
        if (comment == null || comment.isBlank() || comment.length() > 5000) {
            throw new ApiException("Comment must contain between 1 and 5000 characters", HttpStatus.BAD_REQUEST);
        }
        return recordActivity(incident, authentication, "COMMENT", comment.trim(), null, null);
    }

    @Transactional
    public Incident assignIncident(Long incidentId, Authentication authentication, Long assigneeUserId) {
        Incident incident = getIncident(incidentId, authentication);
        requireWritableIncident(incident, authentication);
        if (incident.getProject() == null) {
            throw new ApiException("An incident must belong to a project before it can be assigned", HttpStatus.BAD_REQUEST);
        }
        User assignee = projectAccessService.requireAssignableUser(incident.getProject().getId(), assigneeUserId);
        incident.setAssignee(assignee);
        incident.setUpdatedAt(LocalDateTime.now());
        Incident saved = incidentRepository.save(incident);
        recordActivity(saved, authentication, "ASSIGNED", "Assigned to " + assignee.getEmail(), null, null);
        return saved;
    }

    @Transactional
    public Incident unassignIncident(Long incidentId, Authentication authentication) {
        Incident incident = getIncident(incidentId, authentication);
        requireWritableIncident(incident, authentication);
        if (incident.getAssignee() == null) {
            return incident;
        }
        String previousAssignee = incident.getAssignee().getEmail();
        incident.setAssignee(null);
        incident.setUpdatedAt(LocalDateTime.now());
        Incident saved = incidentRepository.save(incident);
        recordActivity(saved, authentication, "UNASSIGNED", "Unassigned " + previousAssignee, null, null);
        return saved;
    }

    private void requireWritableIncident(Incident incident, Authentication authentication) {
        if (incident.getProject() != null) {
            projectAccessService.requireWritableProject(incident.getProject().getId(), authentication);
        } else {
            projectAccessService.requireAdminForUnscopedResource(authentication);
        }
    }

    private IncidentActivity recordActivity(Incident incident, Authentication authentication,
                                            String type, String comment, String fromStatus, String toStatus) {
        IncidentActivity activity = new IncidentActivity();
        activity.setIncident(incident);
        if (authentication != null) {
            activity.setActor(projectAccessService.resolveCurrentUser(authentication));
        }
        activity.setActivityType(type);
        activity.setComment(comment);
        activity.setFromStatus(fromStatus);
        activity.setToStatus(toStatus);
        return activityRepository.save(activity);
    }

    public IncidentDeploymentCorrelationResponse correlateDeployments(
            Long incidentId, Authentication authentication) {
        Incident incident = getIncident(incidentId, authentication);
        LocalDateTime incidentTime = incident.getStartedAt() != null
                ? incident.getStartedAt()
                : incident.getDetectedAt();
        LocalDateTime windowStart = incidentTime.minusHours(DEPLOYMENT_CORRELATION_WINDOW_HOURS);

        List<DeploymentResponse> deployments = incident.getProject() == null
                ? List.of()
                : deploymentRepository.findCorrelatedDeployments(
                        incident.getProject().getId(),
                        windowStart,
                        incidentTime,
                        PageRequest.of(0, MAX_CORRELATED_DEPLOYMENTS))
                .stream()
                .map(DeploymentResponse::from)
                .toList();

        return new IncidentDeploymentCorrelationResponse(
                incident.getId(), incidentTime, windowStart, deployments);
    }

    /**
     * Runs the Python analysis service against this incident, then persists
     * root cause, recommendations and confidence. Failures are not invented:
     * if the AI service is down the caller receives an explicit error.
     */
    @Transactional
    public Incident analyzeIncident(Long incidentId, Authentication authentication) {
        Incident incident = getIncident(incidentId, authentication);
        if (incident.getProject() != null) {
            projectAccessService.requireWritableProject(incident.getProject().getId(), authentication);
        } else {
            projectAccessService.requireAdminForUnscopedResource(authentication);
        }
        String description = incident.getDescription() == null || incident.getDescription().isBlank()
                ? incident.getTitle()
                : incident.getDescription();
        IncidentAnalysisResponse analysis = aiAnalysisService.analyzeIncident(new IncidentAnalysisRequest(
                incident.getTitle(),
                description,
                incident.getSeverity(),
                incident.getServiceName(),
                List.of()
        ));
        incident.setRootCause(analysis.rootCause());
        if (analysis.recommendations() != null) {
            incident.setRecommendations(String.join("\n", analysis.recommendations()));
        }
        incident.setConfidenceScore(analysis.confidence());
        incident.setUpdatedAt(LocalDateTime.now());
        if ("OPEN".equals(incident.getStatus())) {
            incident.setStatus("INVESTIGATING");
        }
        Incident saved = incidentRepository.save(incident);
        recordActivity(saved, authentication, "AI_ANALYSIS", "AI analysis completed", null, null);
        return saved;
    }
}

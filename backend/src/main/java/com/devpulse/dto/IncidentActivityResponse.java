package com.devpulse.dto;

import com.devpulse.entity.IncidentActivity;
import java.time.LocalDateTime;

public record IncidentActivityResponse(
        Long id,
        Long incidentId,
        Long actorUserId,
        String actorEmail,
        String activityType,
        String comment,
        String fromStatus,
        String toStatus,
        LocalDateTime createdAt) {

    public static IncidentActivityResponse from(IncidentActivity activity) {
        return new IncidentActivityResponse(
                activity.getId(),
                activity.getIncident().getId(),
                activity.getActor() == null ? null : activity.getActor().getId(),
                activity.getActor() == null ? null : activity.getActor().getEmail(),
                activity.getActivityType(),
                activity.getComment(),
                activity.getFromStatus(),
                activity.getToStatus(),
                activity.getCreatedAt());
    }
}

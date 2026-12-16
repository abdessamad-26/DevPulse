package com.devpulse.dto;

import jakarta.validation.constraints.NotNull;

public class IncidentAssignmentRequest {

    @NotNull(message = "assigneeUserId is required")
    private Long assigneeUserId;

    public Long getAssigneeUserId() { return assigneeUserId; }
    public void setAssigneeUserId(Long assigneeUserId) { this.assigneeUserId = assigneeUserId; }
}

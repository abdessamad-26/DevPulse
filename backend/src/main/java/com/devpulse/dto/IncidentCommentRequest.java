package com.devpulse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class IncidentCommentRequest {

    @NotBlank(message = "Comment is required")
    @Size(max = 5000, message = "Comment must not exceed 5000 characters")
    private String comment;

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}

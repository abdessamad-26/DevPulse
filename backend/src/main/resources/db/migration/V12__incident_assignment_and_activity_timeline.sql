ALTER TABLE incidents
    ADD COLUMN assigned_to_user_id BIGINT,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD CONSTRAINT fk_incidents_assignee
        FOREIGN KEY (assigned_to_user_id) REFERENCES users(id);

CREATE INDEX idx_incidents_assignee_status
    ON incidents(assigned_to_user_id, status);

CREATE TABLE incident_activities (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    actor_user_id BIGINT,
    activity_type VARCHAR(30) NOT NULL,
    comment TEXT,
    from_status VARCHAR(50),
    to_status VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_incident_activities_incident
        FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE CASCADE,
    CONSTRAINT fk_incident_activities_actor
        FOREIGN KEY (actor_user_id) REFERENCES users(id)
);

CREATE INDEX idx_incident_activities_incident_created
    ON incident_activities(incident_id, created_at, id);

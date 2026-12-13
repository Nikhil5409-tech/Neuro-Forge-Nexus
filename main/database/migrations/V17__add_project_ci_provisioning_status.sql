ALTER TABLE projects
    ADD COLUMN ci_provisioning_status VARCHAR(24) NOT NULL DEFAULT 'NOT_CONFIGURED',
    ADD COLUMN ci_provisioning_error TEXT;

ALTER TABLE projects
    ADD CONSTRAINT chk_projects_ci_provisioning_status
        CHECK (ci_provisioning_status IN (
            'NOT_CONFIGURED',
            'PENDING',
            'CONFIGURED',
            'FAILED'
        ));

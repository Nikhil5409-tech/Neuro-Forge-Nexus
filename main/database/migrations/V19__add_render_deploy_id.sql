ALTER TABLE delivery_records
    ADD COLUMN render_deploy_id VARCHAR(100);

CREATE INDEX idx_delivery_render_deploy
    ON delivery_records (render_deploy_id)
    WHERE render_deploy_id IS NOT NULL;

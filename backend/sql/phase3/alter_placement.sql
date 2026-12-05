-- Add constraints/indexes without updating or deleting data. Existing invalid rows
-- cause failure; reconcile explicitly rather than silently normalizing them.
ALTER TABLE placement ADD CONSTRAINT IF NOT EXISTS ck_placement_intake CHECK(intake > 0);
ALTER TABLE placement_filter ADD CONSTRAINT IF NOT EXISTS ck_filter_one_dimension
 CHECK ((domain IS NOT NULL AND specialisation IS NULL) OR (domain IS NULL AND specialisation IS NOT NULL));
ALTER TABLE placement_filter ADD CONSTRAINT IF NOT EXISTS uk_filter_domain UNIQUE(placement_id,domain);
ALTER TABLE placement_filter ADD CONSTRAINT IF NOT EXISTS uk_filter_specialisation UNIQUE(placement_id,specialisation);
CREATE INDEX IF NOT EXISTS ix_placement_organisation ON placement(organisation);
CREATE INDEX IF NOT EXISTS ix_filter_placement ON placement_filter(placement_id);
CREATE INDEX IF NOT EXISTS ix_filter_domain ON placement_filter(domain);
CREATE INDEX IF NOT EXISTS ix_filter_specialisation ON placement_filter(specialisation);

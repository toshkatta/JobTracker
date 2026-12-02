ALTER TABLE job_applications
  ADD COLUMN created_at TIMESTAMPTZ,
  ADD COLUMN updated_at TIMESTAMPTZ;

-- Existing job applications get the moment they were created, which their UUIDv7 id records.
UPDATE job_applications
SET created_at = uuid_extract_timestamp(id),
    updated_at = uuid_extract_timestamp(id);

ALTER TABLE job_applications
  ALTER COLUMN created_at SET NOT NULL,
  ALTER COLUMN updated_at SET NOT NULL;

ALTER TABLE notes
  ADD COLUMN updated_at TIMESTAMPTZ;

UPDATE notes
SET updated_at = created_at;

ALTER TABLE notes
  ALTER COLUMN updated_at SET NOT NULL;

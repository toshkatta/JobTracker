ALTER TABLE job_applications
  ADD COLUMN applied_on TIMESTAMPTZ;

-- Existing rows get the moment they were created, which their UUIDv7 id records.
UPDATE job_applications
SET applied_on = uuid_extract_timestamp(id);

ALTER TABLE job_applications
  ALTER COLUMN applied_on SET NOT NULL;

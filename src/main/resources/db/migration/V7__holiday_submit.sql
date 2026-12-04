ALTER TABLE holiday_choices ADD COLUMN submitted BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE holiday_choices SET submitted = TRUE WHERE leave_request_id IS NOT NULL;
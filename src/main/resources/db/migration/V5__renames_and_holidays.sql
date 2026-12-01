UPDATE leave_types SET name = 'Medical Reason' WHERE name = 'Sick';
UPDATE leave_types SET name = 'Paid Off' WHERE name = 'Casual';

CREATE TABLE government_holidays (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    holiday_date DATE NOT NULL UNIQUE
);

-- sample dates: replace with the official holiday list
INSERT INTO government_holidays (name, holiday_date) VALUES
 ('Republic Day', '2026-01-26'), ('Holi', '2026-03-04'), ('Good Friday', '2026-04-03'),
 ('Dr. Ambedkar Jayanti', '2026-04-14'), ('Maharashtra Day', '2026-05-01'),
 ('Independence Day', '2026-08-15'), ('Gandhi Jayanti', '2026-10-02'),
 ('Dussehra', '2026-10-20'), ('Diwali', '2026-11-08'), ('Christmas', '2026-12-25'),
 ('Republic Day', '2027-01-26'), ('Holi', '2027-03-22'), ('Good Friday', '2027-03-26'),
 ('Dr. Ambedkar Jayanti', '2027-04-14'), ('Maharashtra Day', '2027-05-01'),
 ('Independence Day', '2027-08-15'), ('Gandhi Jayanti', '2027-10-02'),
 ('Dussehra', '2027-10-09'), ('Diwali', '2027-10-29'), ('Christmas', '2027-12-25');

CREATE TABLE holiday_choices (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL REFERENCES employees(id),
    holiday_id BIGINT NOT NULL REFERENCES government_holidays(id),
    availed BOOLEAN NOT NULL,
    leave_request_id BIGINT REFERENCES leave_requests(id) ON DELETE SET NULL,
    CONSTRAINT uq_holiday_choice UNIQUE (employee_id, holiday_id)
);
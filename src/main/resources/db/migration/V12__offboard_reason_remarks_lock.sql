ALTER TABLE employees ADD COLUMN offboard_reason VARCHAR(100);
ALTER TABLE employees ADD COLUMN remarks_submitted BOOLEAN NOT NULL DEFAULT FALSE;

INSERT INTO reason_options (kind, category, label, sort_order) VALUES
 ('OFFBOARD', NULL, 'Resignation', 1),
 ('OFFBOARD', NULL, 'End of contract', 2),
 ('OFFBOARD', NULL, 'Termination', 3),
 ('OFFBOARD', NULL, 'Retirement', 4),
 ('OFFBOARD', NULL, 'Absconding', 5);

UPDATE employees SET offboard_reason = 'Not recorded' WHERE active = FALSE;
CREATE TABLE reason_options (
    id BIGSERIAL PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    category VARCHAR(50),
    label VARCHAR(100) NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    sort_order INT NOT NULL DEFAULT 1000
);

CREATE UNIQUE INDEX uq_reason_option
    ON reason_options (kind, (COALESCE(category, '')), (lower(label)));

INSERT INTO reason_options (kind, category, label, sort_order) VALUES
 ('APPROVE', NULL, 'Work is covered', 1),
 ('APPROVE', NULL, 'Within leave policy', 2),
 ('APPROVE', NULL, 'Genuine reason', 3),
 ('APPROVE', NULL, 'Team capacity available', 4),
 ('REJECT', NULL, 'Project deadline', 1),
 ('REJECT', NULL, 'Not enough team coverage', 2),
 ('REJECT', NULL, 'Too many people on leave', 3),
 ('REJECT', NULL, 'Not enough notice', 4),
 ('REJECT', NULL, 'Reason not valid', 5),
 ('HR_APPROVE', NULL, 'Long leave is within company policy', 1),
 ('HR_APPROVE', NULL, 'Team has planned for the absence', 2),
 ('HR_REJECT', NULL, 'Long absence not suitable at this time', 1),
 ('HR_REJECT', NULL, 'Not enough notice for a long leave', 2),
 ('HR_REJECT', NULL, 'Business requirement', 3),
 ('HR_REJECT', NULL, 'Disagree with the manager''s approval', 4),
 ('REQUEST', 'Paid Off', 'Family function', 1),
 ('REQUEST', 'Paid Off', 'Personal work', 2),
 ('REQUEST', 'Paid Off', 'Travel', 3),
 ('REQUEST', 'Medical Reason', 'Fever', 1),
 ('REQUEST', 'Medical Reason', 'Doctor appointment', 2),
 ('REQUEST', 'Medical Reason', 'Surgery or treatment', 3),
 ('REQUEST', 'Medical Reason', 'Medical checkup', 4),
 ('REQUEST', 'Loss of Pay', 'Personal emergency', 1),
 ('REQUEST', 'Loss of Pay', 'Family function', 2),
 ('REQUEST', 'Loss of Pay', 'Extended travel', 3);
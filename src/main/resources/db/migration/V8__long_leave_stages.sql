ALTER TABLE leave_requests ADD COLUMN manager_approved BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE leave_requests ADD COLUMN manager_reason VARCHAR(300);

-- long leaves of people without a manager (managers, HR) go straight to HR
UPDATE leave_requests lr SET manager_approved = TRUE
FROM employees e
WHERE e.id = lr.employee_id AND e.manager_id IS NULL AND lr.hr_only = TRUE;
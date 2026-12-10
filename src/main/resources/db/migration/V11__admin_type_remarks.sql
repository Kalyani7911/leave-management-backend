ALTER TABLE employees DROP CONSTRAINT IF EXISTS employees_role_check;
ALTER TABLE employees ADD CONSTRAINT employees_role_check
    CHECK (role IN ('EMPLOYEE', 'MANAGER', 'HR', 'ADMIN'));

ALTER TABLE employees ADD COLUMN employee_type VARCHAR(20) NOT NULL DEFAULT 'PERMANENT';
ALTER TABLE employees ADD COLUMN joining_date DATE NOT NULL DEFAULT CURRENT_DATE;
UPDATE employees SET joining_date = DATE '2024-04-01';

INSERT INTO reason_options (kind, category, label, sort_order) VALUES
 ('REMARK', NULL, 'Joined with referral', 1),
 ('REMARK', NULL, 'Consider for rehiring', 2),
 ('REMARK', NULL, 'Rehiring flag', 3),
 ('REMARK', NULL, 'Insurance applicable', 4);

CREATE TABLE employee_remarks (
    employee_id BIGINT NOT NULL REFERENCES employees(id),
    option_id BIGINT NOT NULL REFERENCES reason_options(id),
    PRIMARY KEY (employee_id, option_id)
);

-- demo admin: sign in with ADM001 and the same demo password
INSERT INTO employees (name, email, role, department_id, manager_id, employee_code,
                       password_hash, active, employee_type, joining_date)
SELECT 'Sanjay Mehta', 'sanjay.mehta@example.com', 'ADMIN', d.id, NULL, 'ADM001',
       '$2b$10$v.sQJkJGuMHqdt6benvOHe80mfw6pjZkPQWg9tSuK5UYIG2ilE.26', TRUE, 'PERMANENT',
       DATE '2024-01-01'
FROM departments d WHERE d.name = 'Human Resources';
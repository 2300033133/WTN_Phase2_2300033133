-- ============================================================
-- Seed data for Employee Payroll Management System
-- Demo accounts are not seeded; approved accounts must already exist.
-- ============================================================

-- ---------------------------------------------------------
-- Departments
-- ---------------------------------------------------------
INSERT INTO departments (id, name, description, created_at)
SELECT 1, 'Engineering', 'Product engineering and platform teams', NOW()
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE id = 1 OR name = 'Engineering');

INSERT INTO departments (id, name, description, created_at)
SELECT 2, 'Human Resources', 'HR, recruitment and employee relations', NOW()
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE id = 2 OR name = 'Human Resources');

INSERT INTO departments (id, name, description, created_at)
SELECT 3, 'Finance', 'Accounting, payroll and financial planning', NOW()
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE id = 3 OR name = 'Finance');

-- ---------------------------------------------------------
-- Employees
-- ---------------------------------------------------------
INSERT INTO employees (id, employee_code, first_name, last_name, email, phone, designation,
                        department_id, date_of_joining, basic_salary, hra, allowances, status, address,
                        created_at, updated_at)
SELECT 1, 'EMP-1001', 'Anurag', 'Kumar', 'anurag.kumar@payroll.local', '9999900001', 'Engineering Manager',
       1, '2022-01-10', 90000.00, 20000.00, 10000.00, 'ACTIVE', 'Bengaluru, India', NOW(), NOW()
WHERE EXISTS (SELECT 1 FROM departments WHERE id = 1 AND name = 'Engineering')
  AND NOT EXISTS (
      SELECT 1 FROM employees
      WHERE id = 1 OR employee_code = 'EMP-1001' OR email = 'anurag.kumar@payroll.local'
  );

INSERT INTO employees (id, employee_code, first_name, last_name, email, phone, designation,
                        department_id, date_of_joining, basic_salary, hra, allowances, status, address,
                        created_at, updated_at)
SELECT 2, 'EMP-1002', 'Priya', 'Sharma', 'priya.sharma@payroll.local', '9999900002', 'HR Executive',
       2, '2023-03-15', 55000.00, 12000.00, 5000.00, 'ACTIVE', 'Pune, India', NOW(), NOW()
WHERE EXISTS (SELECT 1 FROM departments WHERE id = 2 AND name = 'Human Resources')
  AND NOT EXISTS (
      SELECT 1 FROM employees
      WHERE id = 2 OR employee_code = 'EMP-1002' OR email = 'priya.sharma@payroll.local'
  );

INSERT INTO employees (id, employee_code, first_name, last_name, email, phone, designation,
                        department_id, date_of_joining, basic_salary, hra, allowances, status, address,
                        created_at, updated_at)
SELECT 3, 'EMP-1003', 'John', 'Doe', 'john.doe@payroll.local', '9999900003', 'Software Engineer',
       1, '2023-07-01', 65000.00, 15000.00, 6000.00, 'ACTIVE', 'Hyderabad, India', NOW(), NOW()
WHERE EXISTS (SELECT 1 FROM departments WHERE id = 1 AND name = 'Engineering')
  AND NOT EXISTS (
      SELECT 1 FROM employees
      WHERE id = 3 OR employee_code = 'EMP-1003' OR email = 'john.doe@payroll.local'
  );

-- ---------------------------------------------------------
-- Sample data is only attached to the seeded employee when that exact identity exists.
-- ---------------------------------------------------------

-- ---------------------------------------------------------
-- Sample attendance (fixed dates keep initialization idempotent across days)
-- ---------------------------------------------------------
INSERT INTO attendance (employee_id, attendance_date, check_in_time, check_out_time, status)
SELECT 3, '2023-07-02', '2023-07-02 09:00:00', '2023-07-02 18:00:00', 'PRESENT'
WHERE EXISTS (
    SELECT 1 FROM employees
    WHERE id = 3 AND employee_code = 'EMP-1003' AND email = 'john.doe@payroll.local'
)
AND NOT EXISTS (
    SELECT 1 FROM attendance WHERE employee_id = 3 AND attendance_date = '2023-07-02'
);

INSERT INTO attendance (employee_id, attendance_date, check_in_time, check_out_time, status)
SELECT 3, '2023-07-03', '2023-07-03 09:00:00', '2023-07-03 17:00:00', 'PRESENT'
WHERE EXISTS (
    SELECT 1 FROM employees
    WHERE id = 3 AND employee_code = 'EMP-1003' AND email = 'john.doe@payroll.local'
)
AND NOT EXISTS (
    SELECT 1 FROM attendance WHERE employee_id = 3 AND attendance_date = '2023-07-03'
);

-- ---------------------------------------------------------
-- Sample leave request
-- ---------------------------------------------------------
INSERT INTO leave_requests (employee_id, start_date, end_date, reason, status, created_at)
SELECT 3, CURDATE() + INTERVAL '5' DAY, CURDATE() + INTERVAL '6' DAY, 'Family function', 'PENDING', NOW()
WHERE EXISTS (
    SELECT 1 FROM employees
    WHERE id = 3 AND employee_code = 'EMP-1003' AND email = 'john.doe@payroll.local'
)
AND NOT EXISTS (
    SELECT 1 FROM leave_requests WHERE employee_id = 3 AND reason = 'Family function'
);

## REST API test cases
| Request | Expected for the monolith |
|---|---|
| GET /students | 200 and a list |
| GET /students/{unknown id} | 404 |
| POST /students with blank name | 400 |
| DELETE /students/{existing id} | 200 |

## Exception to debug: "Communications link failure"
Check that MySQL is running, then the URL, port, username and password.

## Sample SQL (check table and column names with DESCRIBE first)
SELECT * FROM student WHERE department = 'CSE';
SELECT department, AVG(marks) FROM student GROUP BY department;

## Possible improvements
Custom exceptions, a maximum of 100 for marks, and service and MockMvc tests.

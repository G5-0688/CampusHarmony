# CampusHarmony Java walkthrough

[Start the web application](../README.md#15-how-to-launch-the-entire-application) to work with the database. For the console examples, open [RUN_JAVA_DEMO.bat](RUN_JAVA_DEMO.bat) on Windows, or run these commands from the backend directory with JDK 17 or later.

```sh
javac -encoding UTF-8 --release 17 -d target/console -sourcepath src/main/java src/main/java/com/campusharmony/demo/CampusHarmonyJavaDemo.java
java -cp target/console com.campusharmony.demo.CampusHarmonyJavaDemo
```

The console program uses seven sample students. Four meet the 75% threshold and three fall below it. The thread simulation processes six batches of 100 sample entries. Present and absent counts vary, but they must add up to 600. This example runs without Spring or MySQL and leaves application data untouched.

## Follow a teacher marking attendance

1. [AuthController.login](src/main/java/com/campusharmony/controller/AuthController.java) checks the password hash and stores an Identity object in the session. [CorsConfig.preHandle](src/main/java/com/campusharmony/config/CorsConfig.java) checks the session, the allowed roles and the request header for writes.
2. A teacher chooses an offering, which links one course, section, term and teacher. One lecture is a dated session for that offering. Each enrolled student has an enrollment ID.
3. [AcademicController.submit](src/main/java/com/campusharmony/controller/AcademicController.java) accepts a POST for the lecture. Spring converts the JSON body to [Submission](src/main/java/com/campusharmony/dto/AcademicRequests.java). The teacher identity comes from the server session.
4. [AcademicService.saveAttendance](src/main/java/com/campusharmony/service/AcademicService.java) checks that the teacher owns the lecture, that the date is valid and that this is the first submission. Its checkRoster method builds a HashMap from enrollment ID to Present or Absent. A duplicate ID, missing record or unknown ID stops the submission.
5. [Database.update](src/main/java/com/campusharmony/dao/Database.java) binds each value to a question mark in a PreparedStatement. It inserts the attendance rows and the service marks the session complete. The transaction rolls back on failure.
6. The student sees results for their own student ID. A later correction uses PUT. Unchanged records are skipped and changed records receive an audit entry.

**Try it on a test database.** Mark a student present twice and absent once. The report shows 66.67%. Attending the next lecture makes it 3 out of 4, exactly 75%. A duplicate initial submission returns HTTP 409. A student attempting to mark attendance receives HTTP 403.

## Where the Java concepts appear

| Concept | Example | What to look for |
|---|---|---|
| Classes, constructors and inheritance | [Student](src/main/java/com/campusharmony/entity/Student.java) | Private fields and getters store student data. BaseEntity supplies timestamps. |
| Lists and loops | [StudentService](src/main/java/com/campusharmony/service/StudentService.java) | getStudents filters by department, semester and search text in one loop. |
| JDBC and object mapping | [StudentDao](src/main/java/com/campusharmony/dao/StudentDao.java) | readStudent uses typed getters. Database.select advances the ResultSet with next() and closes it with try-with-resources. |
| Interfaces and generics | [Database](src/main/java/com/campusharmony/dao/Database.java) | RowReader defines how to read a row. The StudentDao method reference builds a Student, so select returns a list of students. |
| Sets and validation | [AcademicMarksController](src/main/java/com/campusharmony/controller/AcademicMarksController.java) | A HashSet detects repeated enrollment IDs. A score above the assessment maximum is rejected. |
| Sorting and reporting | [AttendanceAnalyticsService](src/main/java/com/campusharmony/service/AttendanceAnalyticsService.java) | TreeMap keeps group names sorted. A stream filters and sorts defaulters by attendance. |
| Percentage and shortfall | [AttendanceReport](src/main/java/com/campusharmony/service/AttendanceReport.java) | Unmarked courses do not lower the average. A missed class makes 100% impossible, represented by -1. |
| Transactions | [JdbcTransactionDemo](src/main/java/com/campusharmony/demo/JdbcTransactionDemo.java) | One connection writes three related rows. A simulated failure triggers rollback before commit. |
| Checked exceptions and CSV | [CsvReportHandler](src/main/java/com/campusharmony/demo/CsvReportHandler.java) | Buffered readers and writers process text. Invalid numeric fields raise CsvParseException. |
| Threads and synchronization | [AttendanceProcessingDemo](src/main/java/com/campusharmony/demo/AttendanceProcessingDemo.java) | A Runnable counts one batch at a time. synchronized protects shared totals. join waits for workers to finish. |

The web app uses Spring Boot for HTTP, JSON, validation, connection management and transactions. MySQL provides tables, constraints, views, procedures and triggers. Passwords use Java's PBKDF2 implementation. These supporting technologies are separate from the core Java examples.

## Verification on 18 December 2026

The checks used Java 21 compiling for Java 17, Maven 3.9.9 and temporary MySQL 8.4 databases. The two suites used separate datasets. Run Maven from the backend directory. Set the database URL and credentials only for a disposable test server, choose a temporary admin login and password, and set CAMPUS_DISPOSABLE_WORKFLOW to true for integration tests.

| Dataset | Test selection | Passed |
|---|---|---:|
| Empty instance initialized with [init_complete.sql](../database/init_complete.sql) | `mvn clean package "-Dtest=*AccessTests,CoreJavaTests,*WorkflowIT"` | 16 |
| Separate instance initialized with the same schema and [seed_data_v5.sql](../database/seed_data_v5.sql) | `mvn test "-Dtest=JavaModuleDemoTests,DbmsIntegrityAndTriggerTests,JdbcServicesIT"` | 18 |

The five workflow tests also passed on the older schema through migration 010. This repeat is excluded from the total of 34. The packaged API was also exercised with the 300-student demonstration dataset and disposable credentials for all three roles.

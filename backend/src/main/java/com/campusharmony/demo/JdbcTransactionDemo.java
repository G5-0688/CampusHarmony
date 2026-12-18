package com.campusharmony.demo;

import java.sql.*;
import java.util.*;
import javax.sql.DataSource;

public class JdbcTransactionDemo {
    private final DataSource source;

    public JdbcTransactionDemo(DataSource source) {
        this.source = source;
    }

    public Map<String, Object> executeDirectJdbcTransaction(String roll, String name, int deptId, int semester,
                                                             String email, String phone, boolean shouldFail) {
        try (Connection connection = source.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long id = insertStudent(connection, roll, name, deptId, semester, email, phone);
                insertSummary(connection, "INSERT INTO attendance(student_id) VALUES (?)", id);
                insertSummary(connection, "INSERT INTO marks(student_id) VALUES (?)", id);

                if (shouldFail) {
                    throw new SQLException("Test failure before commit");
                }
                connection.commit();
                return Map.of("status", "SUCCESS", "studentId", id, "roll", roll,
                        "message", "Student, attendance and marks saved.");
            } catch (SQLException ex) {
                connection.rollback();
                return Map.of("status", "ROLLED_BACK", "message", "Enrollment failed. No changes saved.");
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Could not complete the enrollment transaction", ex);
        }
    }

    private long insertStudent(Connection connection, String roll, String name, int deptId,
                               int semester, String email, String phone) throws SQLException {
        String sql = """
                INSERT INTO students(roll, name, department_id, department, semester, email, phone, status, gender)
                VALUES (?, ?, ?, 'Computer Science', ?, ?, ?, 'Active', 'Other')
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, roll);
            statement.setString(2, name);
            statement.setInt(3, deptId);
            statement.setInt(4, semester);
            statement.setString(5, email);
            statement.setString(6, phone);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Missing student ID");
                }
                return keys.getLong(1);
            }
        }
    }

    private void insertSummary(Connection connection, String sql, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public List<Map<String, Object>> queryStudentsByDepartment(String department) {
        String sql = """
                SELECT s.id, s.roll, s.name, s.department, s.semester, s.email, a.total_days, a.present_days
                FROM students s LEFT JOIN attendance a ON a.student_id = s.id
                WHERE s.department = ? ORDER BY s.roll
                """;
        List<Map<String, Object>> students = new ArrayList<>();
        try (Connection connection = source.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, department);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    Map<String, Object> student = new LinkedHashMap<>();
                    student.put("id", rows.getLong("id"));
                    student.put("roll", rows.getString("roll"));
                    student.put("name", rows.getString("name"));
                    student.put("department", rows.getString("department"));
                    student.put("semester", rows.getInt("semester"));
                    student.put("email", rows.getString("email"));
                    student.put("totalDays", rows.getInt("total_days"));
                    student.put("presentDays", rows.getInt("present_days"));
                    students.add(student);
                }
            }
            return students;
        } catch (SQLException ex) {
            throw new IllegalStateException("Could not load students", ex);
        }
    }
}

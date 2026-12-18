package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dao.DatabaseException;
import java.sql.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class DbmsService {
    private final Database db;

    public DbmsService(Database db) {
        this.db = db;
    }

    public List<Map<String, Object>> getDefaulterReport(Double threshold) {
        return db.rows("CALL sp_generate_attendance_defaulter_report(?)", threshold == null ? 75.0 : threshold);
    }

    public Map<String, Object> reconcileStudentAttendance(Long studentId) {
        List<Map<String, Object>> result = db.rows("CALL sp_reconcile_attendance_cache(?)", studentId);
        return result.isEmpty() ? Map.of() : result.get(0);
    }

    public Map<String, Object> reconcileAllAttendance() {
        // MySQL returns one result per student, then a final summary.
        try (Connection connection = db.openConnection();
             CallableStatement call = connection.prepareCall("{CALL sp_reconcile_all_attendance_caches()}")) {
            boolean hasRows = call.execute();
            while (hasRows || call.getUpdateCount() != -1) {
                if (hasRows) {
                    try (ResultSet rows = call.getResultSet()) {
                        if ("summary".equals(rows.getMetaData().getColumnLabel(1)) && rows.next()) {
                            return Map.of("summary", rows.getString(1));
                        }
                    }
                }
                hasRows = call.getMoreResults();
            }
            return Map.of();
        } catch (SQLException ex) {
            throw new DatabaseException(ex);
        }
    }

    public Map<String, Object> executeBatchEnrollmentTransaction(
            String roll, String name, Integer departmentId, String department,
            Integer semester, String email, String phone, Boolean simulateError) {
        String sql = "{CALL sp_batch_enroll_student_with_transaction(?, ?, ?, ?, ?, ?, ?, ?, ?)}";
        try (Connection connection = db.openConnection();
             CallableStatement call = connection.prepareCall(sql)) {
            call.setString(1, roll);
            call.setString(2, name);
            call.setInt(3, departmentId == null ? 1 : departmentId);
            call.setString(4, department == null ? "Computer Science" : department);
            call.setInt(5, semester == null ? 1 : semester);
            call.setString(6, email);
            call.setString(7, phone);
            call.setBoolean(8, Boolean.TRUE.equals(simulateError));
            call.registerOutParameter(9, Types.VARCHAR);
            call.execute();

            String message = call.getString(9);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("roll", roll);
            result.put("name", name);
            result.put("simulateError", simulateError);
            result.put("statusMessage", message);
            result.put("isSuccess", message != null && message.startsWith("TRANSACTION COMMITTED"));
            return result;
        } catch (SQLException ex) {
            throw new DatabaseException(ex);
        }
    }

    public List<Map<String, Object>> getAttendanceSummaryView() {
        return db.rows("SELECT * FROM v_student_attendance_summary ORDER BY roll");
    }

    public List<Map<String, Object>> getEnrollmentRosterView() {
        return db.rows("SELECT * FROM v_course_enrollment_roster ORDER BY period_code, course_code, student_roll");
    }

    public List<Map<String, Object>> getAcademicTranscriptView(Long studentId) {
        if (studentId == null) {
            return db.rows("SELECT * FROM v_student_academic_transcript ORDER BY student_roll, academic_period, subject_name");
        }
        return db.rows("""
                SELECT t.* FROM v_student_academic_transcript t JOIN students s ON t.student_roll = s.roll
                WHERE s.id = ? ORDER BY t.academic_period, t.subject_name
                """, studentId);
    }

    public List<Map<String, Object>> getCacheDiscrepancyView() {
        return db.rows("SELECT * FROM v_attendance_cache_discrepancy ORDER BY student_id");
    }
}

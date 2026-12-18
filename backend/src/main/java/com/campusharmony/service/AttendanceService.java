package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dao.StudentDao;
import com.campusharmony.dto.AttendanceMarkResponse;
import com.campusharmony.entity.Attendance;
import com.campusharmony.entity.Student;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceService {
    private final Database db;
    private final StudentDao students;
    private static final String SUMMARY = """
            SELECT a.*, s.name, s.roll, s.department
            FROM attendance a JOIN students s ON s.id = a.student_id
            """;

    public AttendanceService(Database db, StudentDao students) {
        this.db = db;
        this.students = students;
    }

    private Attendance readAttendance(ResultSet row) throws SQLException {
        Attendance attendance = new Attendance(row.getLong("student_id"), row.getInt("total_days"),
                row.getInt("present_days"), row.getInt("absent_days"), row.getString("last_marked"));
        attendance.setId(row.getLong("id"));
        attendance.setUpdatedAt(row.getObject("updated_at", LocalDateTime.class));
        attendance.setName(row.getString("name"));
        attendance.setRoll(row.getString("roll"));
        attendance.setDepartment(row.getString("department"));
        return attendance;
    }

    @Transactional
    public List<Attendance> getAttendance(String teacherId) {
        String teacher = teacherId == null || teacherId.isBlank() ? null : teacherId.trim();
        // MySQL's <=> also matches two nulls (students without an assigned teacher).
        db.update("""
                INSERT INTO attendance(student_id)
                SELECT s.id FROM students s LEFT JOIN attendance a ON a.student_id = s.id
                WHERE s.teacher_id <=> ? AND a.id IS NULL
                """, teacher);
        return db.select(SUMMARY + " WHERE s.teacher_id <=> ? ORDER BY s.id", this::readAttendance, teacher);
    }

    @Transactional
    public AttendanceMarkResponse markAttendance(Long studentId, boolean present) {
        Student student = students.findById(studentId);
        int presentDays = present ? 1 : 0;
        int absentDays = present ? 0 : 1;
        String today = LocalDate.now().toString();
        db.update("""
                INSERT INTO attendance(student_id, total_days, present_days, absent_days, last_marked)
                VALUES (?, 1, ?, ?, ?)
                ON DUPLICATE KEY UPDATE total_days = total_days + 1, present_days = present_days + ?,
                    absent_days = absent_days + ?, last_marked = ?
                """, studentId, presentDays, absentDays, today, presentDays, absentDays, today);
        db.update("INSERT INTO activities(text, type, teacher_id) VALUES (?, 'attendance', ?)",
                "Attendance updated for " + student.getName(), student.getTeacherId());

        Attendance saved = db.select(SUMMARY + " WHERE s.id = ?", this::readAttendance, studentId).get(0);
        student.setAttendance(Math.round(100f * saved.getPresentDays() / saved.getTotalDays()));
        return new AttendanceMarkResponse(saved, student);
    }
}

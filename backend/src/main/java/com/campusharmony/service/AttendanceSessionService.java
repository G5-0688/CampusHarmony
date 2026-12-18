package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.SessionAttendanceRequest;
import com.campusharmony.dto.SessionRecordEntry;
import com.campusharmony.entity.AttendanceRecord;
import com.campusharmony.entity.AttendanceSession;
import com.campusharmony.exception.BadRequestException;
import com.campusharmony.exception.ResourceNotFoundException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceSessionService {
    private final Database db;

    public AttendanceSessionService(Database db) {
        this.db = db;
    }

    private AttendanceSession readSession(ResultSet row) throws SQLException {
        AttendanceSession session = new AttendanceSession(row.getString("course_code"),
                row.getInt("academic_period_id"), row.getString("teacher_id"), row.getObject("session_date", LocalDate.class),
                row.getInt("session_slot"), row.getString("session_type"), row.getString("session_topic"));
        session.setId(row.getLong("id"));
        session.setOfferingId(row.getObject("offering_id", Long.class));
        session.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        return session;
    }

    private AttendanceRecord readRecord(ResultSet row) throws SQLException {
        AttendanceRecord record = new AttendanceRecord(row.getLong("session_id"), row.getLong("enrollment_id"),
                row.getLong("student_id"), row.getString("course_code"), row.getInt("academic_period_id"),
                row.getString("status"), row.getString("remarks"));
        record.setId(row.getLong("id"));
        record.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        return record;
    }

    private AttendanceSession findSession(long id) {
        List<AttendanceSession> sessions = db.select("SELECT * FROM attendance_sessions WHERE id = ? FOR UPDATE",
                this::readSession, id);
        if (sessions.isEmpty()) {
            throw new ResourceNotFoundException("AttendanceSession", "id", id);
        }
        return sessions.get(0);
    }

    @Transactional
    public AttendanceSession createSession(AttendanceSession session) {
        long id = db.insert("""
                INSERT INTO attendance_sessions(course_code, academic_period_id, teacher_id, session_date,
                    session_slot, session_type, session_topic) VALUES (?, ?, ?, ?, ?, ?, ?)
                """, session.getCourseCode(), session.getAcademicPeriodId(), session.getTeacherId(),
                session.getSessionDate(), session.getSessionSlot(), session.getSessionType(), session.getSessionTopic());
        return findSession(id);
    }

    public List<AttendanceSession> getSessionsByCourse(String courseCode) {
        return db.select("SELECT * FROM attendance_sessions WHERE course_code = ?", this::readSession, courseCode);
    }

    public List<AttendanceRecord> getRecordsBySession(Long sessionId) {
        return db.select("SELECT * FROM attendance_records WHERE session_id = ?", this::readRecord, sessionId);
    }

    @Transactional
    public List<AttendanceRecord> markSessionAttendance(SessionAttendanceRequest request) {
        AttendanceSession session = findSession(request.getSessionId());
        if (session.getOfferingId() != null) {
            throw new BadRequestException("Use the assigned teacher lecture roster for this offering.");
        }

        List<AttendanceRecord> saved = new ArrayList<>();
        for (SessionRecordEntry entry : request.getEntries()) {
            List<Long> ids = db.select("""
                    SELECT id FROM course_enrollments WHERE student_id = ? AND course_code = ? AND academic_period_id = ?
                    """, row -> row.getLong("id"), entry.getStudentId(), session.getCourseCode(), session.getAcademicPeriodId());
            if (ids.isEmpty()) {
                throw new BadRequestException("Student " + entry.getStudentId() + " is not enrolled in course "
                        + session.getCourseCode() + " for term " + session.getAcademicPeriodId());
            }
            db.update("""
                    INSERT INTO attendance_records(session_id, enrollment_id, student_id, course_code,
                        academic_period_id, status, remarks) VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON DUPLICATE KEY UPDATE status = ?, remarks = ?
                    """, session.getId(), ids.get(0), entry.getStudentId(), session.getCourseCode(),
                    session.getAcademicPeriodId(), entry.getStatus(), entry.getRemarks(), entry.getStatus(), entry.getRemarks());
            saved.add(db.select("SELECT * FROM attendance_records WHERE session_id = ? AND student_id = ?",
                    this::readRecord, session.getId(), entry.getStudentId()).get(0));
        }
        return saved;
    }
}

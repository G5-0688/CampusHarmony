package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.AcademicRequests.*;
import com.campusharmony.security.Identity;
import com.campusharmony.security.Passwords;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
public class AcademicService {
    private final Database db;

    public AcademicService(Database db) {
        this.db = db;
    }

    public Map<String, Object> catalog() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("departments", db.rows("SELECT id, name FROM departments ORDER BY name"));
        data.put("terms", db.rows("SELECT id, name FROM academic_periods ORDER BY id DESC"));
        data.put("subjects", db.rows("SELECT subject_key, label FROM subjects ORDER BY label"));
        data.put("courses", db.rows("SELECT code, name, semester, department_id FROM courses ORDER BY name"));
        data.put("teachers", db.rows("SELECT teacher_id, name FROM accounts JOIN teachers ON teacher_id = teachers.id ORDER BY name"));

        // Migration 011 added programs and mentors. Older installations still list their sections.
        boolean hasPrograms = db.count("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = 'academic_programs'
                """) > 0;
        if (hasPrograms) {
            data.put("programs", db.rows("SELECT id, department_id, code, name, degree, duration_years FROM academic_programs ORDER BY id"));
            data.put("sections", db.rows("""
                    SELECT s.*, d.code department, t.code term, COALESCE(m.name, 'Unassigned') mentor_name,
                           COALESCE(p.name, 'CSE Core') program_name
                    FROM sections s JOIN departments d ON d.id = s.department_id
                    JOIN academic_periods t ON t.id = s.academic_period_id
                    LEFT JOIN teachers m ON m.id = s.mentor_teacher_id
                    LEFT JOIN academic_programs p ON p.id = s.program_id ORDER BY s.id
                    """));
        } else {
            data.put("programs", List.of());
            data.put("sections", db.rows("""
                    SELECT s.*, d.code department, t.code term FROM sections s
                    JOIN departments d ON d.id = s.department_id
                    JOIN academic_periods t ON t.id = s.academic_period_id ORDER BY s.id
                    """));
        }
        return data;
    }

    public void createSection(Section section) {
        db.update("INSERT INTO sections(name, department_id, academic_period_id, semester) VALUES (?, ?, ?, ?)",
                section.name, section.departmentId, section.termId, section.semester);
    }

    public void createTeacher(Faculty teacher) {
        String hash = Passwords.hash(teacher.password);
        db.update("INSERT INTO teachers(id, name, department_id, subject, workspace) VALUES (?, ?, ?, ?, 'own')",
                teacher.login, teacher.name, teacher.departmentId, teacher.subject);
        db.update("INSERT INTO accounts(login, display_name, role, password_hash, teacher_id) VALUES (?, ?, 'teacher', ?, ?)",
                teacher.login, teacher.name, hash, teacher.login);
    }

    // Registration and course assignment lock the same section so neither misses the other.
    private Map<String, Object> lockSection(long sectionId) {
        List<Map<String, Object>> sections = db.rows("SELECT * FROM sections WHERE id = ? FOR UPDATE", sectionId);
        if (sections.isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "Unknown section");
        }
        return sections.get(0);
    }

    public void assign(Offering offering) {
        lockSection(offering.sectionId);
        int added = db.update("""
                INSERT INTO course_offerings(section_id, academic_period_id, course_code, teacher_id)
                SELECT s.id, s.academic_period_id, c.code, a.teacher_id FROM sections s
                JOIN courses c ON c.department_id = s.department_id AND c.semester = s.semester
                JOIN accounts a ON a.teacher_id = ? WHERE s.id = ? AND c.code = ?
                """, offering.teacherId, offering.sectionId, offering.courseCode);
        if (added != 1) {
            throw new ResponseStatusException(BAD_REQUEST, "Choose a matching course and provisioned teacher");
        }
        db.update("""
                INSERT INTO course_enrollments(student_id, course_code, academic_period_id, offering_id)
                SELECT m.student_id, o.course_code, o.academic_period_id, o.id FROM course_offerings o
                JOIN section_members m ON m.section_id = o.section_id WHERE o.section_id = ? AND o.course_code = ?
                """, offering.sectionId, offering.courseCode);
    }

    public List<Map<String, Object>> offerings(Identity user) {
        return db.rows("""
                SELECT o.id, o.section_id, s.name section_name, c.name course_name, c.code, t.code term,
                       d.code department, s.semester, o.teacher_id
                FROM course_offerings o JOIN sections s ON s.id = o.section_id
                JOIN departments d ON d.id = s.department_id JOIN courses c ON c.code = o.course_code
                JOIN academic_periods t ON t.id = o.academic_period_id
                WHERE (? = 'admin' OR o.teacher_id = ?) ORDER BY d.code, t.code, s.name, c.name
                """, user.getRole(), user.getTeacherId());
    }

    public void register(Registration student, Identity user) {
        Map<String, Object> section = lockSection(student.sectionId);
        if ("teacher".equals(user.getRole())) {
            int courses = db.count("SELECT COUNT(*) FROM course_offerings WHERE section_id = ? AND teacher_id = ?",
                    student.sectionId, user.getTeacherId());
            if (courses == 0) {
                throw new ResponseStatusException(FORBIDDEN, "Section is outside your assignments");
            }
        }

        String hash = Passwords.hash(student.password);
        long id = db.insert("""
                INSERT INTO students(roll, name, email, phone, gender, department_id, department, semester)
                SELECT ?, ?, ?, ?, ?, id, name, ? FROM departments WHERE id = ?
                """, student.roll, student.name, student.email, student.phone, student.gender,
                section.get("semester"), section.get("department_id"));
        db.update("INSERT INTO section_members(student_id, academic_period_id, section_id) VALUES (?, ?, ?)",
                id, section.get("academic_period_id"), student.sectionId);
        db.update("INSERT INTO accounts(login, display_name, role, password_hash, student_id) VALUES (?, ?, 'student', ?, ?)",
                student.roll, student.name, hash, id);
        db.update("""
                INSERT INTO course_enrollments(student_id, course_code, academic_period_id, offering_id)
                SELECT ?, course_code, academic_period_id, id FROM course_offerings WHERE section_id = ?
                """, id, student.sectionId);
    }

    public void schedule(Lecture lecture, Identity user) {
        List<Map<String, Object>> assignments = db.rows("""
                SELECT o.section_id, o.teacher_id FROM course_offerings o
                JOIN sections s ON s.id = o.section_id JOIN teachers t ON t.id = o.teacher_id
                WHERE o.id = ? FOR UPDATE
                """, lecture.offeringId);
        if (assignments.isEmpty()) {
            throw new ResponseStatusException(NOT_FOUND, "Unknown offering");
        }
        Map<String, Object> assigned = assignments.get(0);
        if ("teacher".equals(user.getRole()) && !user.getTeacherId().equals(assigned.get("teacher_id"))) {
            throw new ResponseStatusException(FORBIDDEN, "Offering is outside your assignments");
        }

        List<Map<String, Object>> clashes = db.rows("""
                SELECT l.id FROM attendance_sessions l LEFT JOIN course_offerings o ON o.id = l.offering_id
                WHERE l.session_date = ? AND l.session_slot = ? AND (l.teacher_id = ? OR o.section_id = ?) FOR UPDATE
                """, lecture.date, lecture.period, assigned.get("teacher_id"), assigned.get("section_id"));
        if (!clashes.isEmpty()) {
            throw new ResponseStatusException(CONFLICT, "This class or teacher already has a lecture in this period");
        }
        db.update("""
                INSERT INTO attendance_sessions(course_code, academic_period_id, teacher_id, offering_id, session_date, session_slot)
                SELECT course_code, academic_period_id, teacher_id, id, ?, ? FROM course_offerings WHERE id = ?
                """, lecture.date, lecture.period, lecture.offeringId);
    }

    public List<Map<String, Object>> lectures(long offeringId, LocalDate date, Identity user) {
        return db.rows("""
                SELECT l.id, l.session_slot, l.submitted_at FROM attendance_sessions l
                JOIN course_offerings o ON l.offering_id = o.id
                WHERE o.id = ? AND o.teacher_id = ? AND l.session_date = ? ORDER BY session_slot
                """, offeringId, user.getTeacherId(), date);
    }

    private Map<String, Object> assignedLecture(long id, Identity user) {
        List<Map<String, Object>> rows = db.rows("""
                SELECT l.* FROM attendance_sessions l JOIN course_offerings o ON o.id = l.offering_id
                WHERE l.id = ? AND o.teacher_id = ? FOR UPDATE
                """, id, user.getTeacherId());
        if (rows.isEmpty()) {
            throw new ResponseStatusException(FORBIDDEN, "Lecture is outside your assignments");
        }
        return rows.get(0);
    }

    private List<Map<String, Object>> eligible(Map<String, Object> lecture) {
        return db.rows("""
                SELECT e.id enrollment_id, e.student_id, s.roll, s.name, r.status FROM course_enrollments e
                JOIN students s ON s.id = e.student_id
                LEFT JOIN attendance_records r ON r.enrollment_id = e.id AND r.session_id = ?
                WHERE e.offering_id = ? AND e.enrollment_date <= ? AND e.status = 'Enrolled' ORDER BY s.roll FOR UPDATE
                """, lecture.get("id"), lecture.get("offering_id"), lecture.get("session_date"));
    }

    public List<Map<String, Object>> roster(long id, Identity user) {
        Map<String, Object> lecture = assignedLecture(id, user);
        if (lecture.get("submitted_at") == null) {
            return eligible(lecture);
        }
        return db.rows("""
                SELECT r.enrollment_id, r.student_id, s.roll, s.name, r.status FROM attendance_records r
                JOIN students s ON s.id = r.student_id WHERE r.session_id = ? ORDER BY s.roll
                """, id);
    }

    public void saveAttendance(long id, List<Mark> marks, Identity user, boolean correction) {
        Map<String, Object> lecture = assignedLecture(id, user);
        boolean submitted = lecture.get("submitted_at") != null;
        if (submitted && !correction) {
            throw new ResponseStatusException(CONFLICT, "Lecture already submitted");
        }
        if (!submitted && correction) {
            throw new ResponseStatusException(BAD_REQUEST, "Lecture has not been submitted yet; use initial submit");
        }
        LocalDate date = ((java.sql.Date) lecture.get("session_date")).toLocalDate();
        if (!correction && date.isAfter(LocalDate.now())) {
            throw new ResponseStatusException(BAD_REQUEST, "Cannot mark a future lecture");
        }

        List<Map<String, Object>> roster = eligible(lecture);
        Map<Long, String> statuses = checkRoster(roster, marks);
        for (Map<String, Object> student : roster) {
            long enrollment = ((Number) student.get("enrollment_id")).longValue();
            String status = statuses.get(enrollment);
            String old = (String) student.get("status");
            if (correction && status.equals(old)) {
                continue;
            }
            if (correction && old != null) {
                db.update("UPDATE attendance_records SET status = ? WHERE session_id = ? AND enrollment_id = ?",
                        status, id, enrollment);
            } else {
                db.update("""
                        INSERT INTO attendance_records(session_id, enrollment_id, student_id, course_code,
                            academic_period_id, offering_id, status) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, id, enrollment, student.get("student_id"), lecture.get("course_code"),
                        lecture.get("academic_period_id"), lecture.get("offering_id"), status);
            }
            if (correction) {
                db.update("""
                        INSERT INTO attendance_corrections_audit(session_id, enrollment_id, student_id, old_status,
                            new_status, corrected_by, reason) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, id, enrollment, student.get("student_id"), old == null ? "None" : old, status, user.getName(),
                        old == null ? "Initial correction insertion" : "Attendance status updated");
            }
        }
        db.update("UPDATE attendance_sessions SET submitted_at = CURRENT_TIMESTAMP, status = 'Completed' WHERE id = ?", id);
    }

    static Map<Long, String> checkRoster(List<Map<String, Object>> roster, List<Mark> marks) {
        Map<Long, String> statuses = new HashMap<>();
        for (Mark mark : marks) {
            if (statuses.containsKey(mark.enrollmentId)) {
                throw new ResponseStatusException(BAD_REQUEST, "Repeated enrollment");
            }
            statuses.put(mark.enrollmentId, mark.status);
        }
        if (roster.size() != statuses.size()) {
            throw new ResponseStatusException(CONFLICT, "Roster changed. Reload before submitting");
        }
        for (Map<String, Object> student : roster) {
            long id = ((Number) student.get("enrollment_id")).longValue();
            if (!statuses.containsKey(id)) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid enrollment for this lecture");
            }
        }
        return statuses;
    }

    public List<Map<String, Object>> myAttendance(long studentId) {
        return db.rows("""
                SELECT c.code, c.name, s.name section_name, t.code term, COUNT(ses.id) lectures,
                       COUNT(CASE WHEN ses.id IS NOT NULL AND r.status = 'Present' THEN 1 END) present,
                       ROUND(100.0 * COUNT(CASE WHEN ses.id IS NOT NULL AND r.status = 'Present' THEN 1 END)
                             / NULLIF(COUNT(ses.id), 0), 1) percentage
                FROM course_enrollments e JOIN courses c ON c.code = e.course_code
                JOIN academic_periods t ON t.id = e.academic_period_id
                LEFT JOIN course_offerings o ON o.id = e.offering_id LEFT JOIN sections s ON s.id = o.section_id
                LEFT JOIN attendance_records r ON r.enrollment_id = e.id
                LEFT JOIN attendance_sessions ses ON ses.id = r.session_id AND ses.status != 'Cancelled'
                     AND ses.submitted_at IS NOT NULL AND ses.session_date >= e.enrollment_date
                WHERE e.student_id = ? GROUP BY e.id, c.code, c.name, s.name, t.code ORDER BY t.code, c.code
                """, studentId);
    }
}

package com.campusharmony.controller;

import com.campusharmony.security.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.sql.Time;
import java.time.format.TextStyle;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.http.HttpStatus;
import com.campusharmony.dao.Database;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/academic/timetable")
@Transactional
public class AcademicTimetableController {

    private final Database db;

    public AcademicTimetableController(Database db) {
        this.db = db;
    }

    private static final Set<String> VALID_DAYS = Set.of(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    );

    public static class Slot {
        @NotBlank public String dayOfWeek;
        @Min(1) @Max(10) public int periodNumber;
        @NotBlank public String startTime;
        @NotBlank public String endTime;
        public String room;
    }

    public static class TimetableSlotRequest extends Slot {
        @Positive public long offeringId;
    }

    public static class TimetableSlotUpdateRequest extends Slot {
        public Boolean isActive;
    }

    public static class ConductRequest {
        public LocalDate date;
    }

    public static class CancelLectureRequest {
        @Positive public long offeringId;
        @NotNull public LocalDate date;
        @Min(1) @Max(10) public int period;
        public String reason;
    }

    private void require(boolean ok, HttpStatus status, String message) {
        if (!ok) {
            throw new ResponseStatusException(status, message);
        }
    }

    private LocalTime parseTime(String text, String fieldName) {
        try {
            return LocalTime.parse(text);
        } catch (DateTimeParseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid time format for " + fieldName + ": " + text);
        }
    }

    private void validateSlot(Slot slot) {
        String day = slot.dayOfWeek.trim().toLowerCase(Locale.ROOT);
        slot.dayOfWeek = Character.toUpperCase(day.charAt(0)) + day.substring(1);
        require(VALID_DAYS.contains(slot.dayOfWeek), HttpStatus.BAD_REQUEST, "Expected Monday to Saturday");
        LocalTime start = parseTime(slot.startTime, "startTime");
        LocalTime end = parseTime(slot.endTime, "endTime");
        require(start.isBefore(end), HttpStatus.BAD_REQUEST, "Start time must be before end time");
        slot.startTime = Time.valueOf(start).toString();
        slot.endTime = Time.valueOf(end).toString();
        if (slot.room != null) {
            slot.room = slot.room.trim();
            if (slot.room.isEmpty()) slot.room = null;
        }
    }

    // For edits, ignore the slot being edited. A class that starts when another ends is allowed.
    private void checkConflicts(Slot slot, Map<String, Object> course, long ignoreId) {
        List<Map<String, Object>> overlaps = db.rows("""
                SELECT section_id, teacher_id, room, course_code FROM timetable_entries
                WHERE academic_period_id = ? AND day_of_week = ? AND is_active = 1 AND id <> ?
                  AND (period_number = ? OR (start_time < ? AND end_time > ?))
                FOR UPDATE
                """, course.get("academic_period_id"), slot.dayOfWeek, ignoreId,
                slot.periodNumber, slot.endTime, slot.startTime);

        for (Map<String, Object> other : overlaps) {
            String booked = " already booked for " + other.get("course_code") + " on " + slot.dayOfWeek;
            if (other.get("section_id").equals(course.get("section_id"))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Section conflict: Section" + booked);
            }
            if (other.get("teacher_id").toString().equalsIgnoreCase(course.get("teacher_id").toString())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Teacher conflict: Teacher" + booked);
            }
            String room = (String) other.get("room");
            if (room != null && room.trim().equalsIgnoreCase(slot.room)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Room conflict: " + slot.room + booked);
            }
        }
    }

    @PostMapping
    @Access("admin")
    public Map<String, Object> createEntry(@Valid @RequestBody TimetableSlotRequest slot) {
        validateSlot(slot);
        List<Map<String, Object>> courses = db.rows("""
                SELECT o.* FROM course_offerings o JOIN sections s ON s.id = o.section_id
                JOIN teachers t ON t.id = o.teacher_id WHERE o.id = ? FOR UPDATE
                """, slot.offeringId);
        require(!courses.isEmpty(), HttpStatus.NOT_FOUND, "Unknown course offering");
        Map<String, Object> course = courses.get(0);
        checkConflicts(slot, course, 0);

        long id = db.insert("""
                INSERT INTO timetable_entries(academic_period_id, section_id, offering_id, course_code,
                    teacher_id, day_of_week, period_number, start_time, end_time, room, is_active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1)
                """, course.get("academic_period_id"), course.get("section_id"), slot.offeringId,
                course.get("course_code"), course.get("teacher_id"), slot.dayOfWeek, slot.periodNumber,
                slot.startTime, slot.endTime, slot.room);
        return Map.of("id", id, "message", "Timetable entry created successfully");
    }

    @PutMapping("/{id}")
    @Access("admin")
    public Map<String, Object> updateEntry(@PathVariable long id, @Valid @RequestBody TimetableSlotUpdateRequest slot) {
        List<Map<String, Object>> entries = db.rows("SELECT * FROM timetable_entries WHERE id = ? FOR UPDATE", id);
        require(!entries.isEmpty(), HttpStatus.NOT_FOUND, "Timetable entry not found");
        validateSlot(slot);
        boolean active = !Boolean.FALSE.equals(slot.isActive);
        if (active) {
            checkConflicts(slot, entries.get(0), id);
        }
        db.update("""
                UPDATE timetable_entries SET day_of_week = ?, period_number = ?, start_time = ?,
                    end_time = ?, room = ?, is_active = ? WHERE id = ?
                """, slot.dayOfWeek, slot.periodNumber, slot.startTime, slot.endTime, slot.room, active, id);
        return Map.of("message", "Timetable entry updated successfully");
    }

    @DeleteMapping("/{id}")
    @Access("admin")
    public Map<String, Object> deleteEntry(@PathVariable long id) {
        int deleted = db.update("DELETE FROM timetable_entries WHERE id = ?", id);
        require(deleted == 1, HttpStatus.NOT_FOUND, "Timetable entry not found");
        return Map.of("message", "Timetable entry deleted successfully");
    }

    @GetMapping("/section/{sectionId}")
    @Access({"admin", "teacher", "student"})
    public List<Map<String, Object>> getSectionTimetable(@PathVariable long sectionId, @SessionAttribute Identity user) {
        if ("student".equals(user.getRole())) {
            List<Map<String, Object>> member = db.rows("""
                SELECT 1 FROM section_members sm
                JOIN course_enrollments ce ON ce.academic_period_id = sm.academic_period_id AND ce.student_id = sm.student_id
                JOIN course_offerings co ON co.id = ce.offering_id AND co.section_id = sm.section_id
                WHERE sm.student_id = ? AND sm.section_id = ? AND ce.status = 'Enrolled'
                """, user.getStudentId(), sectionId);
            require(!member.isEmpty(), HttpStatus.FORBIDDEN, "Access denied: Section is outside your active enrollment");

            return db.rows("""
                SELECT v.* FROM v_weekly_timetable v
                JOIN course_enrollments e ON e.offering_id = v.offering_id AND e.student_id = ? AND e.status = 'Enrolled'
                WHERE v.section_id = ? AND v.is_active = 1
                ORDER BY FIELD(v.day_of_week, 'Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'), v.period_number
                """, user.getStudentId(), sectionId);
        }

        return db.rows("""
            SELECT * FROM v_weekly_timetable
            WHERE section_id = ? AND is_active = 1
            ORDER BY FIELD(day_of_week, 'Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'), period_number
            """, sectionId);
    }

    @GetMapping("/teacher-schedule/{teacherId}")
    @Access("admin")
    public List<Map<String, Object>> getTeacherScheduleAdmin(@PathVariable String teacherId) {
        return db.rows("""
            SELECT * FROM v_weekly_timetable
            WHERE teacher_id = ? AND is_active = 1
            ORDER BY FIELD(day_of_week, 'Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'), period_number
            """, teacherId);
    }

    @GetMapping("/my-schedule")
    @Access({"teacher", "student"})
    public List<Map<String, Object>> getMySchedule(@SessionAttribute Identity user) {
        if ("teacher".equals(user.getRole())) {
            return getTeacherScheduleAdmin(user.getTeacherId());
        } else {
            return db.rows("""
                SELECT v.* FROM v_weekly_timetable v
                JOIN course_enrollments e ON e.offering_id = v.offering_id AND e.student_id = ? AND e.status = 'Enrolled'
                WHERE v.is_active = 1
                ORDER BY FIELD(v.day_of_week, 'Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'), v.period_number
                """, user.getStudentId());
        }
    }

    @GetMapping("/today")
    @Access({"teacher", "student"})
    public Map<String, Object> getTodaySchedule(@SessionAttribute Identity user) {
        LocalDate todayDate = LocalDate.now();
        String today = todayDate.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String sql = """
                SELECT v.*, s.id AS session_id, s.submitted_at,
                       COALESCE(s.status, IF(s.id IS NULL, 'Not Started', 'Scheduled')) AS attendance_status
                FROM v_weekly_timetable v
                LEFT JOIN attendance_sessions s ON s.offering_id = v.offering_id
                    AND s.session_date = ? AND s.session_slot = v.period_number
                WHERE v.day_of_week = ? AND v.is_active = 1
                """;
        List<Map<String, Object>> slots;
        if ("teacher".equals(user.getRole())) {
            slots = db.rows(sql + " AND v.teacher_id = ? ORDER BY v.period_number", todayDate, today, user.getTeacherId());
        } else {
            slots = db.rows(sql + """
                    AND v.offering_id IN (SELECT offering_id FROM course_enrollments
                        WHERE student_id = ? AND status = 'Enrolled')
                    ORDER BY v.period_number
                    """, todayDate, today, user.getStudentId());
        }

        return Map.of(
            "dayOfWeek", today,
            "date", todayDate.toString(),
            "lectures", slots
        );
    }

    @PostMapping("/{id}/conduct")
    @Access("teacher")
    public Map<String, Object> conductLecture(
        @PathVariable long id,
        @RequestBody(required = false) ConductRequest req,
        @SessionAttribute Identity user
    ) {
        List<Map<String, Object>> slotRows = db.rows("""
            SELECT te.*, s.name AS section_name, c.name AS course_name
            FROM timetable_entries te
            JOIN sections s ON s.id = te.section_id
            JOIN courses c ON c.code = te.course_code
            WHERE te.id = ? AND te.is_active = 1
            FOR UPDATE
            """, id);
        require(!slotRows.isEmpty(), HttpStatus.NOT_FOUND, "Timetable slot not found or inactive");
        Map<String, Object> slot = slotRows.get(0);

        require(user.getTeacherId().equals(slot.get("teacher_id")), HttpStatus.FORBIDDEN,
            "Unauthorized: This timetable lecture is outside your teaching assignments");

        LocalDate sessionDate = (req != null && req.date != null) ? req.date : LocalDate.now();
        int periodNumber = ((Number) slot.get("period_number")).intValue();
        long offeringId = ((Number) slot.get("offering_id")).longValue();
        String courseCode = (String) slot.get("course_code");
        long academicPeriodId = ((Number) slot.get("academic_period_id")).longValue();

        // Check if an attendance session already exists for this offering, date and slot
        List<Map<String, Object>> existingSessions = db.rows("""
            SELECT id, session_date, session_slot, submitted_at, status
            FROM attendance_sessions
            WHERE offering_id = ? AND session_date = ? AND session_slot = ?
            FOR UPDATE
            """, offeringId, sessionDate, periodNumber);

        long sessionId;
        Object submittedAt = null;
        String status = "Scheduled";

        if (!existingSessions.isEmpty()) {
            Map<String, Object> existing = existingSessions.get(0);
            sessionId = ((Number) existing.get("id")).longValue();
            submittedAt = existing.get("submitted_at");
            status = (String) existing.get("status");
        } else {
            sessionId = db.insert("""
                    INSERT INTO attendance_sessions(course_code, academic_period_id, teacher_id, offering_id,
                        session_date, session_slot, session_type, status)
                    VALUES (?, ?, ?, ?, ?, ?, 'Lecture', 'Scheduled')
                    """, courseCode, academicPeriodId, user.getTeacherId(), offeringId, sessionDate, periodNumber);
        }

        return Map.of(
            "sessionId", sessionId,
            "offeringId", offeringId,
            "courseCode", courseCode,
            "periodNumber", periodNumber,
            "date", sessionDate.toString(),
            "submittedAt", submittedAt != null ? submittedAt.toString() : "",
            "status", status
        );
    }

    @PostMapping("/cancel-lecture")
    @Access({"teacher", "admin"})
    public Map<String, Object> cancelLecture(@Valid @RequestBody CancelLectureRequest req, @SessionAttribute Identity user) {
        List<Map<String, Object>> offeringRows = db.rows("SELECT * FROM course_offerings WHERE id = ?", req.offeringId);
        require(!offeringRows.isEmpty(), HttpStatus.NOT_FOUND, "Unknown course offering");
        Map<String, Object> offering = offeringRows.get(0);

        if ("teacher".equals(user.getRole())) {
            require(user.getTeacherId().equals(offering.get("teacher_id")), HttpStatus.FORBIDDEN,
                "Offering is outside your teaching assignments");
        }

        List<Map<String, Object>> existing = db.rows("""
            SELECT id, submitted_at, status FROM attendance_sessions
            WHERE offering_id = ? AND session_date = ? AND session_slot = ?
            FOR UPDATE
            """, req.offeringId, req.date, req.period);

        if (existing.isEmpty()) {
            db.update("""
                INSERT INTO attendance_sessions(course_code, academic_period_id, teacher_id, offering_id, session_date, session_slot, session_type, session_topic, status)
                VALUES (?, ?, ?, ?, ?, ?, 'Lecture', ?, 'Cancelled')
                """, offering.get("course_code"), offering.get("academic_period_id"), offering.get("teacher_id"),
                req.offeringId, req.date, req.period, req.reason);
        } else {
            Map<String, Object> session = existing.get(0);
            require(session.get("submitted_at") == null, HttpStatus.CONFLICT,
                "Cannot cancel a lecture that has already been conducted and submitted");
            db.update("UPDATE attendance_sessions SET status = 'Cancelled', session_topic = ? WHERE id = ?",
                req.reason, session.get("id"));
        }

        return Map.of("message", "Lecture marked as cancelled successfully");
    }
}

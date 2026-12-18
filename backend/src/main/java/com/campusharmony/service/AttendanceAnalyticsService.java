package com.campusharmony.service;

import org.springframework.http.HttpStatus;
import com.campusharmony.dao.Database;
import com.campusharmony.service.AttendanceReport.Totals;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class AttendanceAnalyticsService {

    private final Database db;

    public AttendanceAnalyticsService(Database db) {
        this.db = db;
    }

    public double getThreshold() {
        List<String> settings = db.select("""
                SELECT setting_value FROM academic_settings WHERE setting_key = 'attendance_defaulter_threshold'
                """, row -> row.getString(1));
        if (settings.isEmpty() || settings.get(0) == null) {
            return 75.0;
        }
        try {
            return Double.parseDouble(settings.get(0));
        } catch (NumberFormatException ex) {
            return 75.0;
        }
    }

    @Transactional
    public void updateThreshold(double threshold) {
        if (threshold <= 0.0 || threshold > 100.0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Attendance threshold must be between 1.0 and 100.0%");
        }
        db.update("""
            INSERT INTO academic_settings (setting_key, setting_value, description)
            VALUES ('attendance_defaulter_threshold', ?, 'Minimum attendance percentage required to maintain good academic standing')
            ON DUPLICATE KEY UPDATE setting_value = ?, updated_at = CURRENT_TIMESTAMP
            """, String.valueOf(threshold), String.valueOf(threshold));
    }

    public static int calculateShortfall(int attended, int conducted, double threshold) {
        return AttendanceReport.calculateShortfall(attended, conducted, threshold);
    }

    private List<AttendanceReport> loadReports(Long periodId, Long departmentId, Integer semester,
                                                Long sectionId, Long offeringId, double threshold) {
        StringBuilder sql = new StringBuilder("SELECT * FROM v_student_course_attendance WHERE enrollment_status = 'Enrolled'");
        List<Object> params = new ArrayList<>();

        if (periodId != null && periodId > 0) {
            sql.append(" AND academic_period_id = ?");
            params.add(periodId);
        }
        if (departmentId != null && departmentId > 0) {
            sql.append(" AND department_id = ?");
            params.add(departmentId);
        }
        if (semester != null && semester > 0) {
            sql.append(" AND semester = ?");
            params.add(semester);
        }
        if (sectionId != null && sectionId > 0) {
            sql.append(" AND section_id = ?");
            params.add(sectionId);
        }
        if (offeringId != null && offeringId > 0) {
            sql.append(" AND offering_id = ?");
            params.add(offeringId);
        }

        sql.append(" ORDER BY department_name, section_name, course_code, roll");

        List<AttendanceReport> reports = new ArrayList<>();
        for (Map<String, Object> row : db.rows(sql.toString(), params.toArray())) {
            reports.add(new AttendanceReport(row, threshold));
        }
        return reports;
    }

    private List<AttendanceReport> defaulters(List<AttendanceReport> reports) {
        return reports.stream()
                .filter(report -> report.isDefaulter)
                .sorted(Comparator.comparingDouble(report -> report.attendancePercentage))
                .toList();
    }

    public Map<String, Object> getAdminOverview(Long periodId, Long departmentId, Integer semester,
                                                 Long sectionId, Long offeringId) {
        double threshold = getThreshold();
        List<AttendanceReport> reports = loadReports(periodId, departmentId, semester, sectionId, offeringId, threshold);
        Totals all = new Totals();
        Map<String, Totals> departments = new TreeMap<>();
        Map<String, Totals> sections = new TreeMap<>();
        Map<String, Totals> courses = new TreeMap<>();
        Map<String, Integer> semesters = new HashMap<>();
        Map<String, String> names = new HashMap<>();

        for (AttendanceReport report : reports) {
            all.add(report);
            addToGroup(departments, report.department, report);
            addToGroup(sections, report.section, report);
            addToGroup(courses, report.courseCode, report);
            semesters.putIfAbsent(report.section, report.semester);
            names.putIfAbsent(report.courseCode, report.courseName);
        }

        List<Map<String, Object>> departmentStats = new ArrayList<>();
        for (String department : departments.keySet()) {
            Totals totals = departments.get(department);
            Map<String, Object> item = totals.summary();
            item.put("department", department);
            item.put("studentsCount", totals.students.size());
            departmentStats.add(item);
        }

        List<Map<String, Object>> sectionStats = new ArrayList<>();
        for (String section : sections.keySet()) {
            Totals totals = sections.get(section);
            Map<String, Object> item = totals.summary();
            item.put("section", section);
            item.put("semester", semesters.get(section));
            item.put("studentsCount", totals.students.size());
            sectionStats.add(item);
        }

        List<Map<String, Object>> courseStats = new ArrayList<>();
        for (String code : courses.keySet()) {
            Totals totals = courses.get(code);
            Map<String, Object> item = totals.summary();
            item.put("courseCode", code);
            item.put("courseName", names.get(code));
            item.put("conductedLectures", totals.maxLectures);
            courseStats.add(item);
        }

        int lectures = db.count("""
                SELECT COUNT(*) FROM attendance_sessions WHERE submitted_at IS NOT NULL AND status != 'Cancelled'
                """);
        double rate = all.enrollments == 0 ? 0 : all.defaulters * 100.0 / all.enrollments;
        Map<String, Object> overall = Map.of(
                "totalStudents", all.students.size(), "totalEnrollments", all.enrollments,
                "totalConductedLectures", lectures, "averageAttendance", Math.round(all.average() * 100) / 100.0,
                "defaultersCount", all.defaulters, "defaulterRate", Math.round(rate * 10) / 10.0);

        return Map.of("threshold", threshold, "overall", overall, "departmentStats", departmentStats,
                "sectionStats", sectionStats, "courseStats", courseStats, "defaulters", defaulters(reports));
    }

    private void addToGroup(Map<String, Totals> groups, String key, AttendanceReport report) {
        if (!groups.containsKey(key)) {
            groups.put(key, new Totals());
        }
        groups.get(key).add(report);
    }

    public byte[] exportAdminDefaultersCsv(
        Long periodId,
        Long departmentId,
        Integer semester,
        Long sectionId,
        Long offeringId
    ) {
        double threshold = getThreshold();
        List<AttendanceReport> reports = loadReports(periodId, departmentId, semester, sectionId, offeringId, threshold);
        StringBuilder sb = new StringBuilder();
        sb.append("Roll Number,Student Name,Department,Section,Semester,Course Code,Course Name,Faculty,Conducted Lectures,Attended Lectures,Missed Lectures,Attendance %,Threshold,Status,Classes Needed for Threshold\n");

        for (AttendanceReport d : defaulters(reports)) {
            sb.append(escapeCsv(d.roll)).append(",")
              .append(escapeCsv(d.name)).append(",")
              .append(escapeCsv(d.department)).append(",")
              .append(escapeCsv(d.section)).append(",")
              .append(d.semester).append(",")
              .append(escapeCsv(d.courseCode)).append(",")
              .append(escapeCsv(d.courseName)).append(",")
              .append(escapeCsv(d.teacherName)).append(",")
              .append(d.conductedLectures).append(",")
              .append(d.attendedLectures).append(",")
              .append(d.missedLectures).append(",")
              .append(d.attendancePercentage != null ? d.attendancePercentage : "N/A").append(",")
              .append(threshold).append("%,")
              .append("Defaulter").append(",")
              .append(d.classesNeededForThreshold).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public Map<String, Object> getTeacherAnalytics(
        String teacherId,
        Long offeringId,
        LocalDate startDate,
        LocalDate endDate
    ) {
        double threshold = getThreshold();

        // 1. Fetch teacher's assigned offerings
        List<Map<String, Object>> myOfferings = db.rows("""
            SELECT o.id, o.section_id, s.name section_name, c.name course_name, c.code course_code,
                   t.code term, d.code department, s.semester, o.teacher_id
            FROM course_offerings o
            JOIN sections s ON s.id=o.section_id
            JOIN departments d ON d.id=s.department_id
            JOIN courses c ON c.code=o.course_code
            JOIN academic_periods t ON t.id=o.academic_period_id
            WHERE o.teacher_id = ?
            ORDER BY s.name, c.name
            """, teacherId);

        if (myOfferings.isEmpty()) {
            return Map.of(
                "threshold", threshold,
                "offerings", List.of(),
                "roster", List.of(),
                "history", List.of(),
                "summary", Map.of("conducted", 0, "enrolled", 0, "avgPercentage", 0.0, "defaulters", 0)
            );
        }

        // Determine target offering
        long targetOfferingId = ((Number) myOfferings.get(0).get("id")).longValue();
        if (offeringId != null && offeringId > 0) {
            targetOfferingId = offeringId;
        }
        Totals totals = new Totals();
        List<Map<String, Object>> roster = teacherRoster(teacherId, targetOfferingId, threshold, totals);
        List<Map<String, Object>> history = lectureHistory(targetOfferingId, startDate, endDate);
        int conducted = 0;
        for (Map<String, Object> lecture : history) {
            if (lecture.get("submitted_at") != null && !"Cancelled".equals(lecture.get("status"))) {
                conducted++;
            }
        }
        Map<String, Object> summary = Map.of("totalEnrolled", roster.size(), "conductedLectures", conducted,
                "avgPercentage", totals.averageRounded(), "defaultersCount", totals.defaulters);
        return Map.of("threshold", threshold, "selectedOfferingId", targetOfferingId, "offerings", myOfferings,
                "roster", roster, "history", history, "summary", summary);
    }

    private List<Map<String, Object>> teacherRoster(String teacherId, long offeringId, double threshold, Totals totals) {
        int assigned = db.count("SELECT COUNT(*) FROM course_offerings WHERE teacher_id = ? AND id = ?", teacherId, offeringId);
        if (assigned == 0) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Offering is outside your teaching assignments");
        }
        List<Map<String, Object>> roster = db.rows("""
                SELECT * FROM v_student_course_attendance WHERE offering_id = ? AND enrollment_status = 'Enrolled'
                ORDER BY roll
                """, offeringId);
        for (Map<String, Object> row : roster) {
            AttendanceReport report = new AttendanceReport(row, threshold);
            totals.add(report);
            row.put("is_defaulter", report.isDefaulter);
            row.put("shortfall", report.classesNeededForThreshold);
            row.put("status_label", report.status());
        }
        return roster;
    }

    private List<Map<String, Object>> lectureHistory(long targetOfferingId, LocalDate startDate, LocalDate endDate) {
        StringBuilder histSql = new StringBuilder("""
            SELECT s.id, s.session_date, s.session_slot, s.session_type, s.session_topic, s.submitted_at, s.status,
                   COUNT(r.id) total_records,
                   COUNT(CASE WHEN r.status = 'Present' THEN 1 END) present_count,
                   ROUND(100.0 * COUNT(CASE WHEN r.status = 'Present' THEN 1 END) / NULLIF(COUNT(r.id), 0), 1) attendance_pct
            FROM attendance_sessions s
            LEFT JOIN attendance_records r ON r.session_id = s.id
            WHERE s.offering_id = ?
            """);
        List<Object> histParams = new ArrayList<>();
        histParams.add(targetOfferingId);

        if (startDate != null) {
            histSql.append(" AND s.session_date >= ?");
            histParams.add(startDate);
        }
        if (endDate != null) {
            histSql.append(" AND s.session_date <= ?");
            histParams.add(endDate);
        }

        histSql.append(" GROUP BY s.id, s.session_date, s.session_slot, s.session_type, s.session_topic, s.submitted_at, s.status");
        histSql.append(" ORDER BY s.session_date DESC, s.session_slot DESC");

        return db.rows(histSql.toString(), histParams.toArray());
    }

    public byte[] exportTeacherCourseCsv(String teacherId, long offeringId) {
        double threshold = getThreshold();
        List<Map<String, Object>> roster = teacherRoster(teacherId, offeringId, threshold, new Totals());
        StringBuilder sb = new StringBuilder();
        sb.append("Roll Number,Student Name,Email,Gender,Conducted Lectures,Attended Lectures,Missed Lectures,Attendance %,Threshold,Status,Classes Needed for Threshold\n");

        for (Map<String, Object> r : roster) {
            sb.append(escapeCsv((String) r.get("roll"))).append(",")
              .append(escapeCsv((String) r.get("student_name"))).append(",")
              .append(escapeCsv((String) r.get("student_email"))).append(",")
              .append(escapeCsv((String) r.get("gender"))).append(",")
              .append(r.get("conducted_lectures")).append(",")
              .append(r.get("attended_lectures")).append(",")
              .append(r.get("missed_lectures")).append(",")
              .append(r.get("attendance_percentage") != null ? r.get("attendance_percentage") : "N/A").append(",")
              .append(threshold).append("%,")
              .append(r.get("status_label")).append(",")
              .append(r.get("shortfall")).append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public Map<String, Object> getStudentInsights(long studentId) {
        double threshold = getThreshold();

        // 1. Fetch courses the student is actively enrolled in
        List<Map<String, Object>> courses = db.rows("""
                SELECT * FROM v_student_course_attendance WHERE student_id = ? AND enrollment_status = 'Enrolled'
                ORDER BY course_code
                """, studentId);
        Totals totals = new Totals();
        for (Map<String, Object> row : courses) {
            AttendanceReport report = new AttendanceReport(row, threshold);
            totals.add(report);
            row.put("threshold", threshold);
            row.put("status_label", report.status());
            row.put("is_defaulter", report.isDefaulter);
            row.put("classes_needed_for_threshold", report.classesNeededForThreshold);
            row.put("shortfall_note", report.classesNeededForThreshold == -1
                    ? "100% threshold cannot be mathematically achieved once a lecture has been missed"
                    : "Estimate assuming 100% attendance in future eligible lectures");
            row.put("history", db.rows("""
                    SELECT s.id, s.session_date, s.session_slot, s.session_type, s.session_topic,
                           r.status AS attendance_status, s.submitted_at
                    FROM attendance_sessions s JOIN attendance_records r ON r.session_id = s.id
                    WHERE r.enrollment_id = ? AND s.offering_id = ? AND s.submitted_at IS NOT NULL
                      AND s.status != 'Cancelled'
                    ORDER BY s.session_date DESC, s.session_slot DESC LIMIT 20
                    """, report.enrollmentId, report.offeringId));
        }
        return Map.of("threshold", threshold, "overallPercentage", totals.averageRounded(),
                "enrolledCoursesCount", courses.size(), "defaulterCoursesCount", totals.defaulters, "courses", courses);
    }

    private static String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n") || val.contains("\r")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }
}

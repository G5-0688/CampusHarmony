package com.campusharmony.service;

import java.util.*;

/** Calculate the same attendance result for students, teachers, administrators and CSV exports. */
public class AttendanceReport {
    public final long enrollmentId;
    public final long studentId;
    public final long offeringId;
    public final String roll;
    public final String name;
    public final String email;
    public final String gender;
    public final String department;
    public final String section;
    public final int semester;
    public final String courseCode;
    public final String courseName;
    public final String teacherName;
    public final int conductedLectures;
    public final int attendedLectures;
    public final int missedLectures;
    public final Double attendancePercentage;
    public final boolean isDefaulter;
    public final int classesNeededForThreshold;

    public AttendanceReport(Map<String, Object> row, double threshold) {
        enrollmentId = ((Number) row.get("enrollment_id")).longValue();
        studentId = ((Number) row.get("student_id")).longValue();
        offeringId = ((Number) row.get("offering_id")).longValue();
        roll = (String) row.get("roll");
        name = (String) row.get("student_name");
        email = (String) row.get("student_email");
        gender = (String) row.get("gender");
        department = (String) row.get("department_name");
        section = (String) row.get("section_name");
        semester = ((Number) row.get("semester")).intValue();
        courseCode = (String) row.get("course_code");
        courseName = (String) row.get("course_name");
        teacherName = (String) row.get("teacher_name");
        conductedLectures = ((Number) row.get("conducted_lectures")).intValue();
        attendedLectures = ((Number) row.get("attended_lectures")).intValue();
        missedLectures = ((Number) row.get("missed_lectures")).intValue();

        Number percent = (Number) row.get("attendance_percentage");
        attendancePercentage = percent == null ? null : percent.doubleValue();
        isDefaulter = conductedLectures > 0 && percent != null && attendancePercentage < threshold;
        classesNeededForThreshold = isDefaulter ? calculateShortfall(attendedLectures, conductedLectures, threshold) : 0;
    }

    public String status() {
        if (conductedLectures == 0) return "No Lectures Conducted";
        if (isDefaulter) return "Defaulter";
        return "Good Standing";
    }

    public static int calculateShortfall(int attended, int conducted, double threshold) {
        if (conducted == 0 || attended * 100.0 >= threshold * conducted) {
            return 0;
        }
        if (threshold >= 100) {
            return -1; // A missed class makes a perfect record impossible.
        }
        // Solve 100 * (attended + x) >= threshold * (conducted + x) for whole classes x.
        double deficit = threshold * conducted - 100.0 * attended;
        return (int) Math.ceil(deficit / (100.0 - threshold));
    }

    /** Count a student once even if they have several course enrollments. */
    static class Totals {
        final Set<Long> students = new HashSet<>();
        int enrollments;
        int defaulters;
        int maxLectures;
        private int graded;
        private double sum;

        void add(AttendanceReport report) {
            students.add(report.studentId);
            enrollments++;
            maxLectures = Math.max(maxLectures, report.conductedLectures);
            if (report.isDefaulter) {
                defaulters++;
            }
            if (report.conductedLectures > 0 && report.attendancePercentage != null) {
                sum += report.attendancePercentage;
                graded++;
            }
        }

        double average() {
            return graded == 0 ? 0 : sum / graded;
        }

        double averageRounded() {
            return Math.round(average() * 10) / 10.0;
        }

        Map<String, Object> summary() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("totalEnrollments", enrollments);
            result.put("avgAttendance", averageRounded());
            result.put("defaultersCount", defaulters);
            return result;
        }
    }
}

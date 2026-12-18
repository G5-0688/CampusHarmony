package com.campusharmony.service;

import com.campusharmony.dao.Database;
import com.campusharmony.dto.StatCardResponse;
import com.campusharmony.entity.Activity;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final Database db;

    public DashboardService(Database db) {
        this.db = db;
    }

    public List<StatCardResponse> getStats(String teacherId) {
        String teacher = teacherId == null || teacherId.isBlank() ? null : teacherId.trim();
        List<Map<String, Object>> students = db.rows("""
                SELECT a.present_days, a.total_days FROM students s
                LEFT JOIN attendance a ON a.student_id = s.id WHERE s.teacher_id <=> ?
                """, teacher);
        int sum = 0;
        int marked = 0;
        int low = 0;
        for (Map<String, Object> row : students) {
            Integer days = (Integer) row.get("total_days");
            if (days == null || days == 0) {
                continue;
            }
            int percent = Math.round(100f * (int) row.get("present_days") / days);
            sum += percent;
            marked++;
            if (percent < 75) {
                low++;
            }
        }

        String subject = "All subjects";
        String details = "College ERP";
        if (teacher != null) {
            List<Map<String, Object>> teachers = db.rows("""
                    SELECT t.id, COALESCE(s.label, t.subject) AS subject FROM teachers t
                    LEFT JOIN subjects s ON s.subject_key = t.subject WHERE t.id = ?
                    """, teacher);
            if (!teachers.isEmpty()) {
                subject = (String) teachers.get(0).get("subject");
                details = "Teacher ID " + teachers.get(0).get("id");
            }
        }

        List<String> courses = db.select("SELECT status FROM courses WHERE ? IS NULL OR teacher_id = ?",
                row -> row.getString("status"), teacher, teacher);
        long ongoing = courses.stream().filter("Ongoing"::equalsIgnoreCase).count();
        String average = marked == 0 ? "—" : Math.round((float) sum / marked) + "%";
        String caption = marked == 0 ? "No attendance marked yet" : "Across your students";
        String classInfo = students.isEmpty() ? "Add students to begin" : "In your class list";
        return List.of(
                new StatCardResponse("students", "Total Students", students.size(), classInfo, "👥"),
                new StatCardResponse("subject", "My Subject", subject, details, "🎓"),
                new StatCardResponse("courses", "My Courses", courses.size(), ongoing + " ongoing", "📚"),
                new StatCardResponse("attendance", "Average Attendance", average, caption, "📈"),
                new StatCardResponse("low", "Low Attendance", low, "Students below 75%", "⚠️"));
    }

    private Activity readActivity(ResultSet row) throws SQLException {
        Activity activity = new Activity(row.getString("text"), row.getString("type"), row.getString("teacher_id"));
        activity.setId(row.getLong("id"));
        activity.setCreatedAt(row.getObject("created_at", LocalDateTime.class));
        return activity;
    }

    public List<Activity> getRecentActivities(String teacherId) {
        String teacher = teacherId == null ? null : teacherId.trim();
        List<Activity> activities = db.select("""
                SELECT * FROM activities WHERE teacher_id IS NULL OR teacher_id = ?
                ORDER BY created_at DESC LIMIT 8
                """, this::readActivity, teacher);
        for (Activity activity : activities) {
            activity.setTime(timeAgo(activity.getCreatedAt()));
        }
        return activities;
    }

    private String timeAgo(LocalDateTime createdAt) {
        if (createdAt == null) return "Recently";
        Duration age = Duration.between(createdAt, LocalDateTime.now());
        long minutes = age.toMinutes();
        long hours = age.toHours();
        if (minutes < 1) return "Just now";
        if (minutes < 60) return minutes + (minutes == 1 ? " min ago" : " mins ago");
        if (hours < 24) return hours + (hours == 1 ? " hour ago" : " hours ago");
        if (age.toDays() == 1) return "Yesterday";
        return age.toDays() + " days ago";
    }

    @Transactional
    public Activity logActivity(String text, String type, String teacherId) {
        long id = db.insert("INSERT INTO activities(text, type, teacher_id) VALUES (?, ?, ?)",
                text, type == null ? "notice" : type, teacherId);
        return db.select("SELECT * FROM activities WHERE id = ?", this::readActivity, id).get(0);
    }

    public void deleteActivity(long id) {
        db.update("DELETE FROM activities WHERE id = ?", id);
    }
}

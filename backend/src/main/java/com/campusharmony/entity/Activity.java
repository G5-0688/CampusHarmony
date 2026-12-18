package com.campusharmony.entity;

import java.time.LocalDateTime;

public class Activity {
    private Long id;
    private String text;
    private String type = "notice"; // 'enroll', 'edit', 'notice', 'course', 'attendance', 'marks'
    private String teacherId;
    private LocalDateTime createdAt;
    private String time; // Relative time string e.g. "2 hours ago"

    public Activity() {
    }

    public Activity(String text, String type, String teacherId) {
        this.text = text;
        this.type = type != null ? type : "notice";
        this.teacherId = teacherId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
}

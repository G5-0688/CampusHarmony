package com.campusharmony.entity;

import java.time.LocalDateTime;

public class Attendance {
    private Long id;
    private Long studentId;
    private Integer totalDays = 0;
    private Integer presentDays = 0;
    private Integer absentDays = 0;
    private String lastMarked = "—";
    private LocalDateTime updatedAt;

    // Transient fields for frontend convenience
    private String name;
    private String roll;
    private String department;

    public Attendance() {
    }

    public Attendance(Long studentId, Integer totalDays, Integer presentDays, Integer absentDays, String lastMarked) {
        this.studentId = studentId;
        this.totalDays = totalDays != null ? totalDays : 0;
        this.presentDays = presentDays != null ? presentDays : 0;
        this.absentDays = absentDays != null ? absentDays : 0;
        this.lastMarked = lastMarked != null ? lastMarked : "—";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public Integer getTotalDays() { return totalDays; }
    public void setTotalDays(Integer totalDays) { this.totalDays = totalDays; }

    public Integer getPresentDays() { return presentDays; }
    public void setPresentDays(Integer presentDays) { this.presentDays = presentDays; }

    public Integer getAbsentDays() { return absentDays; }
    public void setAbsentDays(Integer absentDays) { this.absentDays = absentDays; }

    public String getLastMarked() { return lastMarked; }
    public void setLastMarked(String lastMarked) { this.lastMarked = lastMarked; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRoll() { return roll; }
    public void setRoll(String roll) { this.roll = roll; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
}

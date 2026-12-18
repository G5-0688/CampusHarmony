package com.campusharmony.entity;

import java.time.LocalDateTime;

public class AttendanceRecord {
    private Long id;
    private Long sessionId;
    private Long enrollmentId;
    private Long studentId;
    private String courseCode;
    private Integer academicPeriodId;
    private String status; // 'Present', 'Absent'
    private String remarks;
    private LocalDateTime createdAt;

    public AttendanceRecord() {
    }

    public AttendanceRecord(Long sessionId, Long enrollmentId, Long studentId,
                            String courseCode, Integer academicPeriodId, String status, String remarks) {
        this.sessionId = sessionId;
        this.enrollmentId = enrollmentId;
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.academicPeriodId = academicPeriodId;
        this.status = status;
        this.remarks = remarks;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSessionId() { return sessionId; }
    public void setSessionId(Long sessionId) { this.sessionId = sessionId; }

    public Long getEnrollmentId() { return enrollmentId; }
    public void setEnrollmentId(Long enrollmentId) { this.enrollmentId = enrollmentId; }

    public Long getStudentId() { return studentId; }
    public void setStudentId(Long studentId) { this.studentId = studentId; }

    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }

    public Integer getAcademicPeriodId() { return academicPeriodId; }
    public void setAcademicPeriodId(Integer academicPeriodId) { this.academicPeriodId = academicPeriodId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

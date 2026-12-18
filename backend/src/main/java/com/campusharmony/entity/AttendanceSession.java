package com.campusharmony.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class AttendanceSession {
    private Long id;
    private String courseCode;
    private Integer academicPeriodId;
    private String teacherId;
    private Long offeringId;

    private LocalDate sessionDate;
    private Integer sessionSlot = 1;
    private String sessionType = "Lecture"; // 'Lecture', 'Lab', 'Tutorial'
    private String sessionTopic;
    private LocalDateTime createdAt;

    public AttendanceSession() {
    }

    public AttendanceSession(String courseCode, Integer academicPeriodId, String teacherId,
                             LocalDate sessionDate, Integer sessionSlot, String sessionType, String sessionTopic) {
        this.courseCode = courseCode;
        this.academicPeriodId = academicPeriodId;
        this.teacherId = teacherId;
        this.sessionDate = sessionDate;
        this.sessionSlot = sessionSlot != null ? sessionSlot : 1;
        this.sessionType = sessionType != null ? sessionType : "Lecture";
        this.sessionTopic = sessionTopic;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCourseCode() { return courseCode; }
    public void setCourseCode(String courseCode) { this.courseCode = courseCode; }

    public Integer getAcademicPeriodId() { return academicPeriodId; }
    public void setAcademicPeriodId(Integer academicPeriodId) { this.academicPeriodId = academicPeriodId; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public LocalDate getSessionDate() { return sessionDate; }
    public void setSessionDate(LocalDate sessionDate) { this.sessionDate = sessionDate; }

    public Integer getSessionSlot() { return sessionSlot; }
    public void setSessionSlot(Integer sessionSlot) { this.sessionSlot = sessionSlot; }

    public String getSessionType() { return sessionType; }
    public void setSessionType(String sessionType) { this.sessionType = sessionType; }

    public String getSessionTopic() { return sessionTopic; }
    public void setSessionTopic(String sessionTopic) { this.sessionTopic = sessionTopic; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getOfferingId() { return offeringId; }
    public void setOfferingId(Long offeringId) { this.offeringId = offeringId; }
}

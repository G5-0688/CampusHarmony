package com.campusharmony.entity;

import java.time.LocalDateTime;

public class Course {
    private String code; // e.g. 'CS501'
    private String name;
    private String faculty;
    private Integer departmentId = 1;
    private String subjectKey = "computerScience";
    private Integer credits;
    private Integer semester;
    private String status = "Upcoming"; // 'Ongoing', 'Completed', 'Upcoming'
    private String teacherId;
    private LocalDateTime createdAt;
    private Integer totalStudents; // Calculated field for course cards

    public Course() {
    }

    public Course(String code, String name, String faculty, Integer credits, Integer semester, String status, String teacherId) {
        this.code = code;
        this.name = name;
        this.faculty = faculty;
        this.credits = credits;
        this.semester = semester;
        this.status = status != null ? status : "Upcoming";
        this.teacherId = teacherId;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getFaculty() { return faculty; }
    public void setFaculty(String faculty) { this.faculty = faculty; }

    public Integer getDepartmentId() { return departmentId; }
    public void setDepartmentId(Integer departmentId) { this.departmentId = departmentId; }

    public String getSubjectKey() { return subjectKey; }
    public void setSubjectKey(String subjectKey) { this.subjectKey = subjectKey; }

    public Integer getCredits() { return credits; }
    public void setCredits(Integer credits) { this.credits = credits; }

    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Integer getTotalStudents() { return totalStudents; }
    public void setTotalStudents(Integer totalStudents) { this.totalStudents = totalStudents; }
}

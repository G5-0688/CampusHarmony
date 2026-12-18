package com.campusharmony.entity;

import java.time.LocalDateTime;

public class Teacher {
    private String id; // e.g. 'T-1001'
    private String name;
    private Integer departmentId = 1;
    private String subject; // subjectKey e.g. 'computerScience'
    private String workspace = "demo"; // 'demo' or 'own'
    private LocalDateTime createdAt;

    public Teacher() {
    }

    public Teacher(String id, String name, String subject, String workspace) {
        this.id = id;
        this.name = name;
        this.subject = subject;
        this.workspace = workspace != null ? workspace : "demo";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getDepartmentId() { return departmentId; }
    public void setDepartmentId(Integer departmentId) { this.departmentId = departmentId; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getWorkspace() { return workspace; }
    public void setWorkspace(String workspace) { this.workspace = workspace; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

package com.campusharmony.security;

import java.io.Serializable;

/** Only these fields are stored in the session and returned by /api/auth/me. */
public class Identity implements Serializable {
    private final String login;
    private final String name;
    private final String role;
    private final String teacherId;
    private final Long studentId;

    public Identity(String login, String name, String role, String teacherId, Long studentId) {
        this.login = login;
        this.name = name;
        this.role = role;
        this.teacherId = teacherId;
        this.studentId = studentId;
    }

    public String getLogin() { return login; }
    public String getName() { return name; }
    public String getRole() { return role; }
    public String getTeacherId() { return teacherId; }
    public Long getStudentId() { return studentId; }
}

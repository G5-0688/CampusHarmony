package com.campusharmony.entity;

public class Subject {
    private String subjectKey;
    private String label;

    public Subject() {
    }

    public Subject(String subjectKey, String label) {
        this.subjectKey = subjectKey;
        this.label = label;
    }

    public String getSubjectKey() { return subjectKey; }
    public void setSubjectKey(String subjectKey) { this.subjectKey = subjectKey; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
}

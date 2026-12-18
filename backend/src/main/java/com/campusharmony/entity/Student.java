package com.campusharmony.entity;

public class Student extends BaseEntity {
    private Long id;
    private String roll;
    private String name;
    private Integer departmentId = 1;
    private String department;
    private Integer semester;
    private String email;
    private String phone;
    private String status = "Active"; // 'Active', 'Probation', 'Inactive'
    private String gender; // 'Male', 'Female', 'Other'
    private String address;
    private String teacherId; // null for demo, or T-xxx for custom teacher
    private Integer attendance; // Dynamic percentage for UI convenience

    public Student() {
    }

    public Student(String roll, String name, String department, Integer semester,
                   String email, String phone, String status, String gender, String address, String teacherId) {
        this.roll = roll;
        this.name = name;
        this.department = department;
        this.semester = semester;
        this.email = email;
        this.phone = phone;
        this.status = status != null ? status : "Active";
        this.gender = gender;
        this.address = address;
        this.teacherId = teacherId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRoll() { return roll; }
    public void setRoll(String roll) { this.roll = roll; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getDepartmentId() { return departmentId; }
    public void setDepartmentId(Integer departmentId) { this.departmentId = departmentId; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public Integer getSemester() { return semester; }
    public void setSemester(Integer semester) { this.semester = semester; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public Integer getAttendance() { return attendance; }
    public void setAttendance(Integer attendance) { this.attendance = attendance; }
}

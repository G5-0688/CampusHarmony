package com.campusharmony.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

/** The fields of each class match the JSON sent by the corresponding form. */
public class AcademicRequests {
    public static class Section {
        @NotBlank public String name;
        @Positive public int departmentId;
        @Positive public int termId;
        @Min(1) @Max(8) public int semester;
    }

    public static class Faculty {
        @NotBlank public String login;
        @NotBlank public String name;
        @NotBlank public String password;
        @Positive public int departmentId;
        @NotBlank public String subject;
    }

    public static class Offering {
        @Positive public long sectionId;
        @NotBlank public String courseCode;
        @NotBlank public String teacherId;
    }

    public static class Registration {
        @Positive public long sectionId;
        @NotBlank public String roll;
        @NotBlank public String name;
        @NotBlank @Email public String email;
        @NotBlank public String phone;
        @NotNull @Pattern(regexp = "Male|Female|Other") public String gender;
        @NotBlank public String password;
    }

    public static class Lecture {
        @Positive public long offeringId;
        @NotNull public LocalDate date;
        @Min(1) @Max(10) public int period;
    }

    public static class Mark {
        @Positive public long enrollmentId;
        @NotNull @Pattern(regexp = "Present|Absent") public String status;
    }

    public static class Submission {
        @NotEmpty public List<@NotNull @Valid Mark> records;
    }
}

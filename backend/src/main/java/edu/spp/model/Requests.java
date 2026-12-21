package edu.spp.model;

import jakarta.validation.constraints.*;
import java.util.List;

public final class Requests {
    private Requests() {}
    public record Login(@NotBlank @Email String email, @NotBlank String password) {}
    public record Password(@NotBlank String currentPassword, @NotBlank @Size(min=10,max=100) String newPassword) {}
    public record User(Long id, @NotBlank @Email String email, @NotBlank String name,
        @NotBlank @Pattern(regexp="ADMIN|FACULTY|STUDENT") String role, Boolean active,
        @Size(min=10,max=100) String temporaryPassword, String rollNo, Integer batchYear, String section, Boolean lateralEntry) {}
    public record Subject(@NotBlank String code,@NotBlank String name,@Min(1) @Max(10) int credits,@Min(1) @Max(3) int semesterNo) {}
    public record Term(@NotBlank String name,@NotBlank String startDate,@NotBlank @Pattern(regexp="PLANNED|IN_PROGRESS|COMPLETED") String status) {}
    public record Offering(@Positive long subjectId,@Positive long termId,@NotBlank String section,@Positive long facultyId) {}
    public record Enrollment(@NotEmpty List<Long> studentIds) {}
    public record Session(@NotBlank String date,@Min(1) @Max(16) int weekNo) {}
    public record Assessment(@NotBlank @Pattern(regexp="QUIZ|ASSIGNMENT|MIDTERM|END_SEM") String type,@NotBlank String title,
        @Positive double maxMarks,@DecimalMin("0.001") @DecimalMax("100") double weight,@NotBlank String dueDate,@Min(1) @Max(16) int weekNo) {}
    public record Attendance(@Positive long studentId,@NotBlank @Pattern(regexp="PRESENT|ABSENT|LATE|EXCUSED") String status) {}
    public record Score(@Positive long studentId,@PositiveOrZero double marks,String submittedAt,@NotBlank @Pattern(regexp="SUBMITTED|LATE|MISSING") String status) {}
    public record Alert(@NotBlank @Pattern(regexp="ACKNOWLEDGED|RESOLVED") String status,@Size(max=1000) String note) {}
    public record Settings(@DecimalMin("1") @DecimalMax("100") double atRiskBelow,@DecimalMin("1") @DecimalMax("99") double attendanceRequired,@Min(0) @Max(16) Integer currentWeekOverride) {}
    public record WhatIf(@DecimalMin("0") @DecimalMax("100") double attendance_pct,@DecimalMin("0") @DecimalMax("100") double upcoming_quiz_pct,@DecimalMin("0") @DecimalMax("100") double upcoming_assignment_pct) {}
}

package com.admitflow.application;

import com.admitflow.course.Course;
import com.admitflow.institution.Institution;
import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "academic_session", nullable = false, length = 20)
    private String academicSession;

    @Column(name = "student_name", nullable = false, length = 150)
    private String studentName;

    @Column(name = "student_phone", nullable = false, length = 30)
    private String studentPhone;

    @Column(name = "normalized_student_phone", nullable = false, length = 10)
    private String normalizedStudentPhone;

    @Column(name = "parent_phone", length = 30)
    private String parentPhone;

    @Column(name = "student_email", length = 255)
    private String studentEmail;

    @Column(name = "application_status", nullable = false, length = 30)
    private String applicationStatus = "SUBMITTED";

    @Column(name = "access_token_hash", nullable = false, length = 64)
    private String accessTokenHash;

    @Column(name = "created_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    protected Application() {
    }

    public Application(
            Institution institution,
            Course course,
            String academicSession,
            String studentName,
            String studentPhone,
            String normalizedStudentPhone,
            String parentPhone,
            String studentEmail,
            String accessTokenHash) {

        this.institution = institution;
        this.course = course;
        this.academicSession = academicSession;
        this.studentName = studentName;
        this.studentPhone = studentPhone;
        this.normalizedStudentPhone = normalizedStudentPhone;
        this.parentPhone = parentPhone;
        this.studentEmail = studentEmail;
        this.applicationStatus = "SUBMITTED";
        this.accessTokenHash = accessTokenHash;
    }

    public Long getId() { return id; }
    public Institution getInstitution() { return institution; }
    public Course getCourse() { return course; }
    public String getAcademicSession() { return academicSession; }
    public String getStudentName() { return studentName; }
    public String getStudentPhone() { return studentPhone; }
    public String getNormalizedStudentPhone() { return normalizedStudentPhone; }
    public String getParentPhone() { return parentPhone; }
    public String getStudentEmail() { return studentEmail; }
    public String getApplicationStatus() { return applicationStatus; }
    public String getAccessTokenHash() { return accessTokenHash; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
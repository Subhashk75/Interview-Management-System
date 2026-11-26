package com.ims.backend.modules.recruitment.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.users.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "candidate_profiles",
    indexes = {
        @Index(name = "idx_candidates_email", columnList = "email"),
        @Index(name = "idx_candidates_name", columnList = "last_name, first_name")
    }
)
public class CandidateProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email", nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "current_company", length = 150)
    private String currentCompany;

    @Column(name = "current_title", length = 150)
    private String currentTitle;

    @Column(name = "experience_years", precision = 4, scale = 1)
    private BigDecimal experienceYears;

    @Column(name = "resume_url", length = 500)
    private String resumeUrl;

    @Column(name = "resume_filename", length = 255)
    private String resumeFilename;

    @Column(name = "skills_summary", columnDefinition = "TEXT")
    private String skillsSummary;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @Column(name = "portfolio_url", length = 255)
    private String portfolioUrl;

    @Builder.Default
    @Column(name = "source", nullable = false, length = 50)
    private String source = "CAREER_PORTAL"; // CAREER_PORTAL, REFERRAL, AGENCY, LINKEDIN

    public String getFullName() {
        return firstName + " " + lastName;
    }
}

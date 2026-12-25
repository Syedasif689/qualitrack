
package com.qualitrack.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analyses")
public class Analysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "project_name", nullable = false, length = 150)
    private String projectName;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private SourceType sourceType;

    @Column(name = "repository_url", length = 2048)
    private String repositoryUrl;
    @Column(name = "public_analysis_consent", nullable = false)
private boolean publicAnalysisConsent = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnalysisStatus status = AnalysisStatus.PENDING;

    @Column(length = 100)
    private String language;

    @Column(name = "sonar_project_key", length = 255)
    private String sonarProjectKey;

    @Column(name = "sonar_ce_task_id", length = 255)
private String sonarCeTaskId;
   @Column(name = "completion_retry_count", nullable = false)
private Integer completionRetryCount = 0;

    @Column(name = "failure_reason", length = 2000)
private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public Analysis() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public void setSourceType(SourceType sourceType) {
        this.sourceType = sourceType;
    }

    public String getRepositoryUrl() {
        return repositoryUrl;
    }

    public void setRepositoryUrl(String repositoryUrl) {
        this.repositoryUrl = repositoryUrl;
    }

    public AnalysisStatus getStatus() {
        return status;
    }

    public void setStatus(AnalysisStatus status) {
        this.status = status;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getSonarProjectKey() {
        return sonarProjectKey;
    }

    public void setSonarProjectKey(String sonarProjectKey) {
        this.sonarProjectKey = sonarProjectKey;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public boolean isPublicAnalysisConsent() {
    return publicAnalysisConsent;
}

public void setPublicAnalysisConsent(boolean publicAnalysisConsent) {
    this.publicAnalysisConsent = publicAnalysisConsent;
}
public String getFailureReason() {
    return failureReason;
}

public void setFailureReason(String failureReason) {
    this.failureReason = failureReason;
}

public String getSonarCeTaskId() {
    return sonarCeTaskId;
}

public void setSonarCeTaskId(String sonarCeTaskId) {
    this.sonarCeTaskId = sonarCeTaskId;
}

public Integer getCompletionRetryCount() {
    return completionRetryCount;
}

public void setCompletionRetryCount(Integer completionRetryCount) {
    this.completionRetryCount = completionRetryCount;
}
}

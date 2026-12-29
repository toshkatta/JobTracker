package com.todoratanasov.jobtracker.entity;

import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "job_applications")
public class JobApplication {

  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @Column(nullable = false, length = 100)
  private String company;

  @Column(nullable = false, length = 100)
  private String position;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private JobApplicationStatus status;

  private Integer salary;

  @Column(nullable = false)
  private Instant appliedOn;

  @Embedded
  private Timestamps timestamps;

  // Worked out by the database in every query that loads a job application, never stored. The list's filter uses it
  // too, so the two can't disagree. EXISTS rather than a join, so several important notes still give one row.
  // The bare id is this job application's: Hibernate puts the outer table's alias on every column without one.
  @Formula("exists (select 1 from notes n where n.job_application_id = id and n.important)")
  private boolean hasImportantNote;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, updatable = false)
  private User owner;

  protected JobApplication() {
  }

  public JobApplication(
      User owner,
      String company,
      String position,
      JobApplicationStatus status,
      Integer salary,
      Instant appliedOn
  ) {
    this.owner = owner;
    assignFields(company, position, status, salary, appliedOn);
    this.timestamps = Timestamps.start();
  }

  public void replace(String company, String position, JobApplicationStatus status, Integer salary, Instant appliedOn) {
    assignFields(company, position, status, salary, appliedOn);
    timestamps.touch();
  }

  public UUID getId() {
    return id;
  }

  public String getCompany() {
    return company;
  }

  public String getPosition() {
    return position;
  }

  public JobApplicationStatus getStatus() {
    return status;
  }

  public Integer getSalary() {
    return salary;
  }

  public Instant getAppliedOn() {
    return appliedOn;
  }

  public Instant getCreatedAt() {
    return timestamps.getCreatedAt();
  }

  public Instant getUpdatedAt() {
    return timestamps.getUpdatedAt();
  }

  /** As of when this was loaded; false for a new one, which has no notes yet. */
  public boolean hasImportantNote() {
    return hasImportantNote;
  }

  // Private, so the constructor never calls a method that a subclass (such as a Hibernate proxy) could override.
  private void assignFields(
      String company,
      String position,
      JobApplicationStatus status,
      Integer salary,
      Instant appliedOn
  ) {
    this.company = company;
    this.position = position;
    this.status = status;
    this.salary = salary;
    this.appliedOn = StoredInstant.of(appliedOn);
  }
}

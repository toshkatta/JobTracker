package com.todoratanasov.jobtracker.entity;

import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import jakarta.persistence.Column;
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
import java.time.temporal.ChronoUnit;
import java.util.UUID;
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
  }

  public void replace(String company, String position, JobApplicationStatus status, Integer salary, Instant appliedOn) {
    assignFields(company, position, status, salary, appliedOn);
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
    // Postgres keeps microseconds, so finer input would differ between this response and a later read.
    this.appliedOn = appliedOn.truncatedTo(ChronoUnit.MICROS);
  }
}

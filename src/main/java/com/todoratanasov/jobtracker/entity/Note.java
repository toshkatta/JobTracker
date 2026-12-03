package com.todoratanasov.jobtracker.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "notes")
public class Note {

  @Id
  @GeneratedValue
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "job_application_id", nullable = false)
  private JobApplication jobApplication;

  @Column(nullable = false, length = 2000)
  private String content;

  @Column(nullable = false)
  private boolean important;

  @Embedded
  private Timestamps timestamps;

  protected Note() {
  }

  public Note(JobApplication jobApplication, String content, boolean important) {
    this.jobApplication = jobApplication;
    this.content = content;
    this.important = important;
    this.timestamps = Timestamps.start();
  }

  public void edit(String content, boolean important) {
    this.content = content;
    this.important = important;
    timestamps.touch();
  }

  public UUID getId() {
    return id;
  }

  public JobApplication getJobApplication() {
    return jobApplication;
  }

  public String getContent() {
    return content;
  }

  public boolean isImportant() {
    return important;
  }

  public Instant getCreatedAt() {
    return timestamps.getCreatedAt();
  }

  public Instant getUpdatedAt() {
    return timestamps.getUpdatedAt();
  }
}

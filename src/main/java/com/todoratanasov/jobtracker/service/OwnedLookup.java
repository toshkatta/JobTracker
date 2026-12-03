package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.entity.Note;
import com.todoratanasov.jobtracker.error.JobApplicationNotFoundException;
import com.todoratanasov.jobtracker.error.NoteNotFoundException;
import com.todoratanasov.jobtracker.repository.JobApplicationRepository;
import com.todoratanasov.jobtracker.repository.NoteRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Loads a user's own data. Every query includes the owner, so data that is missing and data that belongs to someone
 * else look the same: a not-found exception, which becomes a 404. Call it inside the caller's transaction.
 */
@Component
public class OwnedLookup {

  private final JobApplicationRepository jobApplicationRepository;
  private final NoteRepository noteRepository;

  public OwnedLookup(JobApplicationRepository jobApplicationRepository, NoteRepository noteRepository) {
    this.jobApplicationRepository = jobApplicationRepository;
    this.noteRepository = noteRepository;
  }

  public JobApplication jobApplication(UUID ownerId, UUID jobApplicationId) {
    return jobApplicationRepository.findByIdAndOwnerId(jobApplicationId, ownerId)
        .orElseThrow(() -> new JobApplicationNotFoundException(jobApplicationId));
  }

  public Note note(UUID ownerId, UUID jobApplicationId, UUID noteId) {
    return noteRepository.findByIdAndJobApplicationIdAndJobApplicationOwnerId(noteId, jobApplicationId, ownerId)
        .orElseThrow(() -> new NoteNotFoundException(noteId));
  }
}

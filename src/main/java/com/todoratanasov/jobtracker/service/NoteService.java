package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.entity.Note;
import com.todoratanasov.jobtracker.error.JobApplicationNotFoundException;
import com.todoratanasov.jobtracker.error.NoteNotFoundException;
import com.todoratanasov.jobtracker.model.NoteRequest;
import com.todoratanasov.jobtracker.model.NoteResponse;
import com.todoratanasov.jobtracker.repository.JobApplicationRepository;
import com.todoratanasov.jobtracker.repository.NoteRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoteService {

  private final NoteRepository noteRepository;
  private final JobApplicationRepository jobApplicationRepository;

  public NoteService(NoteRepository noteRepository, JobApplicationRepository jobApplicationRepository) {
    this.noteRepository = noteRepository;
    this.jobApplicationRepository = jobApplicationRepository;
  }

  @Transactional(readOnly = true)
  public List<NoteResponse> findAll(UUID ownerId, UUID jobApplicationId) {
    getJobApplicationOrThrow(ownerId, jobApplicationId);
    return noteRepository.findByJobApplicationIdOrderByTimestampsCreatedAtAsc(jobApplicationId).stream()
        .map(NoteResponse::from)
        .toList();
  }

  @Transactional
  public NoteResponse create(UUID ownerId, UUID jobApplicationId, NoteRequest request) {
    var jobApplication = getJobApplicationOrThrow(ownerId, jobApplicationId);
    var note = new Note(jobApplication, request.content(), Boolean.TRUE.equals(request.important()));
    return NoteResponse.from(noteRepository.save(note));
  }

  @Transactional
  public NoteResponse edit(UUID ownerId, UUID jobApplicationId, UUID noteId, NoteRequest request) {
    var note = getNoteOrThrow(ownerId, jobApplicationId, noteId);
    note.edit(request.content(), Boolean.TRUE.equals(request.important()));
    return NoteResponse.from(note);
  }

  @Transactional
  public void delete(UUID ownerId, UUID jobApplicationId, UUID noteId) {
    noteRepository.delete(getNoteOrThrow(ownerId, jobApplicationId, noteId));
  }

  private Note getNoteOrThrow(UUID ownerId, UUID jobApplicationId, UUID noteId) {
    getJobApplicationOrThrow(ownerId, jobApplicationId);
    return noteRepository.findByIdAndJobApplicationId(noteId, jobApplicationId)
        .orElseThrow(() -> new NoteNotFoundException(noteId));
  }

  private JobApplication getJobApplicationOrThrow(UUID ownerId, UUID jobApplicationId) {
    return jobApplicationRepository.findByIdAndOwnerId(jobApplicationId, ownerId)
        .orElseThrow(() -> new JobApplicationNotFoundException(jobApplicationId));
  }
}

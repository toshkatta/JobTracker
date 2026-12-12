package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.entity.Note;
import com.todoratanasov.jobtracker.model.NoteRequest;
import com.todoratanasov.jobtracker.model.NoteResponse;
import com.todoratanasov.jobtracker.repository.NoteRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoteService {

  private final NoteRepository noteRepository;
  private final OwnedLookup ownedLookup;

  public NoteService(NoteRepository noteRepository, OwnedLookup ownedLookup) {
    this.noteRepository = noteRepository;
    this.ownedLookup = ownedLookup;
  }

  @Transactional(readOnly = true)
  public List<NoteResponse> findAll(UUID ownerId, UUID jobApplicationId) {
    ownedLookup.jobApplication(ownerId, jobApplicationId);
    return noteRepository.findByJobApplicationIdOrderByTimestampsCreatedAtAsc(jobApplicationId)
        .stream()
        .map(NoteResponse::from)
        .toList();
  }

  @Transactional
  public NoteResponse create(UUID ownerId, UUID jobApplicationId, NoteRequest request) {
    var jobApplication = ownedLookup.jobApplication(ownerId, jobApplicationId);
    var note = new Note(jobApplication, request.content(), Boolean.TRUE.equals(request.important()));
    return NoteResponse.from(noteRepository.save(note));
  }

  @Transactional
  public NoteResponse edit(UUID ownerId, UUID jobApplicationId, UUID noteId, NoteRequest request) {
    var note = ownedLookup.note(ownerId, jobApplicationId, noteId);
    note.edit(request.content(), Boolean.TRUE.equals(request.important()));
    return NoteResponse.from(note);
  }

  @Transactional
  public void delete(UUID ownerId, UUID jobApplicationId, UUID noteId) {
    noteRepository.delete(ownedLookup.note(ownerId, jobApplicationId, noteId));
  }
}

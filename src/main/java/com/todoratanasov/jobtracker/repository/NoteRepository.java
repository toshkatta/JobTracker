package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.Note;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<Note, UUID> {

  List<Note> findByJobApplicationIdOrderByTimestampsCreatedAtAsc(UUID jobApplicationId);

  Optional<Note> findByIdAndJobApplicationIdAndJobApplicationOwnerId(UUID id, UUID jobApplicationId, UUID ownerId);
}

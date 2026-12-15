package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.JobApplication;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JobApplicationRepository
    extends JpaRepository<JobApplication, UUID>, JpaSpecificationExecutor<JobApplication> {

  Optional<JobApplication> findByIdAndOwnerId(UUID id, UUID ownerId);
}

package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.error.InvalidSortException;
import com.todoratanasov.jobtracker.error.JobApplicationNotFoundException;
import com.todoratanasov.jobtracker.model.JobApplicationRequest;
import com.todoratanasov.jobtracker.model.JobApplicationResponse;
import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import com.todoratanasov.jobtracker.repository.JobApplicationRepository;
import com.todoratanasov.jobtracker.repository.UserRepository;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobApplicationService {

  private final JobApplicationRepository jobApplicationRepository;
  private final UserRepository userRepository;

  public JobApplicationService(JobApplicationRepository jobApplicationRepository, UserRepository userRepository) {
    this.jobApplicationRepository = jobApplicationRepository;
    this.userRepository = userRepository;
  }

  @Transactional(readOnly = true)
  public Page<JobApplicationResponse> findAll(UUID ownerId, @Nullable JobApplicationStatus status, Pageable pageable) {
    pageable.getSort().forEach(order -> {
      if (!JobApplicationResponse.SORTABLE_FIELDS.contains(order.getProperty())) {
        throw new InvalidSortException(order.getProperty());
      }
    });

    Page<JobApplication> page = (status == null)
        ? jobApplicationRepository.findByOwnerId(ownerId, pageable)
        : jobApplicationRepository.findByOwnerIdAndStatus(ownerId, status, pageable);

    return page.map(JobApplicationResponse::from);
  }

  @Transactional(readOnly = true)
  public JobApplicationResponse getById(UUID ownerId, UUID id) {
    return JobApplicationResponse.from(getJobApplicationOrThrow(ownerId, id));
  }

  @Transactional
  public JobApplicationResponse create(UUID ownerId, JobApplicationRequest request) {
    var owner = userRepository.getReferenceById(ownerId);
    var entity = new JobApplication(
        owner,
        request.company(),
        request.position(),
        request.status(),
        request.salary(),
        request.appliedOn()
    );

    return JobApplicationResponse.from(jobApplicationRepository.save(entity));
  }

  @Transactional
  public JobApplicationResponse replace(UUID ownerId, UUID id, JobApplicationRequest request) {
    var entity = getJobApplicationOrThrow(ownerId, id);
    entity.replace(
        request.company(),
        request.position(),
        request.status(),
        request.salary(),
        request.appliedOn()
    );
    return JobApplicationResponse.from(entity);
  }

  @Transactional
  public void delete(UUID ownerId, UUID id) {
    jobApplicationRepository.delete(getJobApplicationOrThrow(ownerId, id));
  }

  private JobApplication getJobApplicationOrThrow(UUID ownerId, UUID id) {
    return jobApplicationRepository.findByIdAndOwnerId(id, ownerId)
        .orElseThrow(() -> new JobApplicationNotFoundException(id));
  }
}

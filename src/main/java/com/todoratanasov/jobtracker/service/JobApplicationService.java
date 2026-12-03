package com.todoratanasov.jobtracker.service;

import com.todoratanasov.jobtracker.entity.JobApplication;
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
  private final JobApplicationListQuery listQuery;
  private final OwnedLookup ownedLookup;

  public JobApplicationService(
      JobApplicationRepository jobApplicationRepository,
      UserRepository userRepository,
      JobApplicationListQuery listQuery,
      OwnedLookup ownedLookup
  ) {
    this.jobApplicationRepository = jobApplicationRepository;
    this.userRepository = userRepository;
    this.listQuery = listQuery;
    this.ownedLookup = ownedLookup;
  }

  @Transactional(readOnly = true)
  public Page<JobApplicationResponse> findAll(UUID ownerId, @Nullable JobApplicationStatus status, Pageable pageable) {
    return listQuery.findAll(ownerId, status, pageable).map(JobApplicationResponse::from);
  }

  @Transactional(readOnly = true)
  public JobApplicationResponse getById(UUID ownerId, UUID id) {
    return JobApplicationResponse.from(ownedLookup.jobApplication(ownerId, id));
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
    var entity = ownedLookup.jobApplication(ownerId, id);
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
    jobApplicationRepository.delete(ownedLookup.jobApplication(ownerId, id));
  }
}

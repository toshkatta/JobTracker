package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** The conditions the job application list is built from: the owner check, then one per filter. */
public final class JobApplicationSpecifications {

  private JobApplicationSpecifications() {
  }

  public static Specification<JobApplication> ownedBy(UUID ownerId) {
    return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
  }

  /** Any of the statuses; none doesn't narrow the list (a null predicate is how Spring leaves a condition out). */
  public static Specification<JobApplication> statusIn(Collection<JobApplicationStatus> statuses) {
    return (root, query, cb) -> statuses.isEmpty() ? null : root.get("status").in(statuses);
  }
}

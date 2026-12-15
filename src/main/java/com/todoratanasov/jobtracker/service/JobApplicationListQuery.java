package com.todoratanasov.jobtracker.service;

import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.anyContains;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.appliedOnIn;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.hasImportantNote;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.ownedBy;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.salaryIn;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.statusIn;
import static com.todoratanasov.jobtracker.repository.JobApplicationSpecifications.updatedAtIn;
import static java.util.Map.entry;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.error.InvalidSortException;
import com.todoratanasov.jobtracker.model.JobApplicationFilter;
import com.todoratanasov.jobtracker.repository.JobApplicationRepository;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * One page of a user's job applications: the filters it applies, which fields it can be sorted by, the default order,
 * and the tiebreaker that keeps pages stable. Callers pass the client's Pageable as it arrived.
 */
@Component
public class JobApplicationListQuery {

  /** The fields a client can sort by. A compile-time constant, so the API docs can quote it. */
  public static final String SORTABLE_FIELDS = "id, company, position, status, salary, appliedOn, createdAt, updatedAt";

  private static final Set<String> SORTABLE = Set.of(SORTABLE_FIELDS.split(", "));
  private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "appliedOn");
  private static final Sort TIEBREAKER = Sort.by(Sort.Direction.DESC, "id");

  /** Sortable fields stored somewhere else than an entity property of the same name. */
  private static final Map<String, String> ENTITY_PATHS = Map.ofEntries(
      entry("createdAt", "timestamps.createdAt"),
      entry("updatedAt", "timestamps.updatedAt")
  );

  private final JobApplicationRepository repository;

  public JobApplicationListQuery(JobApplicationRepository repository) {
    this.repository = repository;
  }

  /** Throws InvalidSortException, before touching the database, when a sort field is not sortable. */
  public Page<JobApplication> findAll(UUID ownerId, JobApplicationFilter filter, Pageable pageable) {
    Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort(pageable.getSort()));
    var conditions = ownedBy(ownerId)
        .and(statusIn(filter.status()))
        .and(anyContains(filter.company(), "company"))
        .and(anyContains(filter.position(), "position"))
        .and(anyContains(filter.q(), "company", "position"))
        .and(appliedOnIn(filter.appliedOnFrom(), filter.appliedOnBefore()))
        .and(updatedAtIn(filter.updatedAtFrom(), filter.updatedAtBefore()))
        .and(salaryIn(filter.salaryMin(), filter.salaryMax()))
        .and(hasImportantNote(filter.hasImportantNote()));
    return repository.findAll(conditions, sorted);
  }

  private static Sort sort(Sort requested) {
    requested.forEach(order -> {
      if (!SORTABLE.contains(order.getProperty())) {
        throw new InvalidSortException(order.getProperty());
      }
    });

    Sort sort = requested.isUnsorted() ? DEFAULT_SORT : requested;
    if (sort.getOrderFor("id") == null) {
      sort = sort.and(TIEBREAKER);
    }
    return Sort.by(
        sort.stream()
            .map(order -> order.withProperty(ENTITY_PATHS.getOrDefault(order.getProperty(), order.getProperty())))
            .toList()
    );
  }
}

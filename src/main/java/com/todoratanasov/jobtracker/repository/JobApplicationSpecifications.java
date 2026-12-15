package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import jakarta.persistence.criteria.Predicate;
import java.util.Arrays;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/** The conditions the job application list is built from: the owner check, then one per filter. */
public final class JobApplicationSpecifications {

  private static final char LIKE_ESCAPE = '\\';

  private JobApplicationSpecifications() {
  }

  public static Specification<JobApplication> ownedBy(UUID ownerId) {
    return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
  }

  /** Any of the statuses; none doesn't narrow the list (a null predicate is how Spring leaves a condition out). */
  public static Specification<JobApplication> statusIn(Collection<JobApplicationStatus> statuses) {
    return (root, query, cb) -> statuses.isEmpty() ? null : root.get("status").in(statuses);
  }

  /**
   * One of the fields contains the text without its surrounding whitespace, ignoring case but not accents; no text,
   * or only whitespace, doesn't narrow the list. The database lowers both sides, so the two never disagree on a
   * letter's lower case.
   */
  public static Specification<JobApplication> anyContains(@Nullable String text, String... fields) {
    return (root, query, cb) -> {
      if (text == null || text.isBlank()) {
        return null;
      }
      var pattern = cb.lower(cb.literal("%" + escapeLike(text.strip()) + "%"));
      return cb.or(
          Arrays.stream(fields)
              .map(field -> cb.like(cb.lower(root.get(field)), pattern, LIKE_ESCAPE))
              .toArray(Predicate[]::new)
      );
    };
  }

  /** The text with LIKE's wildcards and its escape character matching themselves. */
  private static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}

package com.todoratanasov.jobtracker.repository;

import com.todoratanasov.jobtracker.entity.JobApplication;
import com.todoratanasov.jobtracker.entity.Note;
import com.todoratanasov.jobtracker.entity.StoredInstant;
import com.todoratanasov.jobtracker.model.JobApplicationStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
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

  /** Applied on within {@code [from, before)}; either end left out is open. */
  public static Specification<JobApplication> appliedOnIn(@Nullable Instant from, @Nullable Instant before) {
    return instantIn(root -> root.get("appliedOn"), from, before);
  }

  /** Last updated within {@code [from, before)}; either end left out is open. */
  public static Specification<JobApplication> updatedAtIn(@Nullable Instant from, @Nullable Instant before) {
    return instantIn(root -> root.get("timestamps").get("updatedAt"), from, before);
  }

  /**
   * The salary within {@code [min, max]}; either end left out is open. With either set, a job application without a
   * salary doesn't match: it hasn't promised anything in the range.
   */
  public static Specification<JobApplication> salaryIn(@Nullable Integer min, @Nullable Integer max) {
    return (root, query, cb) -> {
      Path<Integer> salary = root.get("salary");
      List<Predicate> conditions = new ArrayList<>();
      if (min != null) {
        conditions.add(cb.greaterThanOrEqualTo(salary, min));
      }
      if (max != null) {
        conditions.add(cb.lessThanOrEqualTo(salary, max));
      }
      // A comparison with a missing salary is never true in SQL, so no IS NOT NULL is needed
      return allOf(cb, conditions);
    };
  }

  /**
   * {@code true}: at least one note flagged important; {@code false}: none, including no notes; null doesn't narrow the
   * list. An EXISTS subquery rather than a join, so a job application with several important notes is one row, and
   * the page's total counts it once.
   */
  public static Specification<JobApplication> hasImportantNote(@Nullable Boolean wanted) {
    return (root, query, cb) -> {
      if (wanted == null) {
        return null;
      }
      Subquery<Integer> importantNote = query.subquery(Integer.class);
      Root<Note> note = importantNote.from(Note.class);
      importantNote.select(cb.literal(1))
          .where(cb.equal(note.get("jobApplication"), root), cb.isTrue(note.get("important")));
      return wanted ? cb.exists(importantNote) : cb.not(cb.exists(importantNote));
    };
  }

  /** Half-open, so back-to-back ranges neither overlap nor leave a gap. */
  private static Specification<JobApplication> instantIn(
      Function<Root<JobApplication>, Path<Instant>> instant,
      @Nullable Instant from,
      @Nullable Instant before
  ) {
    return (root, query, cb) -> {
      List<Predicate> conditions = new ArrayList<>();
      if (from != null) {
        conditions.add(cb.greaterThanOrEqualTo(instant.apply(root), nextStoredInstant(from)));
      }
      if (before != null) {
        conditions.add(cb.lessThan(instant.apply(root), nextStoredInstant(before)));
      }
      return allOf(cb, conditions);
    };
  }

  /** Every condition; none doesn't narrow the list. */
  private static @Nullable Predicate allOf(CriteriaBuilder cb, List<Predicate> conditions) {
    return conditions.isEmpty() ? null : cb.and(conditions.toArray(Predicate[]::new));
  }

  /**
   * The first instant the database can store at or after this one. The database keeps microseconds, and the driver
   * would round a finer bound to the nearest, moving it to either side of a stored value; for whole microseconds,
   * {@code value >= bound} and {@code value < bound} mean the same with this bound as with the exact one.
   */
  private static Instant nextStoredInstant(Instant instant) {
    Instant stored = StoredInstant.of(instant);
    return stored.equals(instant) ? stored : stored.plus(1, ChronoUnit.MICROS);
  }

  /** The text with LIKE's wildcards and its escape character matching themselves. */
  private static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}

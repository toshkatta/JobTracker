package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The filters of the job application list, bound from the query string. Different filters combine with AND, several
 * values of one filter with OR; a filter left out or sent empty doesn't narrow the list.
 */
public record JobApplicationFilter(
    @Parameter(
        description = "Only return job applications at any of these statuses. Repeat the parameter for each "
            + "(`status=INTERVIEW&status=OFFER`); a comma-separated value (`status=INTERVIEW,OFFER`) works too. "
            + "Left out or empty, the list isn't filtered by status."
    ) List<JobApplicationStatus> status
) {

  // A list, not a set: the docs would otherwise say uniqueItems, refusing the duplicates the server accepts
  public JobApplicationFilter(@Nullable List<JobApplicationStatus> status) {
    // An empty value (status=) binds as a null element, or as no list at all
    this.status = (status == null) ? List.of() : status.stream().filter(Objects::nonNull).distinct().toList();
  }
}

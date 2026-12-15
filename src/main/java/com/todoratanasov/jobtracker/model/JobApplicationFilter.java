package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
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
    ) List<JobApplicationStatus> status,
    @Parameter(
        description = "Only return job applications whose company contains this text. " + TEXT_MATCHING,
        schema = @Schema(maxLength = TEXT_MAX_LENGTH)
    ) @TextLength(max = TEXT_MAX_LENGTH) @Nullable String company,
    @Parameter(
        description = "Only return job applications whose position contains this text. " + TEXT_MATCHING,
        schema = @Schema(maxLength = TEXT_MAX_LENGTH)
    ) @TextLength(max = TEXT_MAX_LENGTH) @Nullable String position,
    @Parameter(
        description = "Only return job applications whose company or position contains this text. Combines with "
            + "`company` and `position` by AND. " + TEXT_MATCHING,
        schema = @Schema(maxLength = TEXT_MAX_LENGTH)
    ) @TextLength(max = TEXT_MAX_LENGTH) @Nullable String q
) {

  /** As long as the company and position fields: longer text can't be contained in either. */
  public static final int TEXT_MAX_LENGTH = 100;

  /** How company, position and q match, said once for all three. */
  private static final String TEXT_MATCHING = "Case is ignored, accents are not; `%` and `_` match themselves. "
      + "Surrounding whitespace is ignored, but counts toward the length. Left out, empty or only whitespace, it "
      + "doesn't narrow the list.";

  // A list, not a set: the docs would otherwise say uniqueItems, refusing the duplicates the server accepts
  public JobApplicationFilter(
      @Nullable List<JobApplicationStatus> status,
      @Nullable String company,
      @Nullable String position,
      @Nullable String q
  ) {
    // An empty value (status=) binds as a null element, or as no list at all
    this.status = (status == null) ? List.of() : status.stream().filter(Objects::nonNull).distinct().toList();
    // The text stays as sent, so its length is checked the way the docs' maxLength counts it; the query trims it
    this.company = company;
    this.position = position;
    this.q = q;
  }
}

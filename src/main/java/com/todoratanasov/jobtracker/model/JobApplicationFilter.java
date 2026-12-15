package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The filters of the job application list, bound from the query string. Different filters combine with AND, several
 * values of one filter with OR; a filter left out or sent empty doesn't narrow the list.
 */
@RangesInOrder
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
    ) @TextLength(max = TEXT_MAX_LENGTH) @Nullable String q,
    @Parameter(
        description = "Only return job applications applied on at or after this instant (inclusive). " + INSTANTS,
        schema = @Schema(type = "string", format = "date-time")
    ) @Nullable Instant appliedOnFrom,
    @Parameter(
        description = "Only return job applications applied on before this instant (exclusive). " + INSTANTS,
        schema = @Schema(type = "string", format = "date-time")
    ) @Nullable Instant appliedOnBefore,
    @Parameter(
        description = "Only return job applications last updated at or after this instant (inclusive). " + INSTANTS,
        schema = @Schema(type = "string", format = "date-time")
    ) @Nullable Instant updatedAtFrom,
    @Parameter(
        description = "Only return job applications last updated before this instant (exclusive). " + INSTANTS,
        schema = @Schema(type = "string", format = "date-time")
    ) @Nullable Instant updatedAtBefore,
    @Parameter(
        description = "Only return job applications with a salary of at least this (inclusive). " + SALARIES,
        schema = @Schema(type = "integer", format = "int32", minimum = "0")
    ) @PositiveOrZero @Nullable Integer salaryMin,
    @Parameter(
        description = "Only return job applications with a salary of at most this (inclusive). " + SALARIES,
        schema = @Schema(type = "integer", format = "int32", minimum = "0")
    ) @PositiveOrZero @Nullable Integer salaryMax,
    @Parameter(
        description = "`true`: only job applications with at least one note flagged important. `false`: only those "
            + "with none, including those with no notes. Left out or empty, the list isn't filtered by notes. Any "
            + "other value is refused with a 400.",
        schema = @Schema(type = "boolean")
    ) @Nullable Boolean hasImportantNote
) {

  /** As long as the company and position fields: longer text can't be contained in either. */
  public static final int TEXT_MAX_LENGTH = 100;

  /** How company, position and q match, said once for all three. */
  private static final String TEXT_MATCHING = "Case is ignored, accents are not; `%` and `_` match themselves. "
      + "Surrounding whitespace is ignored, but counts toward the length. Left out, empty or only whitespace, it "
      + "doesn't narrow the list.";

  // An offset's + must be sent as %2B: a bare + in a query string is read as a space
  private static final String INSTANTS = "An ISO 8601 date-time with an offset, such as `2026-12-01T00:00:00Z` or "
      + "`2026-12-01T00:00:00+02:00` (send the `+` as `%2B`); a date alone, or a number, is refused. Left out, that "
      + "end of the range is open. A start after its end is refused with a 400; equal ends are an empty "
      + "range.";

  private static final String SALARIES = "A whole number in decimal, 0 or more. With either end set, a job application "
      + "without a salary never matches. Left out, that end of the range is open. `salaryMin` above `salaryMax` is "
      + "refused with a 400; equal ends match that salary alone.";

  // A list, not a set: the docs would otherwise say uniqueItems, refusing the duplicates the server accepts
  public JobApplicationFilter(
      @Nullable List<JobApplicationStatus> status,
      @Nullable String company,
      @Nullable String position,
      @Nullable String q,
      @Nullable Instant appliedOnFrom,
      @Nullable Instant appliedOnBefore,
      @Nullable Instant updatedAtFrom,
      @Nullable Instant updatedAtBefore,
      @Nullable Integer salaryMin,
      @Nullable Integer salaryMax,
      @Nullable Boolean hasImportantNote
  ) {
    // An empty value (status=) binds as a null element, or as no list at all
    this.status = (status == null) ? List.of() : status.stream().filter(Objects::nonNull).distinct().toList();
    // The text stays as sent, so its length is checked the way the docs' maxLength counts it; the query trims it
    this.company = company;
    this.position = position;
    this.q = q;
    this.appliedOnFrom = appliedOnFrom;
    this.appliedOnBefore = appliedOnBefore;
    this.updatedAtFrom = updatedAtFrom;
    this.updatedAtBefore = updatedAtBefore;
    this.salaryMin = salaryMin;
    this.salaryMax = salaryMax;
    this.hasImportantNote = hasImportantNote;
  }

  /** The ranges RangesInOrder checks, each by the parameter names a client sent. */
  List<RangesInOrder.Range<?>> ranges() {
    return List.of(
        new RangesInOrder.Range<>("appliedOnFrom", appliedOnFrom, "after", "appliedOnBefore", appliedOnBefore),
        new RangesInOrder.Range<>("updatedAtFrom", updatedAtFrom, "after", "updatedAtBefore", updatedAtBefore),
        new RangesInOrder.Range<>("salaryMin", salaryMin, "greater than", "salaryMax", salaryMax)
    );
  }
}

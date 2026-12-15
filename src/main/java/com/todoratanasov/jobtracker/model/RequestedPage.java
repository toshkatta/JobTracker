package com.todoratanasov.jobtracker.model;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Which page of a list a client asked for, bound from the query string like the filters, so a value the docs refuse is
 * a 400 naming it. Spring Data's own Pageable resolver would read the value itself and swap one it can't use for its
 * default.
 */
public record RequestedPage(
    @Parameter(
        description = "Zero-based page index (0..N). A whole number in decimal, 0 or more; a page past the last one is "
            + "empty. Left out or empty, the first page. Any other value is refused with a 400.",
        schema = @Schema(type = "integer", minimum = "0", defaultValue = "" + DEFAULT_PAGE)
    ) @Min(0) @Nullable Integer page,
    @Parameter(
        description = "The size of the page to be returned. A whole number in decimal, 1 to " + MAX_SIZE + ". Left out "
            + "or empty, " + DEFAULT_SIZE + ". Any other value is refused with a 400.",
        schema = @Schema(type = "integer", minimum = "1", maximum = "" + MAX_SIZE, defaultValue = "" + DEFAULT_SIZE)
    ) @Min(1) @Max(MAX_SIZE) @Nullable Integer size
) {

  // Constants, not settings: the published docs state them to every client, so no deployment may change them
  public static final int DEFAULT_PAGE = 0;
  public static final int DEFAULT_SIZE = 20;
  public static final int MAX_SIZE = 100;

  /** Left out or sent empty, page and size take their defaults. */
  public Pageable toPageable(Sort sort) {
    return PageRequest
        .of(Objects.requireNonNullElse(page, DEFAULT_PAGE), Objects.requireNonNullElse(size, DEFAULT_SIZE), sort);
  }
}

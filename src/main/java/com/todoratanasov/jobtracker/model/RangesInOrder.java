package com.todoratanasov.jobtracker.model;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.jspecify.annotations.Nullable;

/**
 * No range of the list filter starts after it ends; equal ends are allowed. Each contradicting range is reported on its
 * start parameter, so the 400 names a parameter the client sent, with a message naming the end.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RangesInOrder.Validator.class)
public @interface RangesInOrder {

  String message() default "must not be after the range's other end";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  /**
   * Two ends of a range, each with the name of the parameter it came from; either may be left out. {@code beyond} says
   * how a start lies past its end, in the range's own words: "after" for times, "greater than" for amounts.
   */
  record Range<T extends Comparable<? super T>>(
      String startName,
      @Nullable T start,
      String beyond,
      String endName,
      @Nullable T end
  ) {

    boolean endsBeforeItStarts() {
      return start != null && end != null && start.compareTo(end) > 0;
    }
  }

  class Validator implements ConstraintValidator<RangesInOrder, JobApplicationFilter> {

    @Override
    public boolean isValid(JobApplicationFilter filter, ConstraintValidatorContext context) {
      context.disableDefaultConstraintViolation();
      boolean valid = true;
      for (Range<?> range : filter.ranges()) {
        if (range.endsBeforeItStarts()) {
          context.buildConstraintViolationWithTemplate("must not be " + range.beyond() + " " + range.endName())
              .addPropertyNode(range.startName())
              .addConstraintViolation();
          valid = false;
        }
      }
      return valid;
    }
  }
}

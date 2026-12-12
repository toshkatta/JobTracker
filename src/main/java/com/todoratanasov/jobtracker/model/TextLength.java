package com.todoratanasov.jobtracker.model;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The text's length in Unicode code points, as sent, the way the OpenAPI document's {@code maxLength} and PostgreSQL
 * count it. {@code @Size} counts UTF-16 units instead, so an emoji would count as two characters. Unlike {@code @Size},
 * it doesn't add {@code maxLength} to the docs: set it in {@code @Schema}.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = TextLength.Validator.class)
public @interface TextLength {

  String message() default "length must be at most {max} characters";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  int max();

  class Validator implements ConstraintValidator<TextLength, String> {

    private int max;

    @Override
    public void initialize(TextLength constraint) {
      this.max = constraint.max();
    }

    // A missing value is @NotBlank's to report
    @Override
    public boolean isValid(String text, ConstraintValidatorContext context) {
      return text == null || text.codePointCount(0, text.length()) <= max;
    }
  }
}

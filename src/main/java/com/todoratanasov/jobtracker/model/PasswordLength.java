package com.todoratanasov.jobtracker.model;

import com.todoratanasov.jobtracker.security.NfcPasswordEncoder;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The password's length in Unicode code points after NFC normalization, the way NIST SP 800-63B Rev. 4 counts it.
 * {@code @Size} counts UTF-16 units instead, so an emoji would count as two characters.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordLength.Validator.class)
public @interface PasswordLength {

  String message() default "length must be between {min} and {max} characters";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  int min();

  int max();

  class Validator implements ConstraintValidator<PasswordLength, String> {

    private int min;
    private int max;

    @Override
    public void initialize(PasswordLength constraint) {
      this.min = constraint.min();
      this.max = constraint.max();
    }

    // A missing password is @NotBlank's to report
    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
      if (password == null) {
        return true;
      }
      String normalized = NfcPasswordEncoder.normalize(password);
      int length = normalized.codePointCount(0, normalized.length());
      return length >= min && length <= max;
    }
  }
}

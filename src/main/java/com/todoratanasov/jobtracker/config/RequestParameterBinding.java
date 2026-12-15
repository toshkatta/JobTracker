package com.todoratanasov.jobtracker.config;

import java.beans.PropertyEditorSupport;
import java.time.Instant;
import java.util.function.Function;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * Request parameters are read the way the API docs describe them, and nothing else; JSON bodies go through Jackson.
 * Spring's own conversion is looser: it reads an Instant from epoch milliseconds (20261101 is a moment in 1970) or an
 * RFC 1123 date, an Integer from hex (0x1F, #1F) or with surrounding spaces, and a Boolean from yes, on, 1 or TRUE.
 * Registered as editors, not formatters: when the conversion service refuses a value, the binder retries with its
 * default editors, and the Integer one accepts hex. Each editor covers its wrapper type only: a primitive int or
 * boolean parameter would still be read loosely.
 */
@ControllerAdvice
public class RequestParameterBinding {

  @InitBinder
  public void strictParameters(WebDataBinder binder) {
    binder.registerCustomEditor(Instant.class, new StrictEditor(Instant::parse));
    binder.registerCustomEditor(Integer.class, new StrictEditor(Integer::parseInt));
    binder.registerCustomEditor(Boolean.class, new StrictEditor(RequestParameterBinding::parseBoolean));
  }

  private static Boolean parseBoolean(String text) {
    return switch (text) {
      case "true" -> true;
      case "false" -> false;
      default -> throw new IllegalArgumentException("Not true or false: " + text);
    };
  }

  /** An empty or blank value binds as left out; anything else must parse, or the 400 names the parameter. */
  private static final class StrictEditor extends PropertyEditorSupport {

    private final Function<String, Object> parse;

    StrictEditor(Function<String, Object> parse) {
      this.parse = parse;
    }

    // The binder answers only an IllegalArgumentException with a 400; DateTimeParseException isn't one
    @Override
    public void setAsText(String text) {
      try {
        setValue(text.isBlank() ? null : parse.apply(text));
      } catch (RuntimeException ex) {
        throw new IllegalArgumentException(ex.getMessage(), ex);
      }
    }
  }
}

// Every shape here is in order: the script prints nothing for this file.
class InOrder {

  private static final String JSON = """
      { "a": { "b": 1 } }
      """;

  private final Runnable lambda = () -> {
    helper();
  };

  private static <T> T generic(T value) {
    return value;
  }

  static Stream<Arguments> provider() {
    return Stream.of(Arguments.of("a (b)", '{'));
  }

  @Test
  void oneLineWithAssignment() { int x = 1; }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "A",
        "B"
      }
  )
  void wrappedValueSource(String value) {
  }

  @ParameterizedTest
  @MethodSource(
      "provider"
  )
  void wrappedMethodSource(String value, char brace) {
  }

  @DisplayName("x (y)") @Test
  void annotationsOnOneLine(
      @AggregateWith(X.class) ArgumentsAccessor arguments
  ) {
  }

  // A field after the tests is not a helper, even wrapped over two lines.
  private static final List<String> NAMES =
      List.of("a");

  // Nested classes and records count as fields, so their methods are skipped.
  @TestConfiguration
  static class Config {

    @Bean
    Clock clock() {
      return Clock.systemUTC();
    }
  }

  record Row(String name) {

    String upper() {
      return name.toUpperCase();
    }
  }
}

// A second top-level class starts its own order.
class SecondClass {

  void helper() {
  }

  @Test
  void test() {
  }
}

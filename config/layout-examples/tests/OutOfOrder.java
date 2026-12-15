// Every method after the first test below is out of place: the script prints each one.
class OutOfOrder {

  @Test
  void test() {
  }

  boolean oneLine(int x) { return x == 1; }

  @Override
  public String toString() {
    return "";
  }

  static Stream<Arguments> provider() {
    return Stream.of();
  }

  private static <T> T generic(
      T value
  ) {
    return value;
  }

  @RepeatedTest(2)
  void repeated() {
  }
}

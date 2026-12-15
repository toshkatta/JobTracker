// Nothing here is out of place: the script prints nothing for this file.
class InOrder {

  private final String name;

  // A private constructor, as in a class of static methods, sits above the public methods
  private InOrder() {
    this("");
  }

  public InOrder(String name) {
    this.name = name;
  }

  public String name() {
    return helper();
  }

  @Override
  protected void finalize() {
  }

  static int packagePrivate() {
    return 0;
  }

  private String helper() {
    return name;
  }

  private static <T> T generic(
      T value
  ) {
    return value;
  }

  // A nested class keeps its own order, which isn't checked
  private static class Nested {

    private void first() {
    }

    public void second() {
    }
  }

  @SuppressWarnings("unused")
  private void annotated() {
  }
}

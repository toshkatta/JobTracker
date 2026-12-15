// Every method after the first private one below is out of place: the script prints each one.
class OutOfOrder {

  private void helper() {
  }

  public void oneLine() { helper(); }

  @Override
  public String toString() {
    return "";
  }

  static int packagePrivate() {
    return 0;
  }

  protected <T> T generic(
      T value
  ) {
    return value;
  }
}

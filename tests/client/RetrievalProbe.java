import descenthorizons.RetrievalBudget;

public final class RetrievalProbe {
  private static void require(boolean result) {
    if (!result) throw new AssertionError("retrieval budget");
  }

  public static void main(String[] args) {
    var budget = new RetrievalBudget();
    long t = Long.MAX_VALUE - 250_000_000L;
    for (int i = 0; i < 100; i++) budget.submitted();
    require(budget.hasRoom());
    require(!budget.allow(t, 500, 25, 25, 0, 0, 0));
    require(!budget.allow(t, 500, 25, 5, 25, 0, 0));
    require(!budget.allow(t, 500, 25, 5, 0, 25, 0));
    require(!budget.allow(t, 500, 25, 5, 0, 0, 2));
    require(!budget.allow(t, 19, 25, 5, 0, 0, 0));
    require(budget.allow(t, 20, 25, 5, 2, 4, 0));
    budget.submitted();
    require(budget.hasRoom());
    budget.submitted();
    require(!budget.hasRoom());
    require(!budget.allow(t + 499_999_999L, 500, 25, 5, 0, 0, 0));
    require(budget.allow(t + 500_000_000L, 500, 25, 5, 0, 0, 1));
    budget.submitted();
    require(!budget.hasRoom());
    budget.normal();
    for (int i = 0; i < 100; i++) budget.submitted();
    require(budget.hasRoom());
    System.out.println(
        "Retrieval budget, saturation, outstanding requests, clock rollover and reset passed");
  }
}

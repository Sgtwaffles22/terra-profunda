package terra;
public class BudgetCheck {
  public static void main(String[] args) {
    var b=new ServerBudget();
    for(int i=0;i<500;i++){b.sample(50_000_000);b.sample(15_000_000);}
    if (b.limit()!=Integer.MAX_VALUE) throw new AssertionError("isolated spike");
    b.sample(45_000_000);
    b.sample(45_000_000);
    if (b.limit()!=1) throw new AssertionError("two slow ticks");
    for(int i=0;i<39;i++)b.sample(15_000_000);
    b.sample(38_000_000);
    for(int i=0;i<39;i++)b.sample(15_000_000);
    if (b.limit()!=1) throw new AssertionError("early recovery");
    b.sample(20_000_000);
    if (b.limit()!=2) throw new AssertionError("partial recovery");
    for(int i=0;i<40;i++)b.sample(10_000_000);
    if (b.limit()!=Integer.MAX_VALUE) throw new AssertionError("full recovery");
    b.sample(75_000_000);
    if (b.limit()!=1)throw new AssertionError("long stall");
    b.reset();
    if (b.limit()!=Integer.MAX_VALUE)throw new AssertionError("shutdown");
    System.out.println("PASS dedicated budget thresholds, reset and recovery");
  }
}

import terrahorizons.PreviewEdges;

public class PreviewEdgesTest {
  static void check(boolean value) {
    if (!value) throw new AssertionError();
  }

  public static void main(String[] args) {
    PreviewEdges g = new PreviewEdges();
    g.begin(-664, -746, 12);
    g.add(-448, -704, 64);
    g.connect();
    check(!g.visible(-448, -704, 64));
    check(g.visible(-704, -768, 64));
    check(g.visible(1024, 0, 64));
    g.begin(-704, -746, 12);
    g.add(-448, -704, 64);
    g.add(-512, -704, 64);
    g.connect();
    check(!g.visible(-448, -704, 64));
    g.add(-576, -704, 64);
    g.connect();
    check(g.visible(-448, -704, 64));
    g.begin(0, 0, 0);
    g.add(64, 64, 64);
    g.connect();
    check(!g.visible(64, 64, 64));
    g.add(64, 0, 64);
    g.add(128, 0, 128);
    g.connect();
    check(g.visible(64, 64, 64) && g.visible(192, 64, 64));
    g.begin(0, 0, 32);
    g.add(-1024, -1024, 2048);
    g.connect();
    for (int x = -512; x <= 512; x += 64)
      for (int z = -512; z <= 512; z += 64) check(g.visible(x, z, 64));
    System.out.println("Connected, isolated, diagonal, mixed detail, reset and full grid passed");
  }
}

package descent.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import net.minecraft.client.resources.sounds.SoundEventRegistrationSerializer;
import net.minecraft.client.sounds.JOrbisAudioStream;

public final class DiveProbe {
  private static void require(boolean ok, String why) {
    if (!ok) throw new AssertionError(why);
  }

  private static JsonObject resource(String path) throws Exception {
    try (var reader = new InputStreamReader(
        DiveProbe.class.getResourceAsStream("/assets/descent/" + path), StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }

  private static void audio() throws Exception {
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
    var event = new SoundEventRegistrationSerializer().deserialize(
        resource("sounds.json").get("ambient.ocean.deep_call"), null, null);
    require(resource("lang/en_us.json").has(event.getSubtitle()), "missing subtitle");
    var id = event.getSounds().getFirst().getPath();
    try (var in = DiveProbe.class.getResourceAsStream("/assets/" + id.getNamespace() + "/" + id.getPath());
        var decoder = new JOrbisAudioStream(in)) {
      var format = decoder.getFormat();
      var buf = decoder.readAll();
      double seconds = buf.remaining() / (format.getFrameSize() * format.getFrameRate());
      require(format.getChannels() == 2 && Math.abs(seconds - 9.6) < .05, "invalid PCM " + seconds);
      int peak = 0;
      var pcm = buf.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer();
      while (pcm.hasRemaining()) peak = Math.max(peak, Math.abs(pcm.get()));
      require(peak > 6000 && peak < 25000, "invalid peak " + peak);
      System.out.println("DIVE Minecraft decoded " + seconds + " s, peak " + peak + ", subtitle passed");
    }
  }

  public static void main(String[] args) throws Exception {
    require(DiveLight.darkness(24, false) == 0, "shallow");
    require(DiveLight.darkness(224, false) == 1, "deep");
    float last = 0;
    for (int i = 0; i < 21000; i++) {
      float t = DiveLight.darkness(i / 10., false);
      require(t >= last && t <= 1 && t - last < .002, "depth discontinuity");
      require(DiveLight.darkness(i / 10., true) == t * .25f, "aided vision");
      last = t;
    }
    require(DiveLight.range(96, 1) == 18 && DiveLight.range(96, .25f) > 75, "fog limits");
    require(DiveLight.range(6, 1) == 6 && DiveLight.range(132, 0) == 132, "shorter fog");
    var state = new DiveState(new Random(91));
    for (int n = 0; n < 20; n++) state.fade(1000, false, true);
    require(state.darkness() == 1 && state.fade(0, false, true) > .9, "overhang flash");
    require(state.fade(0, false, false) == 0, "dry");
    for (int n = 0; n < 10000; n++) require(!state.call(159.99), "shallow call");
    int previous = 0, count = 0;
    for (int i = 1; i < 500000; i++) {
      if (state.call(160)) {
        int gap = i - previous;
        require(previous == 0 ? gap >= 240 && gap <= 600 : gap >= 2200 && gap <= 4600,
            "incorrect delay " + gap);
        count++;
        previous = i;
      }
    }
    require(count > 100, "no calls");
    state.reset();
    for (int i = 0; i < 239; i++) require(!state.call(300), "dwell");
    require(!state.call(0), "exit");
    for (int i = 0; i < 239; i++) require(!state.call(300), "dwell after exit");
    int remaining = 362;
    while (!state.call(300)) require(--remaining > 0, "first call");
    require(!state.call(0), "surfaced");
    for (int i = 0; i < 2198; i++) require(!state.call(300), "re-entry spam");
    System.out.println("DIVE depth ramp, effects, time, re-entry and " + count + " calls passed");
    audio();
  }
}

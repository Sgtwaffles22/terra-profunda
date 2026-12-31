# Terra Profunda 4.1.16 · Release verification

[Release](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v4.1.16) · [Build instructions](GUIDE.md#building-from-source) · [Performance guide](PERFORMANCE.md)

## Check the download

The release includes a mod JAR, a source ZIP and [SHA256SUMS.txt](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.16/SHA256SUMS.txt). For playing, you only need the JAR. The source checksum in that file applies to `terra-profunda-4.1.16-source.zip`. GitHub’s automatic source archives have different contents.

**JAR SHA-256** `a51d26fb9a986b4e80c3b7b9778d5bf3b67d93d0e889ec5e149531fc7f550ce9`

On Linux, run `sha256sum -c SHA256SUMS.txt` from the directory containing all three files. Both entries should report `OK`. For a single file, run `sha256sum terra-profunda-1.21.1-4.1.16.jar` or use PowerShell’s `Get-FileHash .\terra-profunda-1.21.1-4.1.16.jar -Algorithm SHA256` and compare with the JAR checksum above.

## Automated checks

Run these Bash commands on Linux from the root of the extracted source ZIP. Use Java 21 and a compiler that supports `--release 21`. Set `JAR` to the absolute path of the downloaded mod or use the build output shown here.

### Terrain and scheduling

```bash
JAR=build/terra-profunda-1.21.1-4.1.16.jar
set -e
mkdir -p build/checks
javac --release 21 -proc:none -cp "$JAR" -d build/checks \
  tests/{ShelfTest,GapTest,IdlePreviewTest,RecoveryTest,TravelTest}.java
for check in descent.ShelfTest GapTest IdlePreviewTest RecoveryTest TravelTest; do
  java -cp "build/checks:$JAR" "$check"
done
```

**ShelfTest** checks that smoothing lowers isolated peaks while preserving coasts, slopes and flat floors. The other four checks exercise nearby gaps, idle previews, queue pressure, travel, long ticks and recovery.

### Distant Horizons integration

Keep `JAR` set. Set `DESCENT_DH` and `LIBS` as described in the [build instructions](GUIDE.md#building-from-source). Use the libraries from a NeoForge 21.1.269 server and the DH 3.5.0 JAR.

```bash
set -e
CP="$JAR:$DESCENT_DH:$(find "$LIBS" -name '*.jar' -print | paste -sd: -)"
mkdir -p build/checks
javac --release 21 -proc:none -cp "$CP" -d build/checks \
  tests/{PreviewNeighborsTest,OrderProbe,EdgeProbe,VerticalMergeProbe}.java
for check in PreviewNeighborsTest OrderProbe EdgeProbe VerticalMergeProbe; do
  java -cp "build/checks:$CP" "$check"
done
```

A successful run exits with status zero. **PreviewNeighborsTest** is silent on success. The other probes print summaries. These nine programs run without a Minecraft client. Other files under [tests](tests/) require a game or a separate test harness.

### Release results

The published source ZIP rebuilt to a byte-for-byte match with the release JAR. All nine programs above passed against the published JAR.

| Probe | Result |
| --- | --- |
| **OrderProbe** | All 2,000 mixed queues matched the reference request order. |
| **EdgeProbe** | Passed 8,192 tile-bound checks. The spawn replay retained 64 of 81 tiles and covered all 205,861 requested positions. |
| **VerticalMergeProbe** | Matched DH output for 8,192 mixed columns and 8,192 tall columns. Also passed 2,048 layout checks involving ties, span changes, light, color and material. |

The spawn replay measures which tiles qualify for a request. A live world can fill at a different rate depending on server load, movement and existing data.

The [client checks](tests/client/) also cover fog defaults, independent distances, fade limits, Nether color, saved preferences and pause-menu layout. They require the mapped Minecraft client and its libraries.

## In-game checklist

Use a disposable **Hadal Depths** world. These checks cover behavior that the standalone programs cannot show.

- **Terrain** — Compare the basin and trench heights with the [depth table](GUIDE.md#oceans-and-trenches). Sample away from slopes, structures and vents.
- **Diving** — View a deep ocean from above, then dive. Check that the distant depth limit lifts underwater. Test **Dive fade** separately with and without Night Vision.
- **Caves** — Look up from an enclosed dry cave with DH enabled. Check for surface colors showing through the dark fade, then return to open air.
- **Fog controls** — Open **Esc → Terra Profunda → Fog distance**. Change one region and check that the other setting stays unchanged. Confirm black fog in a dry enclosed cave and dark red fog in the integrated Nether.
- **Distant terrain** — Follow the [five-minute comparison](PERFORMANCE.md#compare-two-runs). Record what is visible beyond Minecraft’s view distance as well as the overlay readings.

When [reporting an issue](https://github.com/Sgtwaffles22/terra-profunda/issues), include the seed, coordinates, terrain settings, installed versions and steps to reproduce. For visual issues, include a screenshot and say whether disabling DH rendering changes the result.

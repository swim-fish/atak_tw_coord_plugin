package com.atakmap.android.twcoord.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.atakmap.android.twcoord.address.AddressBundleImporterTest.TempFileSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Regression tests for the offline-address import path-traversal hole: an operator-supplied
 * dataset's {@code metadata.county} becomes {@code active/<county>/}, and activation renames the
 * existing target aside and then deletes it. An unvalidated county such as {@code ../imagery} or an
 * absolute path must therefore never reach activation.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class CountyPathTraversalTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private TempFileSystem fs;
  private AddressBundleImporter importer;

  /** A directory outside {@code active/} that a traversal county would target. */
  private Path victim;

  @Before
  public void setUp() throws IOException {
    fs = new TempFileSystem(tmp.newFolder("root").toPath());
    importer = new AddressBundleImporter(fs, new MessageDigestShaCalculator(), 2);
    Files.createDirectories(fs.getActiveDir());
    victim = fs.getActiveDir().getParent().resolve("imagery");
    Files.createDirectories(victim);
    Files.write(victim.resolve("tile.bin"), "keep".getBytes(StandardCharsets.UTF_8));
  }

  // ----------------------------------------------------------------------
  // CountyNames — shared validator
  // ----------------------------------------------------------------------

  @Test
  public void validatorAcceptsRealCountyNames() {
    assertThat(CountyNames.validate("台中市")).isNull();
    assertThat(CountyNames.validate("彰化縣")).isNull();
    assertThat(CountyNames.validate("taichung")).isNull();
    assertThat(CountyNames.validate("new-taipei_2")).isNull();
  }

  @Test
  public void validatorRejectsTraversal() {
    assertThat(CountyNames.validate("..")).contains("path traversal");
    assertThat(CountyNames.validate("../imagery")).isNotNull();
    assertThat(CountyNames.validate("../../imagery")).isNotNull();
    assertThat(CountyNames.validate("a..b")).contains("path traversal");
    assertThat(CountyNames.validate("a/b")).contains("forward slash");
    assertThat(CountyNames.validate("a\\b")).contains("backslash");
  }

  @Test
  public void validatorRejectsAbsolutePaths() {
    assertThat(CountyNames.validate("/sdcard/atak/imagery")).isNotNull();
    assertThat(CountyNames.validate("C:\\atak\\imagery")).isNotNull();
    assertThat(CountyNames.validate("C:")).contains("colon");
    assertThat(CountyNames.validate("\\\\server\\share")).isNotNull();
  }

  @Test
  public void validatorRejectsReservedAndDegenerateNames() {
    assertThat(CountyNames.validate(null)).contains("null");
    assertThat(CountyNames.validate("")).contains("empty");
    assertThat(CountyNames.validate("   ")).contains("blank");
    assertThat(CountyNames.validate("_boundary")).contains("leading underscore");
    assertThat(CountyNames.validate(".")).contains("leading dot");
    assertThat(CountyNames.validate(".staging-x")).contains("leading dot");
    assertThat(CountyNames.validate("a\0b")).contains("null byte");
    assertThat(CountyNames.validate("a\nb")).contains("control character");
  }

  @Test
  public void autoMigratorDelegatesToSharedValidator() {
    assertThat(AutoMigrator.validateCounty("_boundary")).isNotNull();
    assertThat(AutoMigrator.validateCounty("台中市")).isNull();
  }

  // ----------------------------------------------------------------------
  // FileSystem.activeCountyDir — containment guard
  // ----------------------------------------------------------------------

  @Test
  public void activeCountyDirStaysUnderActiveRoot() {
    Path dir = fs.activeCountyDir("台中市");
    assertThat(dir.getParent()).isEqualTo(fs.getActiveDir().normalize());
  }

  @Test
  public void activeCountyDirRejectsEscapes() {
    assertThatThrownBy(() -> fs.activeCountyDir("../imagery"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> fs.activeCountyDir(".")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> fs.activeCountyDir(victim.toAbsolutePath().toString()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  // ----------------------------------------------------------------------
  // AddressBundleImporter.importFromInto — rejected before staging / activation
  // ----------------------------------------------------------------------

  @Test
  public void importRejectsTraversalCountyAndLeavesVictimIntact() throws Exception {
    assertRejectedWithoutSideEffects("../imagery");
  }

  @Test
  public void importRejectsDoubleTraversalCounty() throws Exception {
    assertRejectedWithoutSideEffects("../../imagery");
  }

  @Test
  public void importRejectsAbsolutePathCounty() throws Exception {
    assertRejectedWithoutSideEffects(victim.toAbsolutePath().toString());
  }

  @Test
  public void importRejectsBoundaryCountyAndLeavesBoundaryMountIntact() throws Exception {
    Files.createDirectories(fs.boundaryDir());
    Files.write(fs.boundaryDbFile(), "boundary".getBytes(StandardCharsets.UTF_8));

    assertRejectedWithoutSideEffects("_boundary");

    assertThat(Files.readAllBytes(fs.boundaryDbFile()))
        .isEqualTo("boundary".getBytes(StandardCharsets.UTF_8));
  }

  /**
   * The discriminating regression: a fully valid dataset (one that would pass every sqlite check
   * and reach activation) with a traversal county. Without the guard, activation renames the victim
   * aside and then deletes it; with the guard it is rejected and the victim is untouched.
   */
  @Test
  public void validDatasetWithTraversalCountyNeverActivatesOverVictim() throws Exception {
    byte[] valid = buildValidFixture("../imagery");
    AddressBundleImporter.ImportResult sanity =
        importer.importFromInto(new ByteArrayInputStream(valid), "台中市", null);
    assertThat(sanity.isSuccess()).as("fixture is otherwise importable").isTrue();

    AddressBundleImporter.ImportResult r =
        importer.importFromInto(new ByteArrayInputStream(valid), "../imagery", null);

    assertThat(r.isSuccess()).isFalse();
    assertThat(((AddressBundleImporter.ImportResult.Failure) r).reason())
        .isEqualTo(AddressBundleImporter.ImportResult.Reason.INVALID_COUNTY);
    assertThat(Files.readAllBytes(victim.resolve("tile.bin")))
        .isEqualTo("keep".getBytes(StandardCharsets.UTF_8));
    assertThat(Files.exists(victim.resolve("places.sqlite"))).isFalse();
  }

  private void assertRejectedWithoutSideEffects(String county) throws IOException {
    AddressBundleImporter.ImportResult r =
        importer.importFromInto(new ByteArrayInputStream(new byte[64]), county, null);

    assertThat(r.isSuccess()).isFalse();
    AddressBundleImporter.ImportResult.Failure fail =
        (AddressBundleImporter.ImportResult.Failure) r;
    assertThat(fail.reason()).isEqualTo(AddressBundleImporter.ImportResult.Reason.INVALID_COUNTY);
    assertThat(fail.details()).isNotBlank();
    assertThat(Files.readAllBytes(victim.resolve("tile.bin")))
        .isEqualTo("keep".getBytes(StandardCharsets.UTF_8));
    try (Stream<Path> siblings = Files.list(fs.getActiveDir().getParent())) {
      assertThat(siblings.map(p -> p.getFileName().toString()))
          .as("no staging or active-old-* dir may be left behind")
          .noneMatch(n -> n.startsWith(".staging-") || n.startsWith("active-old-"));
    }
  }

  /** Minimal schema-v2 dataset that passes every importer check up to activation. */
  private byte[] buildValidFixture(String metadataCounty) throws Exception {
    Path fixture = tmp.newFile("fx-" + UUID.randomUUID() + ".sqlite").toPath();
    Files.delete(fixture);
    try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + fixture)) {
      try (Statement s = c.createStatement()) {
        s.executeUpdate("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        s.executeUpdate("INSERT INTO metadata VALUES ('schema_version','2')");
        s.executeUpdate("INSERT INTO metadata VALUES ('source','tgos')");
        s.executeUpdate("INSERT INTO metadata VALUES ('county','" + metadataCounty + "')");
        s.executeUpdate("INSERT INTO metadata VALUES ('data_date','115-01')");
        s.executeUpdate(
            "CREATE TABLE places ("
                + "id INTEGER PRIMARY KEY, source TEXT NOT NULL, osm_id INTEGER,"
                + " lat REAL NOT NULL, lon REAL NOT NULL,"
                + " name TEXT, display_name TEXT NOT NULL, display_name_halfwidth TEXT NOT NULL,"
                + " district_code TEXT NOT NULL, county TEXT NOT NULL, township TEXT NOT NULL,"
                + " village TEXT, neighbor TEXT, street TEXT, area TEXT,"
                + " lane TEXT, alley TEXT, number TEXT)");
        s.executeUpdate(
            "CREATE VIRTUAL TABLE places_rtree USING rtree("
                + "id, min_lat, max_lat, min_lon, max_lon)");
      }
    }
    return Files.readAllBytes(fixture);
  }
}

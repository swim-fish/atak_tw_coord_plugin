package com.atakmap.android.twcoord.address;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Runs the shared SQL against a real SQLite engine with the generator's R*Tree layout. Uses
 * Robolectric because loading the JDBC driver outside its sandbox hides the driver from the other
 * SQLite tests.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class HouseNumberQueryTest {

  private static List<String> query(Connection db, int limit) throws Exception {
    String[] args = HouseNumberQuery.args(24.10, 120.60, 24.20, 120.70, limit);
    List<String> numbers = new ArrayList<>();
    try (PreparedStatement statement = db.prepareStatement(HouseNumberQuery.SQL)) {
      for (int i = 0; i < args.length; i++) {
        // Android binds every argument as text.
        statement.setString(i + 1, args[i]);
      }
      try (ResultSet rows = statement.executeQuery()) {
        while (rows.next()) numbers.add(rows.getString(3));
      }
    }
    return numbers;
  }

  @Test
  public void returnsOnlyNumberedPlatesInsideTheBox() throws Exception {
    try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
        Statement s = db.createStatement()) {
      s.execute(
          "CREATE TABLE places(id INTEGER PRIMARY KEY, lat REAL, lon REAL, number TEXT,"
              + " display_name TEXT)");
      s.execute(
          "CREATE VIRTUAL TABLE places_rtree USING rtree(id, min_lat, max_lat, min_lon, max_lon)");
      s.execute(
          "INSERT INTO places(id, lat, lon, number) VALUES (1,24.15,120.65,'１號'),(2,24.16,120.66,'２號'),"
              + "(3,24.15,120.65,''),(4,24.15,120.65,NULL),"
              + "(5,24.25,120.65,'north'),(6,24.05,120.65,'south'),"
              + "(7,24.15,120.75,'east'),(8,24.15,120.55,'west')");
      s.execute("INSERT INTO places_rtree SELECT id, lat, lat, lon, lon FROM places");

      assertThat(query(db, 10)).containsExactlyInAnyOrder("１號", "２號");
      assertThat(query(db, 1)).hasSize(1);
    }
  }
}

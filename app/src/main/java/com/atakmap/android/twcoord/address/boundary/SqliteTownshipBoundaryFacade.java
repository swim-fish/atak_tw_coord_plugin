package com.atakmap.android.twcoord.address.boundary;

import android.database.Cursor;
import com.atakmap.android.twcoord.address.geo.BoundaryGeometry;
import com.atakmap.coremap.log.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link TownshipBoundaryFacade} over anything that yields an {@link android.database.Cursor} —
 * i.e. the Robolectric/xerial test path (android {@code SQLiteDatabase}) AND the Requery fallback
 * ({@code io.requery.android.database.sqlite.SQLiteDatabase}, whose {@code rawQuery} also returns
 * an {@code android.database.Cursor}). The ATAK-native production primary uses the sibling {@link
 * AtakDatabasesTownshipBoundary} ({@code CursorIface}).
 *
 * <p>All query results feed {@link BoundaryResolver}, which owns the (tested) covers/snap logic.
 * Every method swallows {@link Throwable} → safe default + {@code Log.w} (Constitution VI).
 */
public final class SqliteTownshipBoundaryFacade implements TownshipBoundaryFacade {

  private static final String TAG = "SqliteTownshipBoundary";

  /** Minimal query seam so the facade can wrap either an android or a Requery SQLiteDatabase. */
  public interface CursorQuerier extends AutoCloseable {
    Cursor rawQuery(String sql, String[] args);

    @Override
    void close();
  }

  private final CursorQuerier db;
  private final BoundaryResolver.GeometryCache geometryCache = new BoundaryResolver.GeometryCache();
  private volatile Boolean rtreePrefilterUsable;
  private final BoundaryResolver.RowSource rowSource =
      new BoundaryResolver.RowSource() {
        @Override
        public List<BoundaryResolver.Row> rowsInBbox(
            int adminLevel, double lat, double lon, double padDeg) {
          return SqliteTownshipBoundaryFacade.this.rowsInBbox(adminLevel, lat, lon, padDeg);
        }

        @Override
        public BoundaryGeometry geometryOf(long id) {
          return geometryCache.getOrLoad(id, () -> readWkb(id));
        }
      };

  public SqliteTownshipBoundaryFacade(CursorQuerier db) {
    this.db = db;
  }

  @Override
  public LocalityResult localityAt(double lat, double lon, double snapMeters) {
    return BoundaryResolver.resolve(rowSource, lat, lon, snapMeters);
  }

  private boolean isRtreePrefilterUsable() {
    Boolean cached = rtreePrefilterUsable;
    if (cached != null) return cached;
    boolean usable = false;
    try (Cursor c =
        db.rawQuery(
            "SELECT 1 FROM townships t JOIN townships_rtree r ON r.id = t.id"
                + " WHERE r.min_lat <= CAST(? AS REAL) AND r.max_lat >= CAST(? AS REAL)"
                + "   AND r.min_lon <= CAST(? AS REAL) AND r.max_lon >= CAST(? AS REAL) LIMIT 1",
            new String[] {"90.0", "-90.0", "180.0", "-180.0"})) {
      usable = c.moveToFirst();
    } catch (Throwable t) {
      Log.w(TAG, "rtree prefilter capability probe failed; falling back to level scan", t);
      usable = false;
    }
    rtreePrefilterUsable = usable;
    return usable;
  }

  private List<BoundaryResolver.Row> rowsInBbox(
      int adminLevel, double lat, double lon, double pad) {
    if (!isRtreePrefilterUsable()) {
      return allRowsAtLevel(adminLevel);
    }
    List<BoundaryResolver.Row> out = new ArrayList<>();
    try (Cursor c =
        db.rawQuery(
            "SELECT t.id, t.name_zh, t.county_zh"
                + "  FROM townships t JOIN townships_rtree r ON r.id = t.id"
                + " WHERE t.admin_level = ?"
                + "   AND r.min_lat <= CAST(? AS REAL) AND r.max_lat >= CAST(? AS REAL)"
                + "   AND r.min_lon <= CAST(? AS REAL) AND r.max_lon >= CAST(? AS REAL)",
            new String[] {
              Integer.toString(adminLevel),
              Double.toString(lat + pad),
              Double.toString(lat - pad),
              Double.toString(lon + pad),
              Double.toString(lon - pad)
            })) {
      while (c.moveToNext()) {
        long id = c.getLong(0);
        String name = c.isNull(1) ? null : c.getString(1);
        String county = c.isNull(2) ? null : c.getString(2);
        if (name == null) continue;
        out.add(new BoundaryResolver.Row(id, name, county));
      }
    } catch (Throwable t) {
      Log.w(TAG, "rowsInBbox(level=" + adminLevel + ") threw", t);
    }
    return out;
  }

  private List<BoundaryResolver.Row> allRowsAtLevel(int adminLevel) {
    List<BoundaryResolver.Row> out = new ArrayList<>();
    try (Cursor c =
        db.rawQuery(
            "SELECT id, name_zh, county_zh FROM townships WHERE admin_level = ?",
            new String[] {Integer.toString(adminLevel)})) {
      while (c.moveToNext()) {
        long id = c.getLong(0);
        String name = c.isNull(1) ? null : c.getString(1);
        String county = c.isNull(2) ? null : c.getString(2);
        if (name == null) continue;
        out.add(new BoundaryResolver.Row(id, name, county));
      }
    } catch (Throwable t) {
      Log.w(TAG, "allRowsAtLevel(level=" + adminLevel + ") threw", t);
    }
    return out;
  }

  private byte[] readWkb(long id) {
    try (Cursor c =
        db.rawQuery(
            "SELECT geometry_wkb FROM townships WHERE id = ?", new String[] {Long.toString(id)})) {
      if (c.moveToNext() && !c.isNull(0)) {
        return c.getBlob(0);
      }
    } catch (Throwable t) {
      Log.w(TAG, "readWkb(id=" + id + ") threw", t);
    }
    return null;
  }

  /** Package-private diagnostic for tests verifying bounded LRU geometry caching. */
  int cachedGeometryCount() {
    return geometryCache.size();
  }

  @Override
  public List<String> counties() {
    return names(
        "SELECT name_zh FROM townships WHERE admin_level = 4 ORDER BY name_zh", new String[0]);
  }

  @Override
  public List<String> districtsOf(String county) {
    if (county == null || county.isEmpty()) return new ArrayList<>();
    return names(
        "SELECT name_zh FROM townships WHERE county_zh = ? AND admin_level IN (7, 8)"
            + " ORDER BY name_zh",
        new String[] {county});
  }

  private List<String> names(String sql, String[] args) {
    List<String> out = new ArrayList<>();
    try (Cursor c = db.rawQuery(sql, args)) {
      while (c.moveToNext()) {
        if (!c.isNull(0)) out.add(c.getString(0));
      }
    } catch (Throwable t) {
      Log.w(TAG, "names query threw", t);
    }
    return out;
  }

  @Override
  public void close() {
    geometryCache.clear();
    try {
      db.close();
    } catch (Throwable t) {
      Log.w(TAG, "close threw", t);
    }
  }
}

package com.atakmap.android.twcoord.address.labels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.atakmap.android.twcoord.address.HouseNumberPoint;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class HouseNumberLabelPlannerTest {

  private static final double LAT = 24.1447;
  private static final double LON = 120.6777;
  private static final double RES = 0.25;

  private static HouseNumberPoint plate(double lat, double lon, String number) {
    return new HouseNumberPoint(lat, lon, number, "大誠街" + number);
  }

  private static List<String> texts(List<HouseNumberPoint> points, double resolution) {
    return HouseNumberLabelPlanner.plan(points, resolution, 100, 40).stream()
        .map(l -> l.text)
        .sorted()
        .collect(Collectors.toList());
  }

  @Test
  public void number_isShownInCompactHalfwidthForm() {
    assertThat(HouseNumberLabelPlanner.shortNumber("９９號")).isEqualTo("99");
    assertThat(HouseNumberLabelPlanner.shortNumber("２之３之２號")).isEqualTo("2-3-2");
    assertThat(HouseNumberLabelPlanner.shortNumber("臨１２號")).isEqualTo("臨12");
  }

  @Test
  public void platesAtOnePosition_becomeOneLabelWithRemainingCount() {
    List<HouseNumberPoint> points =
        Arrays.asList(
            plate(LAT, LON, "８２２之１００號"),
            plate(LAT, LON, "８２２號"),
            plate(LAT, LON, "８２２號"),
            plate(LAT, LON, "８２２之２號"));

    assertThat(texts(points, RES)).containsExactly("822+");
  }

  @Test
  public void label_listsEveryDistinctFullAddressAtItsPosition() {
    List<HouseNumberPoint> points =
        Arrays.asList(
            plate(LAT, LON, "８２２之２號"),
            plate(LAT, LON, "８２２號"),
            plate(LAT, LON, "822號"),
            plate(LAT, LON, "８２２號"));

    assertThat(HouseNumberLabelPlanner.plan(points, RES, 100, 40).get(0).addresses)
        .containsExactly("大誠街８２２號", "大誠街８２２之２號");
  }

  @Test
  public void overlappingBoxes_keepTheFirstAndTapsFindTheNearest() {
    HouseNumberLabelPlanner.Label a =
        new HouseNumberLabelPlanner.Label(LAT, LON, "1號", Collections.emptyList());
    HouseNumberLabelPlanner.Label b =
        new HouseNumberLabelPlanner.Label(LAT, LON, "2號", Collections.emptyList());
    LabelBoxes boxes = new LabelBoxes();

    assertThat(boxes.place(a, 0, 0, 50, 20)).isTrue();
    assertThat(boxes.place(b, 40, 10, 90, 30)).isFalse();
    assertThat(boxes.place(b, 60, 0, 110, 20)).isTrue();
    assertThat(boxes.hit(25, 10, 8)).isSameAs(a);
    assertThat(boxes.hit(57, 10, 8)).isSameAs(b);
    assertThat(boxes.hit(25, 40, 8)).isNull();
  }

  @Test
  public void edgeColor_defaultsToYellowForMissingOrUnknownValues() {
    assertThat(HouseNumberEdgeColor.fromPrefValue(null)).isEqualTo(HouseNumberEdgeColor.YELLOW);
    assertThat(HouseNumberEdgeColor.fromPrefValue("PINK")).isEqualTo(HouseNumberEdgeColor.YELLOW);
    assertThat(HouseNumberEdgeColor.fromPrefValue("BLACK")).isEqualTo(HouseNumberEdgeColor.BLACK);
  }

  @Test
  public void crowdedPlates_areThinnedAndReturnWhenZoomedIn() {
    // 4 m apart: 16 px at 0.25 m/px (too close for 100 px cells), 160 px at 0.025 m/px.
    double step = 4.0 / LabelArea.metresPerDegreeLon(LAT);
    List<HouseNumberPoint> row = new ArrayList<>();
    for (int i = 0; i < 20; i++) row.add(plate(LAT, LON + i * step, (i + 1) + "號"));

    assertThat(texts(row, RES).size()).isBetween(3, 5);
    assertThat(texts(row, 0.025)).hasSize(20);
  }

  @Test
  public void result_doesNotDependOnRowOrder() {
    double step = 4.0 / LabelArea.metresPerDegreeLon(LAT);
    List<HouseNumberPoint> row = new ArrayList<>();
    for (int i = 0; i < 20; i++) row.add(plate(LAT, LON + i * step, (i + 1) + "號"));
    List<String> forward = texts(row, RES);
    Collections.reverse(row);

    assertThat(texts(row, RES)).isEqualTo(forward);
  }

  @Test
  public void noPlates_giveNoLabels() {
    assertThat(texts(Collections.emptyList(), RES)).isEmpty();
  }

  @Test
  public void loadedArea_servesShortPansButNotLongPansOrZoom() {
    LabelArea area = LabelArea.around(LAT, LON, 2400, 1080, RES);
    double tenMetres = 10.0 / LabelArea.metresPerDegreeLat();

    assertThat(area.serves(LAT, LON, 2400, 1080, RES)).isTrue();
    assertThat(area.serves(LAT + tenMetres, LON, 2400, 1080, RES)).isTrue();
    assertThat(area.serves(LAT + 20 * tenMetres, LON, 2400, 1080, RES)).isFalse();
    assertThat(area.serves(LAT, LON, 2400, 1080, RES / 2)).isFalse();
  }

  @Test
  public void groundScale_isMeasuredBetweenTwoScreenPoints() {
    double fiftyMetresEast = 50.0 / LabelArea.metresPerDegreeLon(LAT);
    double fiftyMetresNorth = 50.0 / LabelArea.metresPerDegreeLat();

    assertThat(LabelArea.metresPerPixel(LAT, LON, LAT, LON + fiftyMetresEast, 200))
        .isCloseTo(0.25, within(1e-6));
    assertThat(LabelArea.metresPerPixel(LAT, LON, LAT + fiftyMetresNorth, LON, 200))
        .isCloseTo(0.25, within(1e-6));
  }
}

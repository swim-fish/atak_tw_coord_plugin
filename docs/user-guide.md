# TW Coordinates Plugin — User Guide

**Version:** v1.7.0

**Language:** English · [Taiwan Traditional Chinese](user-guide_zh.md)

TW Coordinates adds Taiwan coordinate and offline address support to ATAK.
Coordinate and address entry are integrated into ATAK's native **Go To →
Taiwan** pane. The plugin exposes one Tools item, **TW Coordinates**, for
offline data management and settings.

A PDF version with numbered screenshots ships with each release
(`usermanual-v<VERSION>.pdf`) and inside the plugin APK.

## Choose a task

| I want to… | Start here |
|---|---|
| Install the plugin and confirm it loaded | [First-time setup](#first-time-setup) |
| Go to a Taipower, TWD97, or TWD67 coordinate | [Go to a Taiwan coordinate](#go-to-a-taiwan-coordinate) |
| Find a Taiwan address without a network | [Go to an offline address](#go-to-an-offline-address) |
| Inspect a map item in Taiwan formats | [Convert a map item's coordinate](#convert-a-map-items-coordinate) |
| Import, replace, or remove address data | [Manage offline address data](#manage-offline-address-data) |
| Show house numbers on the map | [Show house numbers on the map](#show-house-numbers-on-the-map) |
| Show, copy, or configure map readouts | [Use and configure map readouts](#use-and-configure-map-readouts) |
| Recover from an error | [Troubleshooting](#troubleshooting) |

## How the plugin fits into ATAK

There are three current entry paths:

| ATAK path | Use it for |
|---|---|
| **Go To → Taiwan** | Enter Taipower, TWD97, TWD67, or an imported address |
| Map item details → **Coordinate** → **Taiwan** | Inspect the item's coordinate and nearby offline address |
| Tools → **TW Coordinates** | Manage offline data, then open plugin settings |

ATAK owns the Go To dialog, **Auto Fill**, **Clear**, **Copy**, and final
confirmation. The plugin supplies the Taiwan pane and performs local
conversion or lookup.

## First-time setup

### Prerequisites

- An APK built for the target ATAK signing line.
- An offline address bundle only if you need address search, address
  readouts, or house numbers. Coordinate conversion does not require a dataset.

### Install and verify

1. Install the plugin APK.
2. Open ATAK and enable **TW Coordinates** when prompted.
3. Open **Settings → Plugins** or **TAK Package Mgmt** and confirm the plugin
   reports **Loaded**.
4. Open ATAK **Go To** and confirm **Taiwan** is available.
5. Open Tools and confirm the single plugin item is **TW Coordinates**.

Setup is complete when both the **Taiwan** pane and **TW Coordinates** Tools
item are available.

Upgrades normally retain imported county datasets and current preferences.
After an upgrade, reload or restart ATAK if a retired Tools item remains in
ATAK's cache.

## Go to a Taiwan coordinate

1. Open ATAK **Go To → Taiwan**.
2. Select **Taipower**, **TWD97**, or **TWD67**.
3. Enter the coordinate:

   | System | Required input |
   |---|---|
   | Taipower | A main-island code such as `H7509 DB40` (9 characters, 10 m) or `H7509 DB4016` (11 characters, 1 m) |
   | TWD97 | Integer easting and northing in metres, plus TM2 zone 121 or 119 |
   | TWD67 | Integer easting and northing in metres, plus TM2 zone 121 or 119 |

4. For Taipower, choose the layout that suits the source:

   Use the mode action at the far right of the Taipower row. Its label names
   the layout that will open.

   - **Single field** is best for typing or pasting the complete code.
   - **Guided fields** separates the same code into `H` / `7509` / `DB` /
     `40` or `4016`. The first three complete groups advance automatically.
     Two final digits remain focused so you can add two more digits for 1 m
     precision.

5. Resolve any validation message. The first 100 m letter must be A-H and the
   second must be A-E. An invalid letter remains visible for correction and
   cannot produce a point.
6. Tap ATAK's **OK** to perform the Go To action.

<p align="center">
<img src="images/26a-native-taipower-single.png" alt="ATAK Go To Taiwan Taipower page in single-field mode with the Guided fields action at the far right" width="900"><br>
<sub>Single field is active. Tap the far-right <strong>Guided fields</strong> action to show the same draft as four guided groups; the coordinate value is redacted.</sub>
</p>

<p align="center">
<img src="images/26b-native-taipower-split.png" alt="ATAK Go To Taiwan Taipower page in guided-fields mode with four inputs and the Single field action at the far right" width="900"><br>
<sub>Guided fields separates region, four digits, two 100 m letters, and two-or-four precision digits. Tap <strong>Single field</strong> to return without changing the coordinate; values are redacted.</sub>
</p>

The task succeeds when ATAK accepts the coordinate and moves to the requested
point. Zone 121 is used for the main island; zone 119 is used for applicable
outer-island points. Taipower is main-island only, and TWD67 zone 119 displays
an accuracy advisory.

Selecting a field shows the normal inline keyboard without replacing the Go To
screen. **Next** stays within the Taiwan pane. **Done** closes the keyboard; it
does not confirm or move the map.

For coverage and accuracy limits, see
[Coordinate systems, coverage, and accuracy](reference/coordinate-systems.md).

### Use ATAK's host controls

- **Auto Fill** converts ATAK's current point into all four Taiwan tabs in one
  action. It keeps the current tab selected; Address may briefly show its
  offline lookup progress.
- **Clear** clears only the active tab. On Address, it also cancels the active
  lookup and candidate set.
- **Copy** copies the active canonical representation without moving the map.

## Go to an offline address

### Prerequisite

Import the boundary data and the county dataset that contains the address. See
[Manage offline address data](#manage-offline-address-data) if the data is not
installed yet.

### Find and confirm an address

1. Open ATAK **Go To → Taiwan → Address**.
2. Use **Single field** to paste or type one complete address, or switch to
   **Structured fields**.
3. In structured mode, use the first equal-width row for county/city and
   district/township, then use the second equal-width row for road/locality and
   house-number/floor.
4. Wait for local search to finish.
5. If one address resolves, review it. If ATAK shows **Multiple addresses
   match**, tap **Choose result** and select the intended administrative and
   road context.
6. Tap ATAK's **OK** to perform the Go To action.

The task succeeds when ATAK accepts the resolved address and moves to it.
Selecting a candidate alone does not move the map; ATAK's final confirmation
does.

Switching between the two input modes preserves the same draft. Common `台` /
`臺`, full-width digits, spacing, punctuation, and address-unit numeral
variants are normalized locally.

<p align="center">
<img src="images/23a-native-address-full.png" alt="ATAK Go To Taiwan Address pane in single-field mode" width="900"><br>
<sub>Use Single field for pasted or complete addresses; address content is redacted.</sub>
</p>

<p align="center">
<img src="images/27-native-address-structured.png" alt="ATAK Go To Taiwan Address pane in compact structured mode with two equal-width field rows" width="900"><br>
<sub>Structured fields places county/city with district/township in the first 1:1 row, then road/locality with house-number/floor in the second. The far-right action returns to <strong>Single field</strong>; address values are redacted.</sub>
</p>

If no matching dataset is installed, Address displays data-management
guidance while the coordinate tabs remain usable. For candidate behavior and
detailed examples, see the
[Native Taiwan Address feature guide](tw-addr-search.md).

## Convert a map item's coordinate

1. Open the map item's details.
2. Tap its **Coordinate** value.
3. In **Convert Coordinate**, select **Taiwan**.
4. Switch among **Taipower**, **TWD97**, **TWD67**, and **Address**.

The coordinate tabs are prepared immediately. Address resolves asynchronously
from the map item's exact WGS84 point. A nearby address may be displayed, but
the plugin never replaces or snaps the ATAK point to that address record.

The task succeeds when the requested Taiwan representation appears while the
original map-item position remains unchanged.

<p align="center">
<img src="images/20-atak-point-detail-coordinate.jpg" alt="ATAK map-item details with the Coordinate value available" width="420"><br>
<sub>Tap the Coordinate value to open Convert Coordinate.</sub>
</p>

<p align="center">
<img src="images/21-atak-convert-coordinate.jpg" alt="ATAK Convert Coordinate dialog with the Taiwan pane beside built-in panes" width="900"><br>
<sub>Taiwan is available beside ATAK's built-in coordinate panes.</sub>
</p>

In a read-only host dialog, resolved values remain visible while inputs,
selectors, and candidate actions are disabled.

## Manage offline address data

Open Tools → **TW Coordinates**. This is the plugin's only public Tools item and
opens the offline-data manager directly.

<p align="center">
<img src="images/08-tools-menu.jpg" alt="ATAK Tools showing the TW Coordinates tile, the plugin's only public Tools item" width="190"><br>
<sub>Coordinate and address entry are in ATAK Go To → Taiwan; Tools retains only TW Coordinates for data management and settings.</sub>
</p>

### Import data

1. Tap **Import…**.
2. Select a supported ZIP bundle or SQLite dataset.
3. Keep ATAK open while the progress card is visible.
4. Confirm the imported county appears with its data date, row count, and
   storage size.

Address search and readouts are ready when the boundary data and applicable
county both appear as active data.

### Replace or remove a county

- To update a county, tap its **⋮** menu, choose **Replace…**, and select the
  newer file. Existing data remains active unless replacement succeeds.
- To reclaim storage, tap **⋮** and choose **Remove**, then confirm. Removal
  deletes that county's local active data; re-import the dataset to restore it.

<p align="center">
<img src="images/24-offline-address-data.png" alt="TW Coordinates offline-data manager with the settings button, usage summary, and imported county rows" width="700"><br>
<sub>The Tools item opens this manager; the top button opens TW Coordinates settings.</sub>
</p>

For supported bundles, storage planning, status fields, and import-error
recovery, see [Offline address data](tw-offline-addr.md).

## Show house numbers on the map

House numbers help you find a door when the map is zoomed in close. They come
from the imported address data. This function is a prototype and is off by
default.

1. Import the county that you need. See
   [Manage offline address data](#manage-offline-address-data).
2. Open Tools → **TW Coordinates** and turn on **Show house numbers on map**.
3. Tap an outline color that stands out on your map. A check mark shows the
   color in use.
4. Close the page and zoom in until the scale bar shows about 100 m or less.
5. Tap a number to read the full address.

<p align="center">
<img src="images/28-house-number-switch.jpg" alt="TW Coordinates page with the settings button, the house-number switch, six outline colors, and the storage summary" width="600"><br>
<sub>The switch and the colors are also in TW Coordinates settings.</sub>
</p>

- Only the number is shown: `6-1` is No. 6-1 (6 號之 1).
- `+` after a number means that more addresses are recorded at the same
  position. Tap the number to list them.
- Where numbers would overlap, some are left out. Zoom in to see more.
- A number is drawn at the position recorded in the address data, which can
  differ from the door itself. Confirm on site.

<p align="center">
<img src="images/29-house-numbers-map.jpg" alt="House numbers with a yellow outline on an orthophoto, including 6-1 and 29+" width="900"><br>
<sub>Simulated position in Taichung. Base map: National Land Surveying and Mapping Center (NLSC), Taiwan.</sub>
</p>

<p align="center">
<img src="images/30-house-number-addresses.jpg" alt="Dialog titled Addresses here (2) that lists two full addresses" width="700"><br>
<sub>Tapping 29+ lists both addresses at that position.</sub>
</p>

## Use and configure map readouts

The plugin can display coordinate rows for:

| Label | Point represented |
|---|---|
| **MAP** | Map centre |
| **ME** | Own position |
| **TGT** | Selected target |

Each row uses the selected Taipower, TWD97, or TWD67 display unit. Tap a
coordinate readout to copy the exact displayed string. Optional address rows
show the nearest imported address, a direction arrow, and `~` / `~~`
confidence markers. While the position keeps moving, the address row updates
about once a second and can trail the coordinate slightly. If the county is not
imported, or no address lies within 500 m, the row shows the county and district
only.

To change readouts and other plugin options, use either path:

- Tools → **TW Coordinates** → **TW Coordinates settings**
- **Settings → Tool Preferences → Specific Tool Preferences → TW Coordinates**

Settings include the display unit, the **Show on-map readout** master switch,
a MAP / ME / TGT group with separate coordinate and address switches, the
house-number switch and color, confidence preset, Address candidate ordering, and plugin UI language. By
default only the MAP coordinate row is shown; turn on the ME or TGT coordinate
switch to add those rows. Address switches are independent of the coordinate
switches, and turning off **Show on-map readout** hides every row. Changes
repaint the current readouts without requiring an ATAK restart.

## Troubleshooting

| Symptom | Check and recovery | Success check |
|---|---|---|
| **TW Coordinates** is missing from Tools | Confirm the plugin is **Loaded**. Reload or restart ATAK after an upgrade. | One **TW Coordinates** tile appears. |
| **Taiwan** is missing from Go To | Confirm the plugin is **Loaded**, then reopen Go To or restart ATAK. | **Taiwan** appears beside ATAK's coordinate panes. |
| Address says no matching dataset | Open **TW Coordinates** and import the boundary data plus the applicable county. | The county is active and Address can search it. |
| Address returns several rows | Tap **Choose result** and compare county, district, road, and number. | The selected result resolves before ATAK confirmation. |
| Address returns no match | Verify the imported county, then try **Structured fields** to make the administrative context explicit. | One result resolves or a relevant candidate list appears. |
| Readout shows a coordinate but no address | Confirm the county dataset is active and enable the corresponding MAP/ME/TGT address row in settings. | An address appears when the point is inside installed coverage. |
| No house numbers on the map | Turn on **Show house numbers on map**, import the county, and zoom in until the scale bar shows about 100 m or less. | House numbers appear on the map. |
| Some house numbers are missing | Zoom in. Numbers that would overlap are left out. | More numbers appear. |
| Taipower reports an invalid 100 m letter | Keep the first letter within A-H and the second within A-E. In guided mode, correct the visible two-letter group. | The validation message clears and the coordinate can resolve. |
| Taipower shows `out of range` | Taipower covers the main island only. Use TWD97/TWD67 zone 119 where applicable. | The point is represented in a supported system. |
| Import fails | Keep existing data in place, review the displayed error, then retry with enough free space and a supported bundle. | The county appears as active data. |

All coordinate conversion and address lookup run locally. The plugin does not
require network access.

## More information

- [Documentation index](README.md)
- [Native Taiwan Address feature guide](tw-addr-search.md)
- [Offline address data feature guide](tw-offline-addr.md)
- [Coordinate systems, coverage, and accuracy](reference/coordinate-systems.md)
- [Current UI contracts](ui/README.md)
- [Report an issue](https://github.com/swim-fish/atak_tw_coord_plugin/issues)

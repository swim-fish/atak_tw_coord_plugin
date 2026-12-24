#import "@preview/polylux:0.4.0": *
#import "formatting.typ": *

#show: userguide.with(
   plugin-name: "TW Coordinates",
   plugin-version: "1.7.0",
   platform: "ATAK",
   platform-version: "5.5.0",
   lang: "en",
)

// Screenshots and callout positions (scripts/manual-figures.py).
#let figs = json("img/en/marks.json")
#let ui = ui-page.with("img/en", figs)
#let flow = flow-page.with("img/en", figs)

#tak-slide[
  = Overview
#toolbox.side-by-side(columns: (.75fr, 9fr))[
#image("plugin_icon.png", width: 70%)
][
TW Coordinates adds Taiwan coordinates and offline Taiwan addresses to ATAK:

- *Go To → Taiwan*: go to a Taipower, TWD97 or TWD67 coordinate, or to an address.
- *Convert Coordinate → Taiwan*: read a map item's position in the same formats.
- *Map readouts*: the coordinate and nearest address of the map centre, your position and the selected target.
- *House numbers*: the house numbers around you, drawn on the map at close zoom.
- *Tools → TW Coordinates*: import address data, switch house numbers and open the settings.

All conversions and address lookups run on the device; no network is needed. Address functions need address data, which you import once.

The screenshots use a simulated position in Taichung.
]
]

#tak-slide[
  = Install and Check

+ Install the plug-in that matches your ATAK version, then open ATAK and enable *TW Coordinates* when asked.
+ In *TAK Package Mgmt*, check that the plug-in is *Loaded*.
+ Open *Go To* and check that the *Taiwan* tab is there.
+ Open *Tools* and check that *TW Coordinates* is there.

An upgrade keeps the imported address data and your settings. If an old item stays in the Tools menu, restart ATAK.
]

#tak-slide[
  = Address Data

Address search, address readouts and house numbers use address data stored on the device. Coordinates work without it.

- Import a ZIP bundle or a `.sqlite` dataset. A bundle can hold several counties and the boundary data.
- Import the boundary data too: with it, the plug-in looks up each point only in the county that contains it.
- A county can be replaced with newer data or removed. The old data stays in use until the new file has been checked.
- Keep ATAK open while the import progress is shown.
]

#ui([TW Coordinates page: top], "page_top", (
  [*TW Coordinates settings*: opens all settings of the plug-in.],
  [*Show house numbers on map*: switches the house numbers on or off. The map changes at once.],
  [The outline color in use.],
  [Tap a color to use it: yellow, orange, green, cyan, white or black. A check mark shows the current one. The colors are hidden while house numbers are off.],
  [Storage used by the address data.],
))

#ui([TW Coordinates page: address data], "page_data", (
  [Total storage, and the share of each county and of the base (boundary) data.],
  [An imported county, with its data date and number of addresses.],
  [*⋮*: *Replace…* the county with a newer file, or *Remove* it.],
  [*Import…*: choose a ZIP bundle or a `.sqlite` dataset.],
))

#flow([Workflow: import address data], cols: 2, img-height: 8cm, (
  ("tools", [Open *Tools* and tap *TW Coordinates*.]),
  ("page_data", [Tap *Import…* (4) and choose the file. When the import is done, the county is in the list (2).]),
))

#tak-slide[
  = Go to a Coordinate

Open *Go To* and choose the *Taiwan* tab. Its four pages are *Taipower*, *TWD97*, *TWD67* and *Address*.

- *Taipower*: 9 characters give 10 m (`H7509 DB40`), 11 characters give 1 m (`H7509 DB4016`). Main island only.
- *TWD97* and *TWD67*: easting and northing in whole metres, and the TM2 zone. Zone 121 is for the main island, zone 119 for Penghu, Kinmen and Matsu.

TWD67 is less accurate: typically 3 to 5 m on the main island, and 10 to 20 m on the outer islands. TWD97 is within 1 m.
]

#ui([Go To: Taipower], "goto_taipower", (
  [The *Taiwan* tab.],
  [The other coordinate systems, and *Address*.],
  [The Taipower code. Type or paste it here.],
  [*Guided fields*: enters the same code in four parts.],
  [*Auto Fill*: fills all four pages from ATAK's current point.],
  [*Clear*: clears the open page only.],
  [Copies the value of the open page.],
  [*OK*: goes to the point.],
))

#ui([Go To: Taipower, guided fields], "goto_guided", (
  [Region: one letter.],
  [Four digits.],
  [The 100 m square: the first letter is A to H, the second A to E.],
  [Two digits (10 m) or four digits (1 m).],
  [*Single field*: back to one field. The code is kept.],
), note: [A complete part moves you on to the next one.])

#ui([Go To: TWD97 and TWD67], "goto_twd97", (
  [The selected system. TWD67 has the same fields.],
  [Easting, in whole metres.],
  [Northing, in whole metres.],
), note: [The TM2 zone (121 or 119) is below the northing. On a phone, scroll the fields up to see it.])

#tak-slide[
  = Go to an Address

Import the address data of the county first. The search accepts 台 and 臺, full-width digits, and digits or Chinese numerals.

- *Single field*: type or paste a complete address.
- *Structured fields*: enter the county, district, road and number separately. Use it when a search finds nothing or too much.
- When several addresses match, tap *Choose result* and pick one.

Choosing a result does not move the map. ATAK moves when you tap *OK*.
]

#ui([Go To: Address], "goto_address", (
  [The *Address* page.],
  [The address. Type or paste it here.],
  [*Structured fields*: enters the address in four parts.],
))

#ui([Go To: Address, structured fields], "goto_structured", (
  [County or city. Tap to choose from the imported data.],
  [District or township.],
  [Road or place name.],
  [Lane, number and floor.],
  [*Single field*: back to one field. The address is kept.],
))

#flow([Workflow: go to an address], cols: 3, img-height: 5.5cm, (
  ("goto_open", [Open *Go To* and tap *Taiwan*.]),
  ("goto_address", [Tap *Address* (1), then enter the address (2).]),
  ("goto_ok", [Check the address found, then tap *OK*. The map moves there.]),
))

#tak-slide[
  = House Numbers on the Map

House numbers help you find a door when the map is zoomed in close. They come from the imported address data and are off by default. This function is a prototype.

- Switch them on in *Tools → TW Coordinates*, or in the settings.
- They appear when the scale bar shows about 100 m or less, and disappear when you zoom out.
- Only the number is shown: `6-1` is No. 6-1 (6 號之 1). Tap a number for the full address.
- Where numbers would overlap, some are left out. Zoom in to see more.
- Choose the outline color that stands out best on your map.

A number is drawn at the position recorded in the address data, which can differ from the door itself. Confirm on site.
]

#ui([House numbers on the map], "house_map", (
  [A house number.],
  [A sub-number: 6-1.],
  [*+* after a number: more addresses are recorded at the same position. Tap the number to list them.],
), note: [Yellow outline on the orthophoto. Base map: National Land Surveying and Mapping Center (NLSC), Taiwan.])

#ui([Full addresses of a house number], "house_tap", (
  [How many addresses are recorded at this position.],
  [The full addresses, as written in the address data.],
  [*OK*: closes the list.],
))

#flow([Workflow: show house numbers], cols: 2, img-height: 3.7cm, (
  ("tools", [Open *Tools* and tap *TW Coordinates*.]),
  ("page_switch", [Turn on *Show house numbers on map*, and choose a color.]),
  ("house_map", [Close the page and zoom in until the numbers appear.]),
  ("house_tap", [Tap a number to read the full address.]),
))

#tak-slide[
  = Map Readouts

The readouts show a position in the display unit you chose, and the nearest imported address.

#grid(columns: (1fr, 1fr), column-gutter: 1.5em, row-gutter: 0.6em,
  annotated("img/en/readout_map.jpg", figs.readout_map, max-width: 11cm),
  annotated("img/en/readout_me.jpg", figs.readout_me, max-width: 11cm),
  [*MAP*: the map centre. (1) nearest address, (2) coordinate.],
  [*ME*: your own position. (1) nearest address, (2) coordinate.],
)

- *TGT* is the selected target; it appears after you select a map item.
- Tap a coordinate to copy it.
- The arrow points from the position to the address. *\~* and *\~\~* mean that the address is farther away.
- By default only the MAP coordinate is shown. Turn on the other rows in the settings.
]

#tak-slide[
  = Settings

Open *Tools → TW Coordinates → TW Coordinates settings*, or *Settings → Tool Preferences → Specific Tool Preferences → TW Coordinates*. Changes apply at once.

- *MAP*, *ME* and *TGT* each have a switch for the coordinate and one for the address.
- *Show on-map readout* turns every readout off or on together.
- The house-number switch and color are the same as those on the TW Coordinates page.
]

#ui([Settings: top], "settings_top", (
  [*Display unit*: Taipower, TWD97 or TWD67 for the readouts.],
  [*UI language*: system language, English, Traditional Chinese or Japanese. ATAK's own texts do not change.],
  [*Show on-map readout*: the main switch of all readouts.],
  [*Address search result order*: by distance or by similarity.],
))

#ui([Settings: offline address data], "settings_house", (
  [*Show house numbers on map*: on or off.],
  [*House number outline color*.],
  [*Confidence indicator*: the distances at which *\~* and *\~\~* are put before an address.],
))

#tak-slide[
  = Convert a Map Item's Coordinate

+ Open the details of the map item and tap its *Coordinate*.
+ In *Convert Coordinate*, choose *Taiwan*.
+ Switch between *Taipower*, *TWD97*, *TWD67* and *Address*.

The address is the nearest one in the imported data. The map item is never moved to it.
]

#tak-slide[
  = Troubleshooting

#set text(size: 0.85em)
#table(columns: (1fr, 1.6fr), inset: 7pt, stroke: 0.5pt + luma(180),
  [*What you see*], [*What to do*],
  [No *Taiwan* tab, or no *TW Coordinates* in Tools], [Check that the plug-in is *Loaded*, then restart ATAK.],
  [No house numbers], [Turn them on, zoom in until the scale bar shows about 100 m or less, and check that the county has been imported.],
  [Some house numbers are missing], [Zoom in; numbers that would overlap are left out.],
  [A coordinate without an address], [Import the county, and turn on the address row in the settings.],
  [The readout shows a district only], [That county is not imported, or no address is within 500 m.],
  [The address trails the coordinate while the map follows a moving target], [The address row updates about once a second during movement.],
  [Taipower shows *out of range*], [Taipower covers the main island only. Use TWD97 zone 119.],
  [An import fails], [Read the message, check the free storage and try again. The old data stays in use.],
)
]

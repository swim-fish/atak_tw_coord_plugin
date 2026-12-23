#import "@preview/polylux:0.4.0": *

#let accent_color = rgb(227, 119, 18)

// Latin text in Latin Modern Sans; CJK text (the zh-TW manual) in the bundled Noto Sans TC subset.
#let sans = ("Latin Modern Sans", "Noto Sans TC")

// Words of the title and contents pages, per manual language.
#let labels = (
  en: (version: "Plug-in Version: ", contents: "Contents", date: "[day] [month repr:long] [year]"),
  zh: (version: "外掛套件版本：", contents: "目錄", date: "[year] 年 [month padding:none] 月 [day padding:none] 日"),
)

#let maybe-read(path) = context {
  let path-label = label(path)
   let first-time = query((context {}).func()).len() == 0
   if first-time or query(path-label).len() > 0 {
    read(path)
  } else {
    rect(width: 50%, height: 5em, fill: luma(235), stroke: 1pt)[
      #set align(center + horizon)
      Could not find #raw(path)
    ]
  }
}

#let tak-slide(title: [], body) = {
  slide({
    set text(font: sans, size: 15pt)

    show heading: it => {
      toolbox.register-section(it.body)
      line(length: 100%, stroke: accent_color)
      underline(it.body)
    }

    show heading: set text(accent_color)

    body
  })
}

#let tak-title-slide(
  plugin-name: [], 
  plugin-version: [], 
  platform: [], 
  platform-version: [],
  lang: "en") = {

  slide({
    set page(
      background: image("titlepage.svg", width: 100%),
    )

    set text(font: sans)

    if (platform != []) {
      place(
        top + left, 
        dy: 80pt,
        dx: 260pt,
        text(size: 30pt, weight: "bold", fill: white, platform)
      )
    }

    set align(center + horizon)
    set text(font: sans, tracking: 0pt)
    
    text(size: 32pt, plugin-name)
    text("\n\n")

    text(size: 1em, labels.at(lang).version)
    text(size: 1em, plugin-version)
    text("\n")
    
    if (platform-version != [] and platform != []) {
      text(platform + " " + platform-version)
      text("\n")
    }

    datetime.today().display(labels.at(lang).date)
  })
}

#let contents-slide(lang: "en") = {
  set align(center)
  set text(font: sans)
  
  set page(header: 
    underline(stroke: accent_color, strong(text(size: 24pt, labels.at(lang).contents)))
  )

  toolbox.side-by-side[][
    #outline(title: "")
  ][]
}

#let userguide(
  plugin-name: [], 
  platform: [], 
  platform-version: [], 
  plugin-version: [], 
  lang: "en",
  doc) = [

  #set page(paper: "presentation-16-9")

  #set text(lang: lang, region: if lang == "zh" { "tw" } else { none })

  #set par(justify: true)

  #tak-title-slide(
    plugin-name: plugin-name,
    plugin-version: plugin-version,
    platform-version: platform-version,
    platform: platform,
    lang: lang
  )

  #contents-slide(lang: lang)

  #set page(
    footer: context [
      #set align(right)
      #set text(10pt)
      #counter(page).display(
        "1 / 1",
        both: true,
      )
    ]
  )

  #doc
]

// A page title drawn like a heading but left out of the contents, for the screen and
// workflow pages that follow a section.
#let page-title(body) = block(below: 0.7em, {
  line(length: 100%, stroke: accent_color)
  text(size: 1.4em, weight: "bold", fill: accent_color, underline(body))
})

// A numbered callout: an orange disc with a white number.
#let callout(n) = box(
  circle(radius: 0.55em, fill: accent_color, stroke: 1pt + white,
    align(center + horizon, text(size: 0.75em, weight: "bold", fill: white, str(n)))),
)


// A screenshot with its numbered callouts and the frames round what to tap, scaled to fit
// max-width and max-height. entry is the shot's record in img/<lang>/marks.json (written by
// scripts/manual-figures.py): marks are (x, y, n) and taps (x1, y1, x2, y2), as fractions
// of the image.
#let annotated(path, entry, max-width: none, max-height: none) = layout(region => {
  let nat = measure(image(path))
  let mw = if max-width == none { region.width } else { max-width }
  let k = mw / nat.width
  if max-height != none { k = calc.min(k, max-height / nat.height) }
  let w = nat.width * k
  let h = nat.height * k
  box(width: w, height: h, stroke: 0.5pt + luma(150), {
    image(path, width: w, height: h)
    for m in entry.marks {
      place(top + left, dx: m.at(0) * w - 0.55em, dy: m.at(1) * h - 0.55em, callout(m.at(2)))
    }
    for t in entry.taps {
      place(top + left, dx: t.at(0) * w, dy: t.at(1) * h,
        rect(width: (t.at(2) - t.at(0)) * w, height: (t.at(3) - t.at(1)) * h,
          radius: 3pt, stroke: 2pt + accent_color))
    }
  })
})

// The numbered list beside an annotated screenshot.
#let legend(items) = {
  set text(size: 0.95em)
  set par(justify: false)
  grid(
    columns: (auto, 1fr),
    column-gutter: 0.5em,
    row-gutter: 0.7em,
    ..items.enumerate().map(((i, it)) => (callout(i + 1), it)).flatten(),
  )
}

// A page that explains one screen: the screenshot with callouts, and what each number is.
// dir is the image folder (img/en or img/zh) and data its marks.json.
#let ui-page(dir, data, title, shot, items, note: none, img-height: 10.4cm) = tak-slide({
  page-title(title)
  grid(
    columns: (auto, 1fr),
    column-gutter: 1.2em,
    annotated(dir + "/" + shot + ".jpg", data.at(shot), max-width: 15.5cm, max-height: img-height),
    {
      legend(items)
      if note != none {
        v(0.8em)
        set text(size: 0.95em)
        set par(justify: false)
        note
      }
    },
  )
})

// A workflow page: numbered steps, each a screenshot with a frame round what to tap and a
// line of text. steps is ((shot, body), ...); start is the number of the first step.
// section: a contents entry that starts at this page (the heading itself is not drawn).
#let flow-page(dir, data, title, steps, intro: none, start: 1, cols: 4, img-height: 3.9cm, section: none) = tak-slide({
  if section != none { place(hide(heading(level: 1, section))) }
  page-title(title)
  if intro != none {
    block(below: 0.6em, text(size: 0.9em, intro))
  }
  grid(
    columns: (1fr,) * cols,
    column-gutter: 0.7em,
    row-gutter: 0.7em,
    ..steps.enumerate().map(((i, s)) => block(width: 100%, {
      align(center, annotated(dir + "/" + s.at(0) + ".jpg", data.at(s.at(0)), max-height: img-height))
      v(0.25em)
      set text(size: 0.74em)
      set par(justify: false)
      grid(columns: (auto, 1fr), column-gutter: 0.35em, callout(start + i), s.at(1))
    })),
  )
})

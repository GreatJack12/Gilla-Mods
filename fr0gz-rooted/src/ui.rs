//! Page layout for Fr0gz Rooted: turns app state into draw ops and touch hit boxes.

use crate::render::{Line, Rgba, TextRenderer};

pub const COL_BG: Rgba = [0x0F, 0x14, 0x1A, 0xFF];
pub const COL_CARD: Rgba = [0x19, 0x21, 0x2B, 0xFF];
pub const COL_STROKE: Rgba = [0x2A, 0x36, 0x46, 0xFF];
pub const COL_STROKE_HI: Rgba = [0x3D, 0x5C, 0x2A, 0xFF];
pub const COL_TITLE: Rgba = [255, 255, 255, 255];
pub const COL_BODY: Rgba = [0xC7, 0xD0, 0xDB, 255];
pub const COL_MUTED: Rgba = [0x8B, 0x98, 0xA8, 255];
pub const COL_ACCENT: Rgba = [0x8B, 0xE0, 0x5B, 255];
pub const COL_ACCENT_OFF: Rgba = [0x2B, 0x36, 0x44, 255];
pub const COL_ON_ACCENT: Rgba = [0x0F, 0x1A, 0x0C, 255];
pub const COL_ERROR: Rgba = [0xFF, 0x8E, 0x80, 255];
pub const COL_SECONDARY: Rgba = [0xA9, 0xB6, 0xC5, 255];
pub const COL_SECONDARY_OFF: Rgba = [0x5E, 0x6B, 0x7A, 255];
pub const COL_BANNER_BOX: Rgba = [0x0C, 0x11, 0x17, 255];

pub const TAGLINE: &str = "Root \u{00b7} mod menu \u{00b7} real Gilla servers \u{2014} by Fr0gz";
pub const GILLA_BUILD: i64 = 515899;
pub const GILLA_PKG: &str = "com.playgilla.gilla";

#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
pub enum ImgId {
    Banner,
    Bg,
    App,
    Step1,
    Step2,
    Step3,
    Id,
}

impl ImgId {
    pub const ALL: [ImgId; 7] = [ImgId::Banner, ImgId::Bg, ImgId::App, ImgId::Step1, ImgId::Step2, ImgId::Step3, ImgId::Id];

    pub fn asset(self) -> &'static str {
        match self {
            ImgId::Banner => "banner.webp",
            ImgId::Bg => "bg.webp",
            ImgId::App => "ic_app.webp",
            ImgId::Step1 => "ic_step1.webp",
            ImgId::Step2 => "ic_step2.webp",
            ImgId::Step3 => "ic_step3.webp",
            ImgId::Id => "ic_id.webp",
        }
    }

    pub fn aspect(self) -> f32 {
        match self {
            ImgId::Banner => 1600.0 / 686.0,
            _ => 1.0,
        }
    }
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Action {
    CheckRoot,
    InstallMod,
    LaunchGilla,
    ArmBypass,
    StopBypass,
    RefreshStatus,
    ReadLog,
    IdStatus,
    IdNew,
    IdUnban,
    IdReset,
    OpenSettings,
    OpenGithub,
}

pub struct Hit {
    pub action: Action,
    pub x0: f32,
    pub y0: f32,
    pub x1: f32,
    pub y1: f32,
}

pub enum Op {
    RRect { x: f32, y: f32, w: f32, h: f32, r: f32, fill: Rgba, stroke: Option<(f32, Rgba)> },
    Image { img: ImgId, x: f32, y: f32, w: f32, h: f32, r: f32 },
    Text { lines: Vec<Line>, x: f32, y: f32, size: f32, bold: bool, color: Rgba },
}

pub struct Page {
    pub ops: Vec<Op>,
    pub hits: Vec<Hit>,
    pub content_h: f32,
}

pub struct State {
    pub rooted: Option<bool>,
    pub mod_ready: Option<bool>,
    pub gilla_code: Option<i64>,
    pub busy: bool,
    pub root_status: String,
    pub mod_status: String,
    pub play_status: String,
    pub identity_status: String,
    pub settings_status: String,
    pub log_text: String,
    pub error: Option<String>,
    pub version: &'static str,
}

struct Builder<'a> {
    tr: &'a TextRenderer,
    scale: f32,
    col_x: f32,
    content_w: f32,
    ix: f32,
    iw: f32,
    y: f32,
    ops: Vec<Op>,
    hits: Vec<Hit>,
}

impl<'a> Builder<'a> {
    fn put_text(&mut self, s: &str, x: f32, y: f32, sp: f32, bold: bool, color: Rgba, max_w: f32) -> f32 {
        let size = sp * self.scale;
        let lines = self.tr.layout(s, size, bold, max_w);
        let h = self.tr.line_height(size) * lines.len() as f32;
        self.ops.push(Op::Text { lines, x, y, size, bold, color });
        h
    }

    fn text(&mut self, s: &str, sp: f32, bold: bool, color: Rgba) -> f32 {
        let h = self.put_text(s, self.ix, self.y, sp, bold, color, self.iw);
        self.y += h;
        h
    }

    fn gap(&mut self, v: f32) {
        self.y += v * self.scale;
    }

    fn begin_card(&mut self, highlight: bool) -> usize {
        self.gap(16.0);
        let idx = self.ops.len();
        let stroke = if highlight { COL_STROKE_HI } else { COL_STROKE };
        self.ops.push(Op::RRect {
            x: self.col_x,
            y: self.y,
            w: self.content_w,
            h: 0.0,
            r: 18.0 * self.scale,
            fill: COL_CARD,
            stroke: Some((1.0, stroke)),
        });
        self.ix = self.col_x + 18.0 * self.scale;
        self.iw = self.content_w - 36.0 * self.scale;
        self.gap(18.0);
        idx
    }

    fn end_card(&mut self, idx: usize) {
        self.gap(18.0);
        let y0 = match &self.ops[idx] {
            Op::RRect { y, .. } => *y,
            _ => 0.0,
        };
        if let Op::RRect { h, .. } = &mut self.ops[idx] {
            *h = self.y - y0;
        }
    }

    fn card_header(&mut self, title: &str, title_sp: f32, subtitle: Option<&str>, icon: ImgId, icon_dp: f32) {
        let isz = icon_dp * self.scale;
        let text_w = self.iw - isz - 12.0 * self.scale;
        let top = self.y;
        let th = self.put_text(title, self.ix, self.y, title_sp, true, COL_TITLE, text_w);
        self.y += th;
        if let Some(sub) = subtitle {
            self.gap(3.0);
            let sh = self.put_text(sub, self.ix, self.y, 12.0, true, COL_ACCENT, text_w);
            self.y += sh;
        }
        self.ops.push(Op::Image {
            img: icon,
            x: self.ix + self.iw - isz,
            y: top,
            w: isz,
            h: isz,
            r: 14.0 * self.scale,
        });
        if self.y < top + isz {
            self.y = top + isz;
        }
    }

    fn primary(&mut self, label: &str, enabled: bool, action: Action) {
        let h = 54.0 * self.scale;
        let (x, w, y) = (self.ix, self.iw, self.y);
        let fill = if enabled { COL_ACCENT } else { COL_ACCENT_OFF };
        self.ops.push(Op::RRect { x, y, w, h, r: 16.0 * self.scale, fill, stroke: None });
        let size = 17.0 * self.scale;
        let tw = self.tr.measure(label, size, true);
        let lh = self.tr.line_height(size);
        let lines = vec![Line { text: label.to_string(), width: tw }];
        self.ops.push(Op::Text {
            lines,
            x: x + (w - tw) / 2.0,
            y: y + (h - lh) / 2.0,
            size,
            bold: true,
            color: if enabled { COL_ON_ACCENT } else { COL_MUTED },
        });
        if enabled {
            self.hits.push(Hit { action, x0: x, y0: y, x1: x + w, y1: y + h });
        }
        self.y += h;
    }

    fn secondary(&mut self, items: &[(&str, bool, Action)]) {
        self.gap(8.0);
        let gap = 8.0 * self.scale;
        let h = 46.0 * self.scale;
        let size = 14.0 * self.scale;
        let lh = self.tr.line_height(size);
        let mut x = self.ix;
        let mut row_y = self.y;
        for (label, enabled, action) in items {
            let tw = self.tr.measure(label, size, true);
            let w = (tw + 28.0 * self.scale).max(90.0 * self.scale);
            if x > self.ix && x + w > self.ix + self.iw {
                x = self.ix;
                row_y += h + gap;
            }
            self.ops.push(Op::RRect {
                x,
                y: row_y,
                w,
                h,
                r: 14.0 * self.scale,
                fill: COL_CARD,
                stroke: Some((1.0, COL_STROKE)),
            });
            let lines = vec![Line { text: label.to_string(), width: tw }];
            self.ops.push(Op::Text {
                lines,
                x: x + (w - tw) / 2.0,
                y: row_y + (h - lh) / 2.0,
                size,
                bold: true,
                color: if *enabled { COL_SECONDARY } else { COL_SECONDARY_OFF },
            });
            if *enabled {
                self.hits.push(Hit { action: *action, x0: x, y0: row_y, x1: x + w, y1: row_y + h });
            }
            x += w + gap;
        }
        self.y = row_y + h;
    }
}

pub fn build_page(tr: &TextRenderer, st: &State, width: f32, height: f32, scroll: f32) -> Page {
    let scale = (width / 820.0).max(1.0);
    let margin = 22.0 * scale;
    let content_w = (width - 2.0 * margin).min(680.0 * scale).max(100.0);
    let col_x = ((width - content_w) / 2.0).floor();
    let mut b = Builder {
        tr,
        scale,
        col_x,
        content_w,
        ix: col_x,
        iw: content_w,
        y: margin - scroll,
        ops: Vec::new(),
        hits: Vec::new(),
    };

    if let Some(err) = &st.error {
        let idx = b.begin_card(true);
        b.card_header("Notice", 22.0, Some("STARTUP MESSAGE"), ImgId::App, 56.0);
        b.gap(8.0);
        b.text(err, 15.0, false, COL_BODY);
        b.end_card(idx);
    }

    // Hero banner: rounded box, image fitted and centered.
    let bh = 236.0 * scale;
    let (bx, bw, by) = (b.col_x, b.content_w, b.y);
    b.ops.push(Op::RRect { x: bx, y: by, w: bw, h: bh, r: 20.0 * scale, fill: COL_BANNER_BOX, stroke: Some((1.0, COL_STROKE)) });
    let ba = ImgId::Banner.aspect();
    let fw = (bw - 4.0).min((bh - 4.0) * ba);
    let fh = fw / ba;
    b.ops.push(Op::Image {
        img: ImgId::Banner,
        x: bx + (bw - fw) / 2.0,
        y: by + (bh - fh) / 2.0,
        w: fw,
        h: fh,
        r: 18.0 * scale,
    });
    b.y = by + bh + 18.0 * scale;

    // Title row: FR0GZ / ROOTED + app icon.
    let icon = 84.0 * scale;
    let text_w = b.content_w - icon - 14.0 * scale;
    let top = b.y;
    let t1 = b.put_text("FR0GZ", b.col_x, b.y, 40.0, true, COL_ACCENT, text_w);
    b.y += t1;
    let t2 = b.put_text("ROOTED", b.col_x, b.y, 40.0, true, COL_TITLE, text_w);
    b.y += t2;
    b.gap(4.0);
    let t3 = b.put_text(TAGLINE, b.col_x, b.y, 15.0, false, COL_BODY, text_w);
    b.y += t3;
    let left_h = b.y - top;
    b.ops.push(Op::Image { img: ImgId::App, x: b.col_x + b.content_w - icon, y: top, w: icon, h: icon, r: 18.0 * scale });
    b.y = top + left_h.max(icon) + 14.0 * scale;

    // Status chips.
    let (rv, rc) = match st.rooted {
        None => ("\u{2026}".to_string(), COL_MUTED),
        Some(true) => ("ROOTED".to_string(), COL_ACCENT),
        Some(false) => ("NO ROOT".to_string(), COL_ERROR),
    };
    let (mv, mc) = match st.mod_ready {
        None => ("\u{2026}".to_string(), COL_MUTED),
        Some(true) => ("READY".to_string(), COL_ACCENT),
        Some(false) => ("MISSING".to_string(), COL_ERROR),
    };
    let (gv, gc) = match st.gilla_code {
        None => ("NOT FOUND".to_string(), COL_MUTED),
        Some(c) if c == GILLA_BUILD => (c.to_string(), COL_ACCENT),
        Some(c) => (format!("BUILD {c}"), COL_ERROR),
    };
    let gap = 8.0 * scale;
    let cw = (b.content_w - 2.0 * gap) / 3.0;
    let ch = 58.0 * scale;
    let chips = [("ROOT", rv, rc), ("MOD", mv, mc), ("GILLA", gv, gc)];
    for (i, (name, val, col)) in chips.iter().enumerate() {
        let x = b.col_x + i as f32 * (cw + gap);
        let y = b.y;
        b.ops.push(Op::RRect { x, y, w: cw, h: ch, r: 12.0 * scale, fill: COL_CARD, stroke: Some((1.0, COL_STROKE)) });
        let _ = b.put_text(name, x + 10.0 * scale, y + 8.0 * scale, 11.0, true, COL_MUTED, cw - 20.0 * scale);
        let vy = y + 8.0 * scale + b.tr.line_height(11.0 * scale) + 1.0 * scale;
        let _ = b.put_text(val, x + 10.0 * scale, vy, 14.0, true, *col, cw - 20.0 * scale);
    }
    b.y += ch + 16.0 * scale;

    let free = !st.busy;
    let rooted = st.rooted == Some(true);
    let ready = rooted && st.mod_ready == Some(true);

    // ---- 1 · Root check
    let idx = b.begin_card(true);
    b.card_header(
        "1 \u{00b7} Root check",
        22.0,
        Some("ROOT ONCE WITH C.N.E. \u{00b7} THIS APP INSTALLS NOTHING ELSE"),
        ImgId::Step1,
        72.0,
    );
    b.gap(8.0);
    b.text(
        "This app does not install or download other apps. To root: open Quest settings, check that \
         Developer Mode is on, then root once with the C.N.E. root kit (Tiramisu, by ANDROIDD). Come \
         back and tap Check root. Allow root for Fr0gz Rooted in SukiSU/Magisk; if commands fail, set \
         its mount namespace to Global and retry.",
        15.0,
        false,
        COL_BODY,
    );
    b.gap(10.0);
    b.secondary(&[("Open Quest settings", true, Action::OpenSettings)]);
    if !st.settings_status.is_empty() {
        b.gap(8.0);
        b.text(&st.settings_status, 13.0, false, COL_BODY);
    }
    b.gap(10.0);
    let rs = if st.root_status.is_empty() { "Not checked yet." } else { st.root_status.as_str() };
    let rcol = if rooted { COL_ACCENT } else { COL_BODY };
    b.text(rs, 14.0, false, rcol);
    b.gap(12.0);
    b.primary("Check root", free, Action::CheckRoot);
    b.end_card(idx);

    // ---- 2 · Install the menu
    let idx = b.begin_card(false);
    b.card_header("2 \u{00b7} Install the menu", 22.0, Some(&format!("STEP 2 \u{00b7} FRIDA MENU + BYPASS \u{00b7} GILLA {GILLA_BUILD}")), ImgId::Step2, 72.0);
    b.gap(8.0);
    b.text(
        "Installs the mod payload from inside this APK with root: Frida injector, menu, bypass watcher, \
         root-hide files and the native menu library go to /data/adb/gilla and Gilla's data folder. \
         It does not start Gilla.",
        15.0,
        false,
        COL_BODY,
    );
    b.gap(10.0);
    let ms = if st.mod_status.is_empty() { "Not checked yet." } else { st.mod_status.as_str() };
    let mcol = if st.mod_ready == Some(true) { COL_ACCENT } else { COL_BODY };
    b.text(ms, 14.0, false, mcol);
    b.gap(12.0);
    b.primary("Install / update mod", free && rooted, Action::InstallMod);
    b.end_card(idx);

    // ---- 3 · Arm bypass & play
    let idx = b.begin_card(false);
    b.card_header("3 \u{00b7} Arm bypass & play", 22.0, Some("STEP 3 \u{00b7} REAL GILLA \u{00b7} REAL SERVERS"), ImgId::Step3, 72.0);
    b.gap(8.0);
    b.text(
        "Launch Gilla with the bypass watcher on, or arm the watcher and start Gilla yourself. The watcher \
         hides the root and Frida traces and injects the menu when Gilla starts.",
        15.0,
        false,
        COL_BODY,
    );
    b.gap(8.0);
    let (gl, gcol) = match st.gilla_code {
        None => (format!("Real Gilla ({GILLA_PKG}) is not installed. Install it from the Meta store."), COL_ERROR),
        Some(c) if c == GILLA_BUILD => (format!("Real Gilla build {c} detected."), COL_ACCENT),
        Some(c) => (format!("Gilla build {c} is installed. This loader supports build {GILLA_BUILD} only."), COL_ERROR),
    };
    b.text(&gl, 14.0, false, gcol);
    b.gap(6.0);
    b.text(&st.play_status, 14.0, false, COL_BODY);
    b.gap(12.0);
    b.primary("Launch Gilla (bypass on)", free && ready, Action::LaunchGilla);
    b.secondary(&[
        ("Arm bypass", free && ready, Action::ArmBypass),
        ("Stop bypass", free && rooted, Action::StopBypass),
        ("Refresh status", free && rooted, Action::RefreshStatus),
        ("Read log", free && rooted, Action::ReadLog),
    ]);
    b.end_card(idx);

    // ---- Identity tools
    let idx = b.begin_card(false);
    b.card_header("Identity tools", 18.0, None, ImgId::Id, 56.0);
    b.gap(6.0);
    b.text(
        "These only reset local data and local ids. A server ban is enforced by Gilla sign-in and cannot be \
         cleared from the device; it expires on its own.",
        14.0,
        false,
        COL_MUTED,
    );
    b.gap(8.0);
    let ids = if st.identity_status.is_empty() { "No identity action yet." } else { st.identity_status.as_str() };
    b.text(ids, 13.0, false, COL_BODY);
    b.secondary(&[
        ("Identity status", free && ready, Action::IdStatus),
        ("New local ID", free && ready, Action::IdNew),
        ("Clear Gilla cache", free && ready, Action::IdUnban),
        ("Restore stock ID", free && ready, Action::IdReset),
    ]);
    b.end_card(idx);

    // ---- Log
    let idx = b.begin_card(false);
    let lh18 = b.put_text("Log", b.ix, b.y, 18.0, true, COL_TITLE, b.iw);
    b.y += lh18;
    b.gap(8.0);
    let log_text = if st.log_text.chars().count() > 1600 {
        let mut s: String = st.log_text.chars().take(1600).collect();
        s.push_str("\n\u{2026}");
        s
    } else {
        st.log_text.clone()
    };
    b.text(&log_text, 12.0, false, COL_MUTED);
    b.end_card(idx);

    // ---- About
    let idx = b.begin_card(false);
    b.card_header(&format!("Fr0gz Rooted {}", st.version), 18.0, None, ImgId::App, 52.0);
    b.gap(6.0);
    b.text(
        "Made by Fr0gz. Written in Rust. Mod payload: Zako payload files (unchanged). Gilla is by Play Gilla. \
         Modding can get an account or headset banned; a server ban cannot be cleared from the device.",
        13.0,
        false,
        COL_MUTED,
    );
    b.gap(10.0);
    b.secondary(&[("GitHub \u{2014} GreatJack12/Gilla-Mods", free, Action::OpenGithub)]);
    b.end_card(idx);

    // ---- Footer (centered)
    b.gap(16.0);
    let footer = format!("Fr0gz Rooted {} \u{00b7} for Meta Quest (Android 10+) \u{00b7} Rust", st.version);
    let fsize = 12.0 * scale;
    let flines = b.tr.layout(&footer, fsize, false, b.content_w);
    let fw = flines.iter().map(|l| l.width).fold(0.0f32, f32::max);
    let fh = b.tr.line_height(fsize) * flines.len() as f32;
    b.ops.push(Op::Text {
        lines: flines,
        x: b.col_x + (b.content_w - fw) / 2.0,
        y: b.y,
        size: fsize,
        bold: false,
        color: COL_MUTED,
    });
    b.y += fh;
    b.gap(22.0);

    let content_h = (b.y + scroll).max(height);
    Page { ops: b.ops, hits: b.hits, content_h }
}

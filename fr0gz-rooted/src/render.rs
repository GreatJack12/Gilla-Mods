//! Small software renderer: RGBA canvas, rounded rectangles, bitmap blits and text.

use std::collections::HashMap;

use fontdue::{Font, FontSettings};

use crate::pixelfont;

pub type Rgba = [u8; 4];

#[derive(Clone)]
pub struct Bitmap {
    pub w: usize,
    pub h: usize,
    pub data: Vec<u8>,
}

fn lerp(a: f32, b: f32, t: f32) -> f32 {
    a + (b - a) * t
}

impl Bitmap {
    pub fn from_rgba(w: usize, h: usize, data: Vec<u8>) -> Self {
        Self { w, h, data }
    }

    #[inline]
    fn pm(&self, x: usize, y: usize) -> [f32; 4] {
        let i = (y * self.w + x) * 4;
        let a = self.data[i + 3] as f32 / 255.0;
        [self.data[i] as f32 * a, self.data[i + 1] as f32 * a, self.data[i + 2] as f32 * a, a]
    }

    /// Bilinear resample of the source crop (x0, y0, cw, ch in source pixels) to nw x nh.
    pub fn resample(&self, nw: usize, nh: usize, crop: (f32, f32, f32, f32)) -> Bitmap {
        if nw == 0 || nh == 0 || self.w == 0 || self.h == 0 {
            return Bitmap { w: 0, h: 0, data: Vec::new() };
        }
        let (sx0, sy0, cw, ch) = crop;
        let mut out = vec![0u8; nw * nh * 4];
        for y in 0..nh {
            let sy = (sy0 + (y as f32 + 0.5) * ch / nh as f32 - 0.5).clamp(0.0, (self.h - 1) as f32);
            let y0 = sy.floor() as usize;
            let y1 = (y0 + 1).min(self.h - 1);
            let fy = sy - y0 as f32;
            for x in 0..nw {
                let sx = (sx0 + (x as f32 + 0.5) * cw / nw as f32 - 0.5).clamp(0.0, (self.w - 1) as f32);
                let x0 = sx.floor() as usize;
                let x1 = (x0 + 1).min(self.w - 1);
                let fx = sx - x0 as f32;
                let p00 = self.pm(x0, y0);
                let p10 = self.pm(x1, y0);
                let p01 = self.pm(x0, y1);
                let p11 = self.pm(x1, y1);
                let mut c = [0f32; 4];
                for k in 0..4 {
                    c[k] = lerp(lerp(p00[k], p10[k], fx), lerp(p01[k], p11[k], fx), fy);
                }
                let a = c[3];
                if a > 0.001 {
                    let o = (y * nw + x) * 4;
                    out[o] = (c[0] / a).clamp(0.0, 255.0) as u8;
                    out[o + 1] = (c[1] / a).clamp(0.0, 255.0) as u8;
                    out[o + 2] = (c[2] / a).clamp(0.0, 255.0) as u8;
                    out[o + 3] = (a * 255.0).clamp(0.0, 255.0) as u8;
                }
            }
        }
        Bitmap { w: nw, h: nh, data: out }
    }

    pub fn resized(&self, nw: usize, nh: usize) -> Bitmap {
        self.resample(nw, nh, (0.0, 0.0, self.w as f32, self.h as f32))
    }

    /// Resize to cover nw x nh and crop the overflow in the center.
    pub fn covered(&self, nw: usize, nh: usize) -> Bitmap {
        let sa = self.w as f32 / self.h.max(1) as f32;
        let ta = nw as f32 / nh.max(1) as f32;
        let (cw, ch) = if sa > ta {
            (self.h as f32 * ta, self.h as f32)
        } else {
            (self.w as f32, self.w as f32 / ta)
        };
        let crop = ((self.w as f32 - cw) / 2.0, (self.h as f32 - ch) / 2.0, cw, ch);
        self.resample(nw, nh, crop)
    }
}

fn sdf_rrect(px: f32, py: f32, cx: f32, cy: f32, hw: f32, hh: f32, r: f32) -> f32 {
    let r = r.min(hw).min(hh).max(0.0);
    let qx = (px - cx).abs() - (hw - r);
    let qy = (py - cy).abs() - (hh - r);
    let ax = qx.max(0.0);
    let ay = qy.max(0.0);
    (ax * ax + ay * ay).sqrt() + qx.max(qy).min(0.0) - r
}

pub struct Canvas {
    pub w: usize,
    pub h: usize,
    pub px: Vec<u8>,
}

impl Canvas {
    pub fn new(w: usize, h: usize) -> Self {
        Self { w, h, px: vec![0; w * h * 4] }
    }

    pub fn fill(&mut self, c: Rgba) {
        for chunk in self.px.chunks_exact_mut(4) {
            chunk.copy_from_slice(&c);
        }
    }

    #[inline]
    pub fn blend(&mut self, x: i32, y: i32, c: Rgba, cov: f32) {
        if x < 0 || y < 0 || x >= self.w as i32 || y >= self.h as i32 || cov <= 0.0 {
            return;
        }
        let a = (c[3] as f32 / 255.0) * cov.min(1.0);
        if a <= 0.0 {
            return;
        }
        let i = ((y as usize) * self.w + x as usize) * 4;
        let d = &mut self.px[i..i + 4];
        let inv = 1.0 - a;
        d[0] = (c[0] as f32 * a + d[0] as f32 * inv) as u8;
        d[1] = (c[1] as f32 * a + d[1] as f32 * inv) as u8;
        d[2] = (c[2] as f32 * a + d[2] as f32 * inv) as u8;
        d[3] = 255;
    }

    fn rrect_fill(&mut self, x: f32, y: f32, w: f32, h: f32, r: f32, c: Rgba) {
        if w <= 0.0 || h <= 0.0 {
            return;
        }
        let x0 = (x.floor() as i32).max(0);
        let y0 = (y.floor() as i32).max(0);
        let x1 = ((x + w).ceil() as i32).min(self.w as i32);
        let y1 = ((y + h).ceil() as i32).min(self.h as i32);
        let cx = x + w / 2.0;
        let cy = y + h / 2.0;
        let hw = w / 2.0;
        let hh = h / 2.0;
        for py in y0..y1 {
            for px in x0..x1 {
                let d = sdf_rrect(px as f32 + 0.5, py as f32 + 0.5, cx, cy, hw, hh, r);
                let cov = (0.5 - d).clamp(0.0, 1.0);
                if cov > 0.0 {
                    self.blend(px, py, c, cov);
                }
            }
        }
    }

    pub fn rrect(&mut self, x: f32, y: f32, w: f32, h: f32, r: f32, fill: Rgba, stroke: Option<(f32, Rgba)>) {
        if let Some((sw, sc)) = stroke {
            self.rrect_fill(x, y, w, h, r, sc);
            let sw = sw.max(0.5);
            self.rrect_fill(x + sw, y + sw, w - 2.0 * sw, h - 2.0 * sw, (r - sw).max(0.0), fill);
        } else {
            self.rrect_fill(x, y, w, h, r, fill);
        }
    }

    /// Draw a pre-scaled bitmap at (dx,dy) with a rounded clip.
    pub fn blit(&mut self, bmp: &Bitmap, dx: f32, dy: f32, dw: f32, dh: f32, radius: f32) {
        if bmp.w == 0 || bmp.h == 0 || dw <= 0.0 || dh <= 0.0 {
            return;
        }
        let x0 = (dx.floor() as i32).max(0);
        let y0 = (dy.floor() as i32).max(0);
        let x1 = ((dx + dw).ceil() as i32).min(self.w as i32);
        let y1 = ((dy + dh).ceil() as i32).min(self.h as i32);
        let cx = dx + dw / 2.0;
        let cy = dy + dh / 2.0;
        let hw = dw / 2.0;
        let hh = dh / 2.0;
        for py in y0..y1 {
            let v = ((((py as f32 + 0.5 - dy) / dh) * bmp.h as f32) as isize).clamp(0, bmp.h as isize - 1) as usize;
            for px in x0..x1 {
                let cov = if radius > 0.0 {
                    let d = sdf_rrect(px as f32 + 0.5, py as f32 + 0.5, cx, cy, hw, hh, radius);
                    (0.5 - d).clamp(0.0, 1.0)
                } else {
                    1.0
                };
                if cov <= 0.0 {
                    continue;
                }
                let u = ((((px as f32 + 0.5 - dx) / dw) * bmp.w as f32) as isize).clamp(0, bmp.w as isize - 1) as usize;
                let si = (v * bmp.w + u) * 4;
                let a = bmp.data[si + 3] as f32 / 255.0 * cov;
                if a <= 0.0 {
                    continue;
                }
                let c = [bmp.data[si], bmp.data[si + 1], bmp.data[si + 2], 255];
                self.blend(px, py, c, a);
            }
        }
    }

    /// Copy a bitmap 1:1 at the top-left corner (background layer).
    pub fn blit_full(&mut self, bmp: &Bitmap) {
        let n = self.w.min(bmp.w);
        for y in 0..self.h.min(bmp.h) {
            let si = y * bmp.w * 4;
            let di = y * self.w * 4;
            self.px[di..di + n * 4].copy_from_slice(&bmp.data[si..si + n * 4]);
        }
    }

    pub fn text(&mut self, tr: &mut TextRenderer, lines: &[Line], x: f32, y: f32, size: f32, bold: bool, color: Rgba) {
        let px = size.round().max(1.0) as u32;
        let px_size = px as f32;
        let ascent = tr.ascent(size, bold);
        let lh = tr.line_height(size);
        for (i, line) in lines.iter().enumerate() {
            let base = y + i as f32 * lh + ascent;
            let mut pen = x;
            for ch in line.text.chars() {
                if ch == ' ' {
                    pen += tr.advance(ch, px_size, bold);
                    continue;
                }
                let g = tr.glyph(ch, px_size, bold);
                let (m, bmp) = (&g.0, &g.1);
                if m.width > 0 && m.height > 0 {
                    let gx = (pen + m.xmin as f32).round() as i32;
                    let gy = (base - (m.ymin as f32 + m.height as f32)).round() as i32;
                    for row in 0..m.height {
                        for col in 0..m.width {
                            let cov = bmp[row * m.width + col] as f32 / 255.0;
                            if cov > 0.0 {
                                self.blend(gx + col as i32, gy + row as i32, color, cov);
                            }
                        }
                    }
                }
                pen += m.advance_width;
            }
        }
    }
}

#[derive(Clone)]
pub struct Line {
    pub text: String,
    pub width: f32,
}

static EMPTY_ROWS: [u16; pixelfont::ROWS] = [0; pixelfont::ROWS];

fn px_scale(px: u32) -> usize {
    ((px as f32 / pixelfont::REF_PX as f32).round() as usize).max(1)
}

/// Map a few common non-ASCII text symbols to ASCII for the built-in bitmap font.
fn pixel_char(ch: char) -> char {
    match ch {
        '\u{2014}' | '\u{2013}' | '\u{2212}' => '-',
        '\u{00b7}' | '\u{2022}' | '\u{2026}' => '.',
        '\u{2018}' | '\u{2019}' => '\'',
        '\u{201c}' | '\u{201d}' => '"',
        c if (32..127).contains(&(c as u32)) => c,
        _ => '?',
    }
}

fn pixel_glyph(ch: char, px: f32) -> (fontdue::Metrics, Vec<u8>) {
    let pxi = px.round().max(1.0) as u32;
    let s = px_scale(pxi);
    let ch = pixel_char(ch);
    let (adv, w, rows) = match pixelfont::glyph(ch) {
        Some(g) => (g.adv as usize, g.w as usize, g.rows),
        None => (4, 0, EMPTY_ROWS),
    };
    let mut m = fontdue::Metrics::default();
    m.advance_width = (adv * s) as f32;
    m.advance_height = (pixelfont::LINE * s) as f32;
    if w == 0 {
        return (m, Vec::new());
    }
    let gw = w * s;
    let gh = pixelfont::ROWS * s;
    let mut out = vec![0u8; gw * gh];
    for r in 0..pixelfont::ROWS {
        let bits = rows[r];
        for c in 0..w {
            if (bits >> c) & 1 != 0 {
                for dy in 0..s {
                    for dx in 0..s {
                        out[(r * s + dy) * gw + c * s + dx] = 255;
                    }
                }
            }
        }
    }
    m.xmin = 0;
    m.ymin = 0;
    m.width = gw;
    m.height = gh;
    (m, out)
}

pub struct TextRenderer {
    regular: Option<Font>,
    bold: Option<Font>,
    glyphs: HashMap<(u8, char, u32), (fontdue::Metrics, Vec<u8>)>,
}

impl TextRenderer {
    pub fn new(regular: &[u8], bold: &[u8]) -> Result<Self, String> {
        let r = Font::from_bytes(regular, FontSettings::default()).map_err(|e| format!("regular font: {e}"))?;
        let b = Font::from_bytes(bold, FontSettings::default()).map_err(|e| format!("bold font: {e}"))?;
        Ok(Self { regular: Some(r), bold: Some(b), glyphs: HashMap::new() })
    }

    /// Built-in bitmap font. Works without any asset files.
    pub fn pixel() -> Self {
        Self { regular: None, bold: None, glyphs: HashMap::new() }
    }

    fn font(&self, bold: bool) -> Option<&Font> {
        if bold {
            self.bold.as_ref().or(self.regular.as_ref())
        } else {
            self.regular.as_ref()
        }
    }

    fn advance(&self, ch: char, px: f32, bold: bool) -> f32 {
        match self.font(bold) {
            Some(f) => f.metrics(ch, px).advance_width,
            None => {
                let pxi = px.round().max(1.0) as u32;
                let s = px_scale(pxi) as f32;
                let adv = pixelfont::glyph(pixel_char(ch)).map(|g| g.adv as f32).unwrap_or(4.0);
                adv * s
            }
        }
    }

    fn glyph(&mut self, ch: char, px: f32, bold: bool) -> &(fontdue::Metrics, Vec<u8>) {
        let key = (bold as u8, ch, px.round() as u32);
        if !self.glyphs.contains_key(&key) {
            let g = match self.font(bold) {
                Some(f) => f.rasterize(ch, px),
                None => pixel_glyph(ch, px),
            };
            self.glyphs.insert(key, g);
        }
        self.glyphs.get(&key).unwrap()
    }

    pub fn measure(&self, s: &str, size: f32, bold: bool) -> f32 {
        let px = size.round().max(1.0);
        s.chars().map(|c| self.advance(c, px, bold)).sum()
    }

    pub fn line_height(&self, size: f32) -> f32 {
        let px = size.round().max(1.0);
        match self.font(false) {
            Some(f) => f.horizontal_line_metrics(px).map(|m| m.new_line_size).unwrap_or(px * 1.22).max(px),
            None => (pixelfont::LINE as f32) * px_scale(px as u32) as f32,
        }
    }

    /// Distance from the top of a text line to the baseline.
    pub fn ascent(&self, size: f32, bold: bool) -> f32 {
        let px = size.round().max(1.0);
        match self.font(bold) {
            Some(f) => f.horizontal_line_metrics(px).map(|m| m.ascent).unwrap_or(px * 0.8),
            None => (pixelfont::ROWS as f32) * px_scale(px as u32) as f32,
        }
    }

    /// Word-wrap text (honors '\n'); long words are split on character boundaries.
    pub fn layout(&self, text: &str, size: f32, bold: bool, max_w: f32) -> Vec<Line> {
        let max_w = max_w.max(1.0);
        let space_w = self.measure(" ", size, bold);
        let mut out: Vec<Line> = Vec::new();
        for para in text.split('\n') {
            let mut line = String::new();
            let mut line_w = 0f32;
            for word in para.split(' ') {
                let w = self.measure(word, size, bold);
                if !line.is_empty() && line_w + space_w + w > max_w {
                    out.push(Line { text: std::mem::take(&mut line), width: line_w });
                    line_w = 0.0;
                }
                if line.is_empty() {
                    let mut chunk = String::new();
                    let mut chunk_w = 0f32;
                    for ch in word.chars() {
                        let cw = self.measure(&ch.to_string(), size, bold);
                        if !chunk.is_empty() && chunk_w + cw > max_w {
                            out.push(Line { text: std::mem::take(&mut chunk), width: chunk_w });
                            chunk_w = 0.0;
                        }
                        chunk.push(ch);
                        chunk_w += cw;
                    }
                    line = chunk;
                    line_w = chunk_w;
                } else {
                    line.push(' ');
                    line_w += space_w;
                    line.push_str(word);
                    line_w += w;
                }
            }
            out.push(Line { text: line, width: line_w });
        }
        if out.is_empty() {
            out.push(Line { text: String::new(), width: 0.0 });
        }
        out
    }
}

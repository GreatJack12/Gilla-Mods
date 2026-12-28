//! Fr0gz Rooted 2.0.0: one Rust app for Meta Quest.
//! Own UI (software rendered), no other APKs: the mod payload is inside this APK.

mod pixelfont;
mod render;
mod ui;

use std::collections::HashMap;
use std::ffi::CString;
use std::fs;
use std::io::Read;
use std::path::PathBuf;
use std::process::{Command, Stdio};
use std::sync::mpsc::{self, Receiver, Sender};
use std::sync::Arc;
use std::thread;
use std::time::{Duration, Instant};

use android_activity::input::{InputEvent, MotionAction, MotionEvent};
use android_activity::ndk::asset::AssetManager;
use android_activity::ndk::hardware_buffer_format::HardwareBufferFormat;
use android_activity::ndk::native_window::NativeWindow;
use android_activity::{AndroidApp, InputStatus, MainEvent, PollEvent};

use aes_gcm::aead::Aead;
use aes_gcm::{Aes256Gcm, KeyInit, Nonce};
use jni::objects::{JObject, JString, JValue};
use jni::sys::jobject;
use jni::JavaVM;

use render::{Bitmap, Canvas, TextRenderer};
use ui::{Action, Hit, ImgId, Op, State};

const VERSION: &str = "2.0.1";
const PAYLOAD_VERSION: &str = "1.0.7";
const PAYLOAD_KEY_HEX: &str = "81c0e496727e54c0d5c7dacec548d0a430d00b57dbe7660425e4ff28e66d3de8";
const DIR: &str = "/data/adb/gilla";
const GITHUB_URL: &str = "https://github.com/GreatJack12/Gilla-Mods";
const PKG: &str = "com.fr0gz.rooted";
const ROOT_NEEDED: &str = "Root access is required. Allow Fr0gz Rooted in SukiSU/Magisk; \
if it is already allowed, set its mount namespace to Global and retry.";

// ------------------------------------------------------------------ root shell

struct CmdResult {
    ran: bool,
    exit: i32,
    output: String,
}

fn run_root(cmd: &str, timeout_secs: u64) -> CmdResult {
    const SU_PATHS: [&str; 8] = [
        "/data/adb/ksu/bin/su",
        "/data/adb/magisk/su",
        "/data/adb/ap/bin/su",
        "/data/adb/su/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/debug_ramdisk/su",
    ];
    for path in SU_PATHS {
        let p = std::path::Path::new(path);
        if p.exists() {
            if let Some(r) = exec_su(path, cmd, timeout_secs) {
                return r;
            }
        }
    }
    if let Some(r) = exec_su("su", cmd, timeout_secs) {
        return r;
    }
    CmdResult { ran: false, exit: -1, output: "Root binary (su) not found".to_string() }
}

fn exec_su(su: &str, cmd: &str, timeout_secs: u64) -> Option<CmdResult> {
    let mut child = Command::new(su)
        .arg("-c")
        .arg(cmd)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .ok()?;
    let stdout = child.stdout.take()?;
    let stderr = child.stderr.take()?;
    let t_out = thread::spawn(move || read_all(stdout));
    let t_err = thread::spawn(move || read_all(stderr));
    let start = Instant::now();
    let mut exit = -1;
    loop {
        match child.try_wait() {
            Ok(Some(status)) => {
                exit = status.code().unwrap_or(-1);
                break;
            }
            Ok(None) => {
                if start.elapsed() >= Duration::from_secs(timeout_secs) {
                    let _ = child.kill();
                    let _ = child.wait();
                    return Some(CmdResult {
                        ran: true,
                        exit: -1,
                        output: "Timed out waiting for root command (approve the root prompt if it asks).".to_string(),
                    });
                }
                thread::sleep(Duration::from_millis(40));
            }
            Err(_) => break,
        }
    }
    let o1 = t_out.join().unwrap_or_default();
    let o2 = t_err.join().unwrap_or_default();
    let mut text = String::from_utf8_lossy(&o1).to_string();
    if !o2.is_empty() {
        if !text.is_empty() {
            text.push('\n');
        }
        text.push_str(&String::from_utf8_lossy(&o2));
    }
    Some(CmdResult { ran: true, exit, output: text.trim().to_string() })
}

fn read_all(mut r: impl Read) -> Vec<u8> {
    let mut buf = Vec::new();
    let _ = r.read_to_end(&mut buf);
    buf
}

fn check_cmd() -> String {
    format!(
        "V={v}; if [ \"$(cat {d}/payload.version 2>/dev/null)\" = \"$V\" ] && [ -x {d}/frida-inject ] \
         && [ -f {d}/menu.js ] && [ -f {d}/appsafety.js ] && [ -f {d}/root_hide.js ] \
         && [ -x {d}/watch.sh ] && [ -x {d}/zako_bypass.sh ] && [ -f {d}/zako_bypass_spoofer.js ] \
         && ls /data/user/0/{g}/files/gilla-menu/libgillamenu-*.so >/dev/null 2>&1; \
         then echo READY; else echo MISSING; fi",
        v = PAYLOAD_VERSION,
        d = DIR,
        g = ui::GILLA_PKG
    )
}

fn check_mod_now() -> (bool, String) {
    let r = run_root(&check_cmd(), 40);
    let ready = r.ran && r.output.contains("READY");
    let text = if ready {
        format!("Mod installed and ready ({}).", PAYLOAD_VERSION)
    } else if !r.ran {
        "Root access is required.".to_string()
    } else if r.output.contains("Timed out") {
        "Root prompt was not answered.".to_string()
    } else {
        "Not installed yet. Tap Install / update mod.".to_string()
    };
    (ready, text)
}

fn sq(s: &str) -> String {
    s.replace('\'', "'\\''")
}

fn clip(s: &str, max: usize) -> String {
    let t = s.trim();
    if t.chars().count() <= max {
        t.to_string()
    } else {
        let mut out: String = t.chars().take(max).collect();
        out.push_str("\n\u{2026}");
        out
    }
}

fn last_lines(s: &str, count: usize) -> String {
    let lines: Vec<&str> = s.trim().split('\n').map(|l| l.trim_end_matches('\r')).collect();
    let start = lines.len().saturating_sub(count);
    lines[start..].join("\n").trim().to_string()
}

// ------------------------------------------------------------------ payload

fn hex_key() -> [u8; 32] {
    let mut out = [0u8; 32];
    for i in 0..32 {
        out[i] = u8::from_str_radix(&PAYLOAD_KEY_HEX[i * 2..i * 2 + 2], 16).unwrap_or(0);
    }
    out
}

fn payload_prepare(payload: &[u8], files_dir: &str) -> Result<PathBuf, String> {
    if payload.len() < 29 {
        return Err("bad payload".to_string());
    }
    let cipher = Aes256Gcm::new_from_slice(&hex_key()).map_err(|e| e.to_string())?;
    let nonce = Nonce::from_slice(&payload[..12]);
    let zip_bytes = cipher.decrypt(nonce, &payload[12..]).map_err(|_| "could not decrypt payload".to_string())?;
    let stage = PathBuf::from(files_dir).join("payload");
    let _ = fs::remove_dir_all(&stage);
    fs::create_dir_all(&stage).map_err(|e| format!("could not create staging folder: {e}"))?;
    let mut archive = zip::ZipArchive::new(std::io::Cursor::new(zip_bytes)).map_err(|e| format!("bad payload zip: {e}"))?;
    for i in 0..archive.len() {
        let mut f = archive.by_index(i).map_err(|e| e.to_string())?;
        if f.is_dir() {
            continue;
        }
        let name = f.name().to_string();
        if name.starts_with('/') || name.contains("..") {
            return Err(format!("unsafe payload path: {name}"));
        }
        let target = stage.join(&name);
        if let Some(parent) = target.parent() {
            fs::create_dir_all(parent).map_err(|e| e.to_string())?;
        }
        let mut out = fs::File::create(&target).map_err(|e| e.to_string())?;
        std::io::copy(&mut f, &mut out).map_err(|e| e.to_string())?;
    }
    Ok(stage)
}

fn install_mod_job(files_dir: &str, payload: &[u8]) -> Done {
    let stage = match payload_prepare(payload, files_dir) {
        Ok(p) => p,
        Err(e) => return Done::Install { ready: false, status: format!("Payload setup failed: {e}") },
    };
    let stage_s = stage.to_string_lossy().to_string();
    let cmd = format!("sh '{}' '{}' '{}'", sq(&format!("{stage_s}/deploy.sh")), sq(&stage_s), PAYLOAD_VERSION);
    let r = run_root(&cmd, 240);
    if !r.ran {
        return Done::Install { ready: false, status: "Root access is required.".to_string() };
    }
    if !r.output.contains(&format!("payload={} installed", PAYLOAD_VERSION)) {
        let why = last_lines(&r.output, 5);
        let msg = if why.is_empty() { format!("Payload install failed: exit {}", r.exit) } else { format!("Payload install failed: {why}") };
        return Done::Install { ready: false, status: msg };
    }
    let (ready, mut text) = check_mod_now();
    if !ready {
        text = "Payload files are incomplete after install. Tap Install / update mod again.".to_string();
    }
    Done::Install { ready, status: text }
}

// ------------------------------------------------------------------ worker

enum Job {
    ProbeRoot { check_mod: bool },
    InstallMod,
    WatchAuto,
    WatchStart,
    WatchStop,
    WatchStatus,
    ReadLog,
    Identity(&'static str),
}

enum Done {
    Root { yes: bool, status: String, mod_status: Option<(bool, String)> },
    Install { ready: bool, status: String },
    Play { status: String, log: Option<String> },
    Identity { status: String, log: Option<String> },
    Log { text: String },
}

fn spawn_worker(files_dir: String, payload: Arc<Vec<u8>>) -> (Sender<Job>, Receiver<Done>) {
    let (tx, rx_job) = mpsc::channel::<Job>();
    let (tx_done, rx_done) = mpsc::channel::<Done>();
    thread::spawn(move || {
        while let Ok(job) = rx_job.recv() {
            let done = handle_job(job, &files_dir, &payload);
            if tx_done.send(done).is_err() {
                break;
            }
        }
    });
    (tx, rx_done)
}

fn handle_job(job: Job, files_dir: &str, payload: &[u8]) -> Done {
    match job {
        Job::ProbeRoot { check_mod } => {
            let r = run_root("id", 40);
            let yes = r.ran && r.output.contains("uid=0");
            let status = if yes {
                "Root access granted.".to_string()
            } else if !r.ran {
                "No root found. Root the headset with the C.N.E. root kit first, then tap Check root.".to_string()
            } else if r.output.contains("Timed out") {
                "Root prompt was not answered. Allow Fr0gz Rooted in SukiSU/Magisk (mount namespace Global), then tap Check root.".to_string()
            } else {
                "Not rooted yet.".to_string()
            };
            let mod_status = if yes && check_mod { Some(check_mod_now()) } else { None };
            Done::Root { yes, status, mod_status }
        }
        Job::InstallMod => install_mod_job(files_dir, payload),
        Job::WatchAuto => {
            let r = run_root("sh /data/adb/gilla/watch.sh auto", 60);
            let status = if !r.ran {
                ROOT_NEEDED.to_string()
            } else if r.output.contains("launching gilla") {
                "Bypass active. Gilla is starting, wait for the lobby.".to_string()
            } else if r.output.contains("unsupported gilla build") {
                format!("This loader supports Gilla build {} only.", ui::GILLA_BUILD)
            } else {
                format!("Launch failed: {}", last_lines(&r.output, 4))
            };
            Done::Play { status, log: Some(r.output) }
        }
        Job::WatchStart => {
            let r = run_root("sh /data/adb/gilla/watch.sh start", 60);
            let status = if !r.ran {
                ROOT_NEEDED.to_string()
            } else if r.output.contains("watcher started") || r.output.contains("watcher already running") {
                "Bypass armed. Open Gilla when you are ready.".to_string()
            } else {
                format!("Bypass watcher did not start: {}", last_lines(&r.output, 4))
            };
            Done::Play { status, log: Some(r.output) }
        }
        Job::WatchStop => {
            let r = run_root("sh /data/adb/gilla/watch.sh stop", 40);
            let status = if !r.ran {
                ROOT_NEEDED.to_string()
            } else if r.output.contains("watcher stopped") {
                "Bypass stopped. Tap Launch Gilla or Arm bypass.".to_string()
            } else {
                format!("Stop failed: {}", last_lines(&r.output, 4))
            };
            Done::Play { status, log: Some(r.output) }
        }
        Job::WatchStatus => {
            let r = run_root("sh /data/adb/gilla/watch.sh status", 40);
            let status = if !r.ran { ROOT_NEEDED.to_string() } else { last_lines(&r.output, 8) };
            Done::Play { status, log: None }
        }
        Job::ReadLog => {
            let r = run_root("tail -n 40 /data/adb/gilla/watch.log 2>/dev/null", 40);
            let mut text = if r.ran { r.output.clone() } else { String::new() };
            if text.is_empty() {
                text = "(watch.log is empty)".to_string();
            }
            Done::Log { text }
        }
        Job::Identity(arg) => {
            let r = run_root(&format!("sh /data/adb/gilla/zako_bypass.sh {arg}"), 60);
            let ok = match arg {
                "new" => "Local client ID set.",
                "unban" => "Local Gilla data cleared.",
                "reset" => "Stock identity restored.",
                _ => "",
            };
            let status = if !r.ran {
                ROOT_NEEDED.to_string()
            } else if arg == "status" {
                last_lines(&r.output, 8)
            } else if r.exit == 0 {
                ok.to_string()
            } else {
                format!("Failed: {}", last_lines(&r.output, 3))
            };
            Done::Identity { status, log: Some(r.output) }
        }
    }
}

// ------------------------------------------------------------------ JNI bridge

struct Bridge {
    vm: JavaVM,
    activity: jobject,
}

impl Bridge {
    fn new(app: &AndroidApp) -> Result<Self, String> {
        let vm = unsafe { JavaVM::from_raw(app.vm_as_ptr() as *mut jni::sys::JavaVM) }.map_err(|e| e.to_string())?;
        let _ = vm.attach_current_thread_permanently().map_err(|e| e.to_string())?;
        let activity = app.activity_as_ptr() as jobject;
        Ok(Self { vm, activity })
    }

    fn env(&self) -> Result<jni::JNIEnv<'_>, String> {
        self.vm.get_env().map_err(|e| e.to_string())
    }

    fn files_dir(&self) -> Result<String, String> {
        let mut env = self.env()?;
        let act = unsafe { JObject::from_raw(self.activity) };
        let res = (|| -> Result<String, jni::errors::Error> {
            let f = env.call_method(&act, "getFilesDir", "()Ljava/io/File;", &[])?.l()?;
            let p = env.call_method(&f, "getAbsolutePath", "()Ljava/lang/String;", &[])?.l()?;
            let js = JString::from(p);
            let s: String = env.get_string(&js)?.into();
            Ok(s)
        })();
        match res {
            Ok(s) => Ok(s),
            Err(e) => {
                let _ = env.exception_clear();
                Err(e.to_string())
            }
        }
    }

    fn gilla_code(&self) -> Option<i64> {
        let mut env = self.env().ok()?;
        let act = unsafe { JObject::from_raw(self.activity) };
        let res = (|| -> Result<i64, jni::errors::Error> {
            let pm = env.call_method(&act, "getPackageManager", "()Landroid/content/pm/PackageManager;", &[])?.l()?;
            let pkg = env.new_string(ui::GILLA_PKG)?;
            let info = env
                .call_method(&pm, "getPackageInfo", "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;", &[JValue::Object(&pkg), JValue::Int(0)])?
                .l()?;
            let code = env.get_field(&info, "longVersionCode", "J")?.j()?;
            Ok(code)
        })();
        match res {
            Ok(c) => Some(c),
            Err(_) => {
                let _ = env.exception_clear();
                None
            }
        }
    }

    fn open_url(&self, url: &str) -> Result<(), String> {
        let mut env = self.env()?;
        let act = unsafe { JObject::from_raw(self.activity) };
        let res = (|| -> Result<(), jni::errors::Error> {
            let uri_cls = env.find_class("android/net/Uri")?;
            let intent_cls = env.find_class("android/content/Intent")?;
            let action = env.new_string("android.intent.action.VIEW")?;
            let url_s = env.new_string(url)?;
            let uri = env
                .call_static_method(uri_cls, "parse", "(Ljava/lang/String;)Landroid/net/Uri;", &[JValue::Object(&url_s)])?
                .l()?;
            let intent = env.new_object(intent_cls, "(Ljava/lang/String;Landroid/net/Uri;)V", &[JValue::Object(&action), JValue::Object(&uri)])?;
            env.call_method(&act, "startActivity", "(Landroid/content/Intent;)V", &[JValue::Object(&intent)])?;
            Ok(())
        })();
        match res {
            Ok(()) => Ok(()),
            Err(e) => {
                let _ = env.exception_clear();
                Err(e.to_string())
            }
        }
    }

    /// Open the Quest system settings, the same way the GoToSettings app by arpruss does:
    /// launch intent for com.android.settings, or the app details screen as a fallback.
    fn open_settings(&self) -> Result<(), String> {
        const FLAGS: i32 = 0x1000_4000; // FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK
        let mut env = self.env()?;
        let act = unsafe { JObject::from_raw(self.activity) };
        let res = (|| -> Result<(), jni::errors::Error> {
            let pkg = env.new_string("com.android.settings")?;
            let pm = env.call_method(&act, "getPackageManager", "()Landroid/content/pm/PackageManager;", &[])?.l()?;
            let launch = env
                .call_method(
                    &pm,
                    "getLaunchIntentForPackage",
                    "(Ljava/lang/String;)Landroid/content/Intent;",
                    &[JValue::Object(&pkg)],
                )
                .and_then(|v| v.l());
            let launched = match launch {
                Ok(intent) if !intent.is_null() => {
                    env.call_method(&intent, "setFlags", "(I)Landroid/content/Intent;", &[JValue::Int(FLAGS)])?;
                    env.call_method(&act, "startActivity", "(Landroid/content/Intent;)V", &[JValue::Object(&intent)])?;
                    true
                }
                _ => {
                    let _ = env.exception_clear();
                    false
                }
            };
            if !launched {
                let uri_s = env.new_string("package:com.android.settings")?;
                let uri = env
                    .call_static_method("android/net/Uri", "parse", "(Ljava/lang/String;)Landroid/net/Uri;", &[JValue::Object(&uri_s)])?
                    .l()?;
                let action = env.new_string("android.settings.APPLICATION_DETAILS_SETTINGS")?;
                let intent = env.new_object(
                    "android/content/Intent",
                    "(Ljava/lang/String;Landroid/net/Uri;)V",
                    &[JValue::Object(&action), JValue::Object(&uri)],
                )?;
                env.call_method(&intent, "setPackage", "(Ljava/lang/String;)Landroid/content/Intent;", &[JValue::Object(&pkg)])?;
                env.call_method(&intent, "setFlags", "(I)Landroid/content/Intent;", &[JValue::Int(FLAGS)])?;
                env.call_method(&act, "startActivity", "(Landroid/content/Intent;)V", &[JValue::Object(&intent)])?;
            }
            Ok(())
        })();
        match res {
            Ok(()) => Ok(()),
            Err(e) => {
                let _ = env.exception_clear();
                Err(e.to_string())
            }
        }
    }
}

// ------------------------------------------------------------------ assets

fn read_asset(am: &AssetManager, name: &str) -> Option<Vec<u8>> {
    let c = CString::new(name).ok()?;
    let mut asset = am.open(&c)?;
    let mut buf = Vec::with_capacity(asset.length());
    asset.read_to_end(&mut buf).ok()?;
    if buf.is_empty() {
        None
    } else {
        Some(buf)
    }
}

// ------------------------------------------------------------------ app state

struct App {
    state: State,
    tr: TextRenderer,
    images: HashMap<&'static str, Bitmap>,
    scaled: HashMap<(ImgId, u32, u32), Bitmap>,
    bg: Option<(usize, usize, Bitmap)>,
    canvas: Canvas,
    bridge: Option<Bridge>,
    tx: Sender<Job>,
    rx: Receiver<Done>,
    scroll: f32,
    max_scroll: f32,
    hits: Vec<Hit>,
    touch_down: bool,
    touch_moved: bool,
    touch_scrolling: bool,
    touch_x0: f32,
    touch_y0: f32,
    scroll0: f32,
    pressed: Option<Action>,
    dirty: bool,
    quit: bool,
}

impl App {
    fn new(app: &AndroidApp, am: &AssetManager) -> App {
        let mut errors: Vec<String> = Vec::new();
        let mut images: HashMap<&'static str, Bitmap> = HashMap::new();
        for id in ImgId::ALL {
            match read_asset(am, id.asset()) {
                Some(bytes) => match image::load_from_memory(&bytes) {
                    Ok(img) => {
                        let rgba = img.to_rgba8();
                        let (w, h) = (rgba.width() as usize, rgba.height() as usize);
                        images.insert(id.asset(), Bitmap::from_rgba(w, h, rgba.into_raw()));
                    }
                    Err(e) => errors.push(format!("{}: {e}", id.asset())),
                },
                None => errors.push(format!("missing asset {}", id.asset())),
            }
        }
        let regular_font = read_asset(am, "fonts/DejaVuSans.ttf");
        let bold_font = read_asset(am, "fonts/DejaVuSans-Bold.ttf");
        let tr = match (regular_font, bold_font) {
            (Some(r), Some(b)) => match TextRenderer::new(&r, &b) {
                Ok(t) => t,
                Err(e) => {
                    errors.push(format!("Font parse problem ({e}). Using the built-in bitmap font."));
                    TextRenderer::pixel()
                }
            },
            _ => {
                errors.push("Font files missing from the APK. Using the built-in bitmap font.".to_string());
                TextRenderer::pixel()
            }
        };
        let bridge = match Bridge::new(app) {
            Ok(b) => Some(b),
            Err(e) => {
                errors.push(format!("Android bridge: {e}"));
                None
            }
        };
        let files_dir = bridge.as_ref().and_then(|b| b.files_dir().ok()).unwrap_or_else(|| format!("/data/user/0/{PKG}/files"));
        let payload = match read_asset(am, "payload.dat") {
            Some(b) => Arc::new(b),
            None => {
                errors.push("payload.dat is missing from the APK".to_string());
                Arc::new(Vec::new())
            }
        };
        let (tx, rx) = spawn_worker(files_dir, payload);
        let state = State {
            rooted: None,
            mod_ready: None,
            gilla_code: None,
            busy: true,
            root_status: "Checking root\u{2026}".to_string(),
            mod_status: String::new(),
            play_status: "Nothing done yet.".to_string(),
            identity_status: String::new(),
            settings_status: String::new(),
            log_text: "(log is empty)".to_string(),
            error: if errors.is_empty() { None } else { Some(errors.join("\n")) },
            version: VERSION,
        };
        let mut a = App {
            state,
            tr,
            images,
            scaled: HashMap::new(),
            bg: None,
            canvas: Canvas::new(1, 1),
            bridge,
            tx,
            rx,
            scroll: 0.0,
            max_scroll: 0.0,
            hits: Vec::new(),
            touch_down: false,
            touch_moved: false,
            touch_scrolling: false,
            touch_x0: 0.0,
            touch_y0: 0.0,
            scroll0: 0.0,
            pressed: None,
            dirty: true,
            quit: false,
        };
        a.refresh_gilla();
        a.state.busy = true;
        let _ = a.tx.send(Job::ProbeRoot { check_mod: true });
        a
    }

    fn refresh_gilla(&mut self) {
        if let Some(b) = &self.bridge {
            self.state.gilla_code = b.gilla_code();
        }
    }

    fn ready_for_play(&self) -> bool {
        self.state.rooted == Some(true) && self.state.mod_ready == Some(true)
    }

    fn do_action(&mut self, a: Action) {
        self.refresh_gilla();
        match a {
            Action::CheckRoot => {
                if self.state.busy {
                    return;
                }
                self.state.busy = true;
                self.state.rooted = None;
                self.state.root_status = "Checking root\u{2026}".to_string();
                let _ = self.tx.send(Job::ProbeRoot { check_mod: true });
            }
            Action::InstallMod => {
                if self.state.busy {
                    return;
                }
                if self.state.rooted != Some(true) {
                    self.state.mod_status = "Root first (Step 1).".to_string();
                    return;
                }
                self.state.busy = true;
                self.state.mod_status = "Extracting payload\u{2026}".to_string();
                let _ = self.tx.send(Job::InstallMod);
            }
            Action::LaunchGilla => {
                if self.state.busy || !self.ready_for_play() {
                    return;
                }
                self.state.busy = true;
                self.state.play_status = "Arming bypass and starting Gilla\u{2026}".to_string();
                let _ = self.tx.send(Job::WatchAuto);
            }
            Action::ArmBypass => {
                if self.state.busy || !self.ready_for_play() {
                    return;
                }
                self.state.busy = true;
                self.state.play_status = "Arming bypass watcher\u{2026}".to_string();
                let _ = self.tx.send(Job::WatchStart);
            }
            Action::StopBypass => {
                if self.state.busy || self.state.rooted != Some(true) {
                    return;
                }
                self.state.busy = true;
                self.state.play_status = "Stopping bypass\u{2026}".to_string();
                let _ = self.tx.send(Job::WatchStop);
            }
            Action::RefreshStatus => {
                if self.state.busy || self.state.rooted != Some(true) {
                    return;
                }
                self.state.busy = true;
                self.state.play_status = "Reading bypass status\u{2026}".to_string();
                let _ = self.tx.send(Job::WatchStatus);
            }
            Action::ReadLog => {
                if self.state.busy || self.state.rooted != Some(true) {
                    return;
                }
                self.state.busy = true;
                let _ = self.tx.send(Job::ReadLog);
            }
            Action::IdStatus | Action::IdNew | Action::IdUnban | Action::IdReset => {
                if self.state.busy || !self.ready_for_play() {
                    return;
                }
                let (arg, busy_text) = match a {
                    Action::IdStatus => ("status", "Reading identity status\u{2026}"),
                    Action::IdNew => ("new", "Setting a new local client ID\u{2026}"),
                    Action::IdUnban => ("unban", "Clearing local Gilla data\u{2026}"),
                    _ => ("reset", "Restoring stock identity\u{2026}"),
                };
                self.state.busy = true;
                self.state.identity_status = busy_text.to_string();
                let _ = self.tx.send(Job::Identity(arg));
            }
            Action::OpenSettings => {
                let res = match &self.bridge {
                    Some(b) => b.open_settings(),
                    None => Err("no Android bridge".to_string()),
                };
                self.state.settings_status = match res {
                    Ok(()) => "Quest settings opened. Check Developer Mode, then come back.".to_string(),
                    Err(e) => format!("Could not open Quest settings: {e}"),
                };
            }
            Action::OpenGithub => {
                let res = match &self.bridge {
                    Some(b) => b.open_url(GITHUB_URL),
                    None => Err("no Android bridge".to_string()),
                };
                if let Err(e) = res {
                    self.state.identity_status = format!("Could not open the link: {e}");
                }
            }
        }
        self.dirty = true;
    }

    fn pump(&mut self) {
        while let Ok(done) = self.rx.try_recv() {
            match done {
                Done::Root { yes, status, mod_status } => {
                    self.state.rooted = Some(yes);
                    self.state.root_status = status;
                    if let Some((ready, text)) = mod_status {
                        self.state.mod_ready = Some(ready);
                        self.state.mod_status = text;
                    } else if !yes {
                        self.state.mod_ready = Some(false);
                        self.state.mod_status = "Root first (Step 1).".to_string();
                    }
                    self.state.busy = false;
                }
                Done::Install { ready, status } => {
                    self.state.mod_ready = Some(ready);
                    self.state.mod_status = status;
                    self.state.busy = false;
                }
                Done::Play { status, log } => {
                    self.state.play_status = status;
                    if let Some(l) = log {
                        let c = clip(&l, 3000);
                        if !c.is_empty() {
                            self.state.log_text = c;
                        }
                    }
                    self.state.busy = false;
                }
                Done::Identity { status, log } => {
                    self.state.identity_status = status;
                    if let Some(l) = log {
                        let c = clip(&l, 3000);
                        if !c.is_empty() {
                            self.state.log_text = c;
                        }
                    }
                    self.state.busy = false;
                }
                Done::Log { text } => {
                    self.state.log_text = clip(&text, 3000);
                    self.state.busy = false;
                }
            }
            self.dirty = true;
        }
    }

    fn hit_at(&self, x: f32, y: f32) -> Option<Action> {
        self.hits.iter().rev().find(|h| x >= h.x0 && x <= h.x1 && y >= h.y0 && y <= h.y1).map(|h| h.action)
    }

    fn on_motion(&mut self, ev: &MotionEvent) {
        match ev.action() {
            MotionAction::Down => {
                if ev.pointer_count() == 0 {
                    return;
                }
                let p = ev.pointer_at_index(0);
                self.touch_down = true;
                self.touch_moved = false;
                self.touch_scrolling = false;
                self.touch_x0 = p.x();
                self.touch_y0 = p.y();
                self.scroll0 = self.scroll;
                self.pressed = self.hit_at(p.x(), p.y());
                self.dirty = true;
            }
            MotionAction::Move => {
                if !self.touch_down || ev.pointer_count() == 0 {
                    return;
                }
                let p = ev.pointer_at_index(0);
                let dx = p.x() - self.touch_x0;
                let dy = p.y() - self.touch_y0;
                let th = 14.0 * (self.canvas.w as f32 / 820.0).max(1.0);
                if !self.touch_moved && dx * dx + dy * dy > th * th {
                    self.touch_moved = true;
                    if self.pressed.is_some() {
                        self.pressed = None;
                    } else {
                        self.touch_scrolling = true;
                    }
                }
                if self.touch_scrolling {
                    self.scroll = (self.scroll0 - dy).clamp(0.0, self.max_scroll);
                    self.dirty = true;
                }
            }
            MotionAction::Up => {
                if self.touch_down {
                    let act = if self.touch_moved { None } else { self.pressed };
                    self.touch_down = false;
                    self.touch_scrolling = false;
                    self.pressed = None;
                    if let Some(a) = act {
                        if ev.pointer_count() > 0 {
                            let p = ev.pointer_at_index(0);
                            if self.hit_at(p.x(), p.y()) == Some(a) {
                                self.do_action(a);
                            }
                        }
                    }
                    self.dirty = true;
                }
            }
            MotionAction::Cancel => {
                self.touch_down = false;
                self.touch_scrolling = false;
                self.pressed = None;
            }
            _ => {}
        }
    }

    fn draw(&mut self, win: &NativeWindow) {
        // Use the buffer that the window gives us: its own size and format.
        // Do not force a buffer size from the window size (that can freeze a 1x1 surface).
        let mut guard = match win.lock(None) {
            Ok(g) => g,
            Err(_) => return,
        };
        let gw = guard.width();
        let gh = guard.height();
        if gw == 0 || gh == 0 {
            return;
        }
        let fmt = guard.format();
        if fmt.bytes_per_pixel() != Some(4) {
            // Not a 32-bit RGBA-like buffer. Ask for RGBA and retry on the next loop.
            drop(guard);
            let _ = win.set_buffers_geometry(gw as i32, gh as i32, Some(HardwareBufferFormat::R8G8B8A8_UNORM));
            return;
        }
        if self.canvas.w != gw || self.canvas.h != gh {
            self.canvas = Canvas::new(gw, gh);
            self.bg = None;
            self.scaled.clear();
        }
        let page = ui::build_page(&self.tr, &self.state, gw as f32, gh as f32, self.scroll);
        self.max_scroll = (page.content_h - gh as f32).max(0.0);
        if self.scroll > self.max_scroll {
            self.scroll = self.max_scroll;
        }
        self.hits = page.hits;
        self.canvas.fill(ui::COL_BG);
        let bg_ok = matches!(&self.bg, Some((w, h, _)) if *w == gw && *h == gh);
        if !bg_ok {
            if let Some(b) = self.images.get("bg.webp") {
                self.bg = Some((gw, gh, b.covered(gw, gh)));
            }
        }
        if let Some((_, _, b)) = &self.bg {
            self.canvas.blit_full(b);
        }
        for op in &page.ops {
            match op {
                Op::RRect { x, y, w, h, r, fill, stroke } => self.canvas.rrect(*x, *y, *w, *h, *r, *fill, *stroke),
                Op::Image { img, x, y, w, h, r } => {
                    let pw = w.round().max(1.0) as u32;
                    let ph = h.round().max(1.0) as u32;
                    if let Some(bmp) = self.scaled.get(&(*img, pw, ph)) {
                        self.canvas.blit(bmp, *x, *y, *w, *h, *r);
                    } else if let Some(base) = self.images.get(img.asset()) {
                        let bmp = base.resized(pw as usize, ph as usize);
                        self.canvas.blit(&bmp, *x, *y, *w, *h, *r);
                        self.scaled.insert((*img, pw, ph), bmp);
                    }
                }
                Op::Text { lines, x, y, size, bold, color } => {
                    self.canvas.text(&mut self.tr, lines, *x, *y, *size, *bold, *color);
                }
            }
        }
        // Copy the canvas into the window buffer (stride-aware; swap channels for BGRA).
        let bgra = i32::from(fmt) == 5; // AHARDWAREBUFFER_FORMAT_B8G8R8A8_UNORM
        let stride = guard.stride();
        let w = gw.min(self.canvas.w);
        let rows = gh.min(self.canvas.h);
        if let Some(bytes) = guard.bytes() {
            for y in 0..rows {
                let s0 = y * self.canvas.w * 4;
                let src = &self.canvas.px[s0..s0 + w * 4];
                let d0 = y * stride * 4;
                let dst = &mut bytes[d0..d0 + w * 4];
                if bgra {
                    for x in 0..w {
                        dst[x * 4].write(src[x * 4 + 2]);
                        dst[x * 4 + 1].write(src[x * 4 + 1]);
                        dst[x * 4 + 2].write(src[x * 4]);
                        dst[x * 4 + 3].write(255);
                    }
                } else {
                    for (d, s) in dst.iter_mut().zip(src.iter()) {
                        d.write(*s);
                    }
                }
            }
        }
        self.dirty = false;
        // guard drops here -> unlockAndPost
    }
}

#[no_mangle]
pub fn android_main(app: AndroidApp) {
    let am = app.asset_manager();
    let mut a = App::new(&app, &am);
    loop {
        app.poll_events(Some(Duration::from_millis(60)), |event| match event {
            PollEvent::Main(MainEvent::InitWindow { .. }) => a.dirty = true,
            PollEvent::Main(MainEvent::WindowResized { .. }) => a.dirty = true,
            PollEvent::Main(MainEvent::RedrawNeeded { .. }) => a.dirty = true,
            PollEvent::Main(MainEvent::Resume { .. }) => {
                a.refresh_gilla();
                a.dirty = true;
            }
            PollEvent::Main(MainEvent::Destroy) => a.quit = true,
            _ => {}
        });
        if a.quit {
            break;
        }
        if let Ok(mut iter) = app.input_events_iter() {
            while iter.next(|event| {
                if let InputEvent::MotionEvent(m) = event {
                    a.on_motion(m);
                }
                InputStatus::Handled
            }) {}
        }
        a.pump();
        if a.dirty {
            if let Some(win) = app.native_window() {
                a.draw(&win);
            }
        }
    }
}

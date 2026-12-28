//! Build helper for Fr0gz Rooted (runs on the build machine).
//!   xtask prepare <zako.apk> <out_dir>   copy app/assets and extract payload.dat from the Zako APK
//!   xtask pack <base.apk> <lib.so> <out.apk>   add lib/arm64-v8a/libfr0gz.so (stored) to the APK

use std::env;
use std::fs::{self, File};
use std::io::{self, copy};
use std::path::Path;
use std::process::ExitCode;

use zip::write::SimpleFileOptions;
use zip::{CompressionMethod, ZipArchive, ZipWriter};

fn main() -> ExitCode {
    match run() {
        Ok(()) => ExitCode::SUCCESS,
        Err(e) => {
            eprintln!("xtask: {e}");
            ExitCode::FAILURE
        }
    }
}

fn run() -> Result<(), String> {
    let args: Vec<String> = env::args().skip(1).collect();
    match args.first().map(|s| s.as_str()) {
        Some("prepare") => {
            let zako = args.get(1).ok_or("usage: xtask prepare <zako.apk> <out_dir>")?;
            let out = args.get(2).ok_or("usage: xtask prepare <zako.apk> <out_dir>")?;
            prepare(Path::new(zako), Path::new(out))
        }
        Some("pack") => {
            let base = args.get(1).ok_or("usage: xtask pack <base.apk> <lib.so> <out.apk>")?;
            let lib = args.get(2).ok_or("usage: xtask pack <base.apk> <lib.so> <out.apk>")?;
            let out = args.get(3).ok_or("usage: xtask pack <base.apk> <lib.so> <out.apk>")?;
            pack(Path::new(base), Path::new(lib), Path::new(out))
        }
        _ => Err("usage: xtask prepare <zako.apk> <out_dir> | xtask pack <base.apk> <lib.so> <out.apk>".to_string()),
    }
}

fn copy_dir(src: &Path, dst: &Path) -> io::Result<()> {
    fs::create_dir_all(dst)?;
    for entry in fs::read_dir(src)? {
        let entry = entry?;
        let p = entry.path();
        let name = entry.file_name();
        if p.is_dir() {
            copy_dir(&p, &dst.join(&name))?;
        } else {
            fs::copy(&p, dst.join(&name))?;
        }
    }
    Ok(())
}

fn prepare(zako: &Path, out: &Path) -> Result<(), String> {
    let assets = Path::new("app/assets");
    if !assets.is_dir() {
        return Err("app/assets not found (run from the fr0gz-rooted folder)".to_string());
    }
    if out.exists() {
        fs::remove_dir_all(out).map_err(|e| format!("clear {}: {e}", out.display()))?;
    }
    copy_dir(assets, out).map_err(|e| format!("copy assets: {e}"))?;
    let f = File::open(zako).map_err(|e| format!("open {}: {e}", zako.display()))?;
    let mut zip = ZipArchive::new(f).map_err(|e| format!("bad zip {}: {e}", zako.display()))?;
    let mut entry = zip
        .by_name("assets/payload.dat")
        .map_err(|_| format!("assets/payload.dat not found in {}", zako.display()))?;
    let dst = out.join("payload.dat");
    let mut o = File::create(&dst).map_err(|e| format!("create {}: {e}", dst.display()))?;
    copy(&mut entry, &mut o).map_err(|e| format!("write payload.dat: {e}"))?;
    let len = fs::metadata(&dst).map(|m| m.len()).unwrap_or(0);
    println!("payload.dat -> {} ({len} bytes)", dst.display());
    Ok(())
}

fn pack(base: &Path, lib: &Path, out: &Path) -> Result<(), String> {
    let opts = SimpleFileOptions::default().compression_method(CompressionMethod::Stored);
    let mut zin = ZipArchive::new(File::open(base).map_err(|e| format!("open {}: {e}", base.display()))?)
        .map_err(|e| format!("bad zip {}: {e}", base.display()))?;
    let mut zw = ZipWriter::new(File::create(out).map_err(|e| format!("create {}: {e}", out.display()))?);
    for i in 0..zin.len() {
        let mut f = zin.by_index(i).map_err(|e| e.to_string())?;
        let name = f.name().to_string();
        zw.start_file(name, opts).map_err(|e| e.to_string())?;
        copy(&mut f, &mut zw).map_err(|e| e.to_string())?;
    }
    let mut libf = File::open(lib).map_err(|e| format!("open {}: {e}", lib.display()))?;
    zw.start_file("lib/arm64-v8a/libfr0gz.so", opts).map_err(|e| e.to_string())?;
    copy(&mut libf, &mut zw).map_err(|e| e.to_string())?;
    zw.finish().map_err(|e| e.to_string())?;
    let len = fs::metadata(out).map(|m| m.len()).unwrap_or(0);
    println!("packed {} + {} -> {} ({len} bytes)", base.display(), lib.display(), out.display());
    Ok(())
}

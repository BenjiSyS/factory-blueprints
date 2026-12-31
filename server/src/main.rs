//! Takes the bug reports and wishes the mod sends and writes them to one text file.
//! Only listens on this machine; a tunnel brings the reports in. There is no way to read them over the network,
//! and no address of a sender is ever written down.

use axum::{
    extract::{rejection::JsonRejection, DefaultBodyLimit, State},
    http::{HeaderMap, StatusCode},
    routing::post,
    Json, Router,
};
use serde::Deserialize;
use std::{
    collections::HashMap,
    fs::{File, OpenOptions},
    io::Write,
    sync::{Arc, Mutex},
    time::{Duration, SystemTime, UNIX_EPOCH},
};

const PER_SENDER: u32 = 5; // an hour
const PER_HOUR: u32 = 60; // from everybody together
const MAX_FILE: u64 = 20 * 1024 * 1024;
const MAX_TEXT: usize = 1000;

#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
struct Report {
    kind: String,
    user: String,
    version: String,
    text: String,
}

struct Desk {
    file: File,
    hour: u64,
    all: u32,
    senders: HashMap<String, u32>,
}

type Shared = Arc<Mutex<Desk>>;

#[tokio::main(flavor = "current_thread")]
async fn main() {
    let mut args = std::env::args().skip(1);
    let (Some(port), Some(path)) = (args.next().and_then(|p| p.parse::<u16>().ok()), args.next()) else {
        eprintln!("usage: blueprint-reports PORT FILE");
        std::process::exit(2);
    };
    let file = OpenOptions::new().create(true).append(true).open(path).expect("open the report file");
    let listener = tokio::net::TcpListener::bind(("127.0.0.1", port)).await.expect("listen");
    axum::serve(listener, app(file)).await.expect("serve");
}

fn app(file: File) -> Router {
    let desk = Desk { file, hour: 0, all: 0, senders: HashMap::new() };
    Router::new()
        .route("/report", post(take))
        .layer(DefaultBodyLimit::max(8 * 1024))
        .with_state(Arc::new(Mutex::new(desk)))
}

async fn take(State(desk): State<Shared>, headers: HeaderMap, body: Result<Json<Report>, JsonRejection>) -> StatusCode {
    let Ok(Json(report)) = body else { return StatusCode::BAD_REQUEST };
    let now = SystemTime::now().duration_since(UNIX_EPOCH).unwrap_or(Duration::ZERO).as_secs();
    let Some(entry) = entry(&report, now) else { return StatusCode::BAD_REQUEST };
    // Cloudflare sets this header itself. It is only counted in memory and forgotten after an hour.
    let sender = headers.get("cf-connecting-ip").and_then(|v| v.to_str().ok()).unwrap_or("").to_owned();

    let mut desk = desk.lock().unwrap_or_else(|e| e.into_inner());
    if desk.hour != now / 3600 {
        desk.hour = now / 3600;
        desk.all = 0;
        desk.senders.clear();
    }
    if desk.all >= PER_HOUR || desk.senders.get(&sender).is_some_and(|n| *n >= PER_SENDER) {
        return StatusCode::TOO_MANY_REQUESTS;
    }
    if desk.file.metadata().map_or(true, |m| m.len() > MAX_FILE) {
        return StatusCode::INSUFFICIENT_STORAGE;
    }
    if desk.file.write_all(entry.as_bytes()).and_then(|()| desk.file.sync_data()).is_err() {
        return StatusCode::INTERNAL_SERVER_ERROR;
    }
    desk.all += 1;
    *desk.senders.entry(sender).or_insert(0) += 1;
    StatusCode::NO_CONTENT
}

/// What lands in the file, or None for a report the mod can not have sent.
fn entry(r: &Report, now: u64) -> Option<String> {
    let name = |c: char| c.is_ascii_alphanumeric() || c == '_';
    let version = |c: char| c.is_ascii_alphanumeric() || "+.-".contains(c);
    let text = r.text.trim();
    if !matches!(r.kind.as_str(), "bug" | "feature")
        || !(1..=16).contains(&r.user.len()) || !r.user.chars().all(name)
        || !(1..=40).contains(&r.version.len()) || !r.version.chars().all(version)
        || text.is_empty() || text.encode_utf16().count() > MAX_TEXT
    {
        return None;
    }
    // Every line of the text starts with "| ", so a text can never pass for the header of another report.
    let body: String = text.lines().map(|line| format!("| {}\n", line.chars().filter(|c| !hidden(*c)).collect::<String>())).collect();
    Some(format!("{}  {}  {}  ({})\n{}\n", time(now), r.kind.to_uppercase(), r.user, r.version, body))
}

/// Control characters (they could fool a terminal) and invisible or text-flipping ones.
fn hidden(c: char) -> bool {
    c.is_control() || matches!(c, '\u{200B}'..='\u{200F}' | '\u{2028}'..='\u{202E}' | '\u{2060}'..='\u{206F}' | '\u{FEFF}' | '\u{E0000}'..='\u{E007F}')
}

/// 2026-12-31 14:05 UTC
fn time(secs: u64) -> String {
    let (days, rest) = ((secs / 86400) as i64, secs % 86400);
    // Days to a date, from Howard Hinnant's "chrono-Compatible Low-Level Date Algorithms".
    let z = days + 719_468;
    let era = z / 146_097;
    let doe = z % 146_097;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let day = doy - (153 * mp + 2) / 5 + 1;
    let month = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = yoe + era * 400 + i64::from(month <= 2);
    format!("{year:04}-{month:02}-{day:02} {:02}:{:02} UTC", rest / 3600, rest / 60 % 60)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn report(user: &str, text: &str) -> Report {
        Report { kind: "bug".into(), user: user.into(), version: "1.5.0+26.3".into(), text: text.into() }
    }

    #[test]
    fn dates() {
        assert_eq!(time(0), "1970-01-01 00:00 UTC");
        assert_eq!(time(1_709_210_096), "2024-02-29 12:34 UTC");
        assert_eq!(time(1_798_675_199), "2026-12-30 23:59 UTC");
    }

    #[test]
    fn one_report() {
        assert_eq!(entry(&report("Some_1", " It broke\nhere "), 0).unwrap(), "1970-01-01 00:00 UTC  BUG  Some_1  (1.5.0+26.3)\n| It broke\n| here\n\n");
    }

    #[test]
    fn tricks() {
        let forged = entry(&report("a", "x\n\n2026-01-01 00:00 UTC  BUG  Admin  (1)\r\x1b[2J\u{202E}y"), 0).unwrap();
        assert!(forged.lines().skip(1).all(|l| l.is_empty() || l.starts_with("| ")));
        assert!(!forged.chars().any(|c| c != '\n' && hidden(c)));
        assert!(entry(&report("a b", "x"), 0).is_none());
        assert!(entry(&report("", "x"), 0).is_none());
        assert!(entry(&report("a", "  "), 0).is_none());
        assert!(entry(&report("a", &"x".repeat(1001)), 0).is_none());
    }
}

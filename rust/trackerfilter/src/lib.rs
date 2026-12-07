//! VibeChrome native tracker/ad filter.
//!
//! Port Rust de `TrackerBlocker.shouldBlock` : appelé pour chaque requête
//! réseau dans `shouldInterceptRequest` (hot path). Aucune allocation hors
//! conversion des chaînes JNI.

use jni::objects::{JClass, JString};
use jni::sys::jboolean;
use jni::JNIEnv;

const BLOCKED_HOSTS: &[&str] = &[
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "googletagmanager.com",
    "googletagservices.com",
    "googleadservices.com",
    "adnxs.com",
    "adsystem.com",
    "amazon-adsystem.com",
    "taboola.com",
    "outbrain.com",
    "criteo.com",
    "criteo.net",
    "scorecardresearch.com",
    "quantserve.com",
    "quantcount.com",
    "pubmatic.com",
    "rubiconproject.com",
    "openx.net",
    "moatads.com",
    "adsrvr.org",
    "casalemedia.com",
    "smartadserver.com",
    "zedo.com",
    "adcolony.com",
    "applovin.com",
    "chartboost.com",
    "inmobi.com",
    "mopub.com",
    "unityads.unity3d.com",
    "hotjar.com",
    "mixpanel.com",
    "segment.io",
    "segment.com",
    "amplitude.com",
    "fullstory.com",
    "mouseflow.com",
    "crazyegg.com",
    "optimizely.com",
    "crashlytics.com",
    "exelator.com",
    "krxd.net",
    "demdex.net",
    "omtrdc.com",
    "everesttech.net",
    "yieldmo.com",
    "sharethrough.com",
    "teads.tv",
    "spotxchange.com",
    "tremorhub.com",
    "bidswitch.net",
    "districtm.io",
    "indexww.com",
    "lijit.com",
];

const SUSPICIOUS_PREFIXES: &[&str] = &[
    "ads.", "ads2.", "ads3.", "tracker.", "analytics.", "tracking.",
];

fn host_matches_blocked(host: &str) -> bool {
    BLOCKED_HOSTS.iter().any(|blocked| {
        host == *blocked
            || (host.len() > blocked.len()
                && host.ends_with(blocked)
                && host.as_bytes()[host.len() - blocked.len() - 1] == b'.')
    })
}

fn host_matches_prefix(host: &str) -> bool {
    SUSPICIOUS_PREFIXES.iter().any(|prefix| host.starts_with(prefix))
}

fn matches_extra(url_lower: &str, extras: &str) -> bool {
    extras.lines().any(|pattern| {
        let p = pattern.trim();
        !p.is_empty() && url_lower.contains(&p.to_ascii_lowercase())
    })
}

#[no_mangle]
pub extern "system" fn Java_com_vibechrome_app_browser_NativeTrackerFilter_shouldBlock(
    mut env: JNIEnv,
    _class: JClass,
    url: JString,
    host: JString,
    extras: JString,
) -> jboolean {
    let url: String = match env.get_string(&url) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    let host: String = match env.get_string(&host) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    let extras: String = match env.get_string(&extras) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };

    let host = host.to_ascii_lowercase();
    let url_lower = url.to_ascii_lowercase();

    let blocked =
        host_matches_blocked(&host) || host_matches_prefix(&host) || matches_extra(&url_lower, &extras);

    if blocked { 1 } else { 0 }
}

#[no_mangle]
pub extern "system" fn Java_com_vibechrome_app_browser_NativeTrackerFilter_nativeVersion<
    'local,
>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    let version = env
        .new_string(concat!("trackerfilter-rust/", env!("CARGO_PKG_VERSION")))
        .unwrap_or_else(|_| unsafe { JString::from_raw(std::ptr::null_mut()) });
    version
}

//! Lógica de NocheBeat en Rust: no depende de Android y se prueba sola.

mod android;

/// Carpetas donde Android guarda grabaciones y tonos, no música.
const NOT_MUSIC: [&str; 10] = [
    "recordings",
    "sound_recorder",
    "soundrecorder",
    "voice recorder",
    "call_rec",
    "call recordings",
    "callrecordings",
    "notifications",
    "ringtones",
    "alarms",
];

/// Dice si `latest` es una versión más nueva que `current` ("0.6.0", "v0.7.1"...).
pub fn is_newer(current: &str, latest: &str) -> bool {
    let parts = |text: &str| -> Vec<u32> {
        text.trim()
            .trim_start_matches('v')
            .split('.')
            .map(|part| {
                // Solo cuentan los dígitos del principio: "1-beta" se lee como 1.
                let digits: String = part.chars().take_while(|c| c.is_ascii_digit()).collect();
                digits.parse().unwrap_or(0)
            })
            .collect()
    };
    let (a, b) = (parts(current), parts(latest));
    for i in 0..a.len().max(b.len()) {
        let (x, y) = (a.get(i).copied().unwrap_or(0), b.get(i).copied().unwrap_or(0));
        if x != y {
            return y > x;
        }
    }
    false
}

/// Dice si un audio parece de WhatsApp, una grabación o un tono.
pub fn is_voice_note(folder: &str, name: &str) -> bool {
    let folder = folder.to_lowercase();
    let name = name.to_lowercase();
    // WhatsApp nombra así sus audios: AUD-20260101-WA0001, PTT-20260101-WA0002
    let from_chat =
        (name.starts_with("aud-") || name.starts_with("ptt-")) && name.contains("-wa");
    // Audios bajados de TikTok y similares: carpetas o nombres típicos.
    let from_app = ["tiktok", "musically", "snaptik", "ssstik"]
        .iter()
        .any(|app| folder.contains(app))
        || ["tiktok", "snaptik", "ssstik", "tikmate", "musicaldown", "original sound", "sonido original"]
            .iter()
            .any(|start| name.starts_with(start));
    from_chat
        || from_app
        || folder.contains("whatsapp")
        || folder.split('/').any(|part| NOT_MUSIC.contains(&part))
}

/// Cuántas barras dibuja el visualizador.
pub const BARS: usize = 24;

/// Frecuencia de muestreo que se supone para repartir las barras.
const RATE: f32 = 44_100.0;

/// Transformada rápida de Fourier (tamaño potencia de 2), en el sitio.
fn fft(re: &mut [f32], im: &mut [f32]) {
    let n = re.len();
    let mut j = 0;
    for i in 1..n {
        let mut bit = n >> 1;
        while j & bit != 0 {
            j ^= bit;
            bit >>= 1;
        }
        j ^= bit;
        if i < j {
            re.swap(i, j);
            im.swap(i, j);
        }
    }
    let mut len = 2;
    while len <= n {
        let angle = -2.0 * std::f32::consts::PI / len as f32;
        for start in (0..n).step_by(len) {
            for k in 0..len / 2 {
                let (sin, cos) = (angle * k as f32).sin_cos();
                let (a, b) = (start + k, start + k + len / 2);
                let tr = re[b] * cos - im[b] * sin;
                let ti = re[b] * sin + im[b] * cos;
                re[b] = re[a] - tr;
                im[b] = im[a] - ti;
                re[a] += tr;
                im[a] += ti;
            }
        }
        len <<= 1;
    }
}

/// Altura (0 a 1) de `BARS` barras, de graves a agudos, para un trozo de audio mono.
/// El tamaño del trozo debe ser potencia de 2; si no, o si es muy corto, todo en cero.
pub fn bands(samples: &[f32]) -> [f32; BARS] {
    let n = samples.len();
    let mut out = [0.0; BARS];
    if n < 64 || !n.is_power_of_two() {
        return out;
    }
    let mut re: Vec<f32> = samples
        .iter()
        .enumerate()
        .map(|(i, s)| {
            // Ventana de Hann: evita que los bordes ensucien el espectro.
            let w = 0.5 - 0.5 * (2.0 * std::f32::consts::PI * i as f32 / n as f32).cos();
            s * w
        })
        .collect();
    let mut im = vec![0.0; n];
    fft(&mut re, &mut im);
    let hz = RATE / n as f32; // ancho de cada casilla
    let (low, high) = (40.0_f32, 16_000.0_f32);
    for (band, value) in out.iter_mut().enumerate() {
        // Barras repartidas en escala logarítmica, como oye el oído.
        let from = low * (high / low).powf(band as f32 / BARS as f32);
        let to = low * (high / low).powf((band + 1) as f32 / BARS as f32);
        let first = ((from / hz).floor() as usize).max(1);
        let last = ((to / hz).ceil() as usize).clamp(first + 1, n / 2);
        let mut peak = 0.0_f32;
        for k in first..last {
            peak = peak.max((re[k] * re[k] + im[k] * im[k]).sqrt());
        }
        // Una onda a máxima fuerza da n/4 con la ventana; luego a decibelios.
        let db = 20.0 * (peak / (n as f32 / 4.0) + 1e-9).log10();
        *value = ((db + 60.0) / 60.0).clamp(0.0, 1.0);
    }
    out
}

/// Ganancia (dB) del ecualizador de tres controles en una frecuencia:
/// graves a 100 Hz, medios a 1 kHz y agudos a 6 kHz, mezclados en escala logarítmica.
pub fn eq_gain(low: f32, mid: f32, high: f32, hz: f32) -> f32 {
    let points = [(100.0_f32, low), (1_000.0, mid), (6_000.0, high)];
    let hz = hz.max(1.0);
    if hz <= points[0].0 {
        return low;
    }
    for pair in points.windows(2) {
        let ((f0, g0), (f1, g1)) = (pair[0], pair[1]);
        if hz <= f1 {
            let t = (hz.ln() - f0.ln()) / (f1.ln() - f0.ln());
            return g0 + (g1 - g0) * t;
        }
    }
    high
}

/// Modos de repetición, en el mismo orden que en la versión de Linux.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Mode {
    Off,
    List,
    Queue,
    One,
}

impl Mode {
    /// Un número desconocido se toma como "repetir lista".
    pub fn from_number(number: i32) -> Mode {
        match number {
            0 => Mode::Off,
            2 => Mode::Queue,
            3 => Mode::One,
            _ => Mode::List,
        }
    }

    /// El modo que sigue al tocar el botón. Sin cola, "repetir cola" se salta.
    pub fn next(self, has_queue: bool) -> Mode {
        match self {
            Mode::List if !has_queue => Mode::One,
            Mode::Off => Mode::List,
            Mode::List => Mode::Queue,
            Mode::Queue => Mode::One,
            Mode::One => Mode::Off,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_button_goes_through_every_mode() {
        let mut mode = Mode::Off;
        let mut seen = Vec::new();
        for _ in 0..4 {
            mode = mode.next(true);
            seen.push(mode);
        }
        assert_eq!(seen, [Mode::List, Mode::Queue, Mode::One, Mode::Off]);
    }

    #[test]
    fn without_a_queue_that_mode_is_skipped() {
        assert_eq!(Mode::List.next(false), Mode::One);
        assert_eq!(Mode::One.next(false), Mode::Off);
    }

    #[test]
    fn chat_audios_and_recordings_are_detected() {
        assert!(is_voice_note("Download/", "AUD-20241208-WA0040.mp3"));
        assert!(is_voice_note("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio/", "x.mp3"));
        assert!(is_voice_note("MIUI/sound_recorder/call_rec/", "llamada.mp3"));
        assert!(is_voice_note("Recordings/", "nota.m4a"));
    }

    #[test]
    fn tiktok_audios_are_detected() {
        assert!(is_voice_note("Download/TikTok/", "7123456789.mp3"));
        assert!(is_voice_note("Music/", "tiktok_abc123.mp3"));
        assert!(is_voice_note("Download/", "snaptik_video.mp3"));
        assert!(is_voice_note("Music/", "Original sound - usuario.mp3"));
        assert!(is_voice_note("Music/", "Sonido original - usuario.m4a"));
        assert!(!is_voice_note("Music/", "TiK ToK.mp3"));
    }

    #[test]
    fn normal_music_is_not_hidden() {
        assert!(!is_voice_note("Music/", "AURA.mp3"));
        assert!(!is_voice_note("Music/Best Recordings/", "Aud-ition.mp3"));
        assert!(!is_voice_note("Download/", "Amour plastique.mp3"));
    }

    #[test]
    fn unknown_numbers_fall_back_to_list() {
        assert_eq!(Mode::from_number(99), Mode::List);
        assert_eq!(Mode::from_number(-1), Mode::List);
    }

    #[test]
    fn silence_has_no_bars() {
        assert!(bands(&[0.0; 1024]).iter().all(|&v| v == 0.0));
    }

    #[test]
    fn a_tone_lights_up_its_own_bar() {
        let tone: Vec<f32> = (0..1024)
            .map(|i| (2.0 * std::f32::consts::PI * 1000.0 * i as f32 / RATE).sin() * 0.8)
            .collect();
        let bars = bands(&tone);
        let top = (0..BARS).max_by(|&a, &b| bars[a].total_cmp(&bars[b])).unwrap();
        // 1 kHz cae en la escala logarítmica entre 40 Hz y 16 kHz, hacia la mitad.
        let from = 40.0 * (16_000.0_f32 / 40.0).powf(top as f32 / BARS as f32);
        let to = 40.0 * (16_000.0_f32 / 40.0).powf((top + 1) as f32 / BARS as f32);
        assert!(from <= 1100.0 && to >= 900.0, "barra {top}: {from}..{to} Hz");
        assert!(bars[top] > 0.7);
        assert!(bars[0] < 0.3 && bars[BARS - 1] < 0.3);
    }

    #[test]
    fn bad_sizes_are_ignored() {
        assert!(bands(&[0.5; 1000]).iter().all(|&v| v == 0.0));
        assert!(bands(&[0.5; 16]).iter().all(|&v| v == 0.0));
    }

    #[test]
    fn eq_gain_blends_the_three_controls() {
        assert_eq!(eq_gain(7.0, 0.0, 1.0, 60.0), 7.0);
        assert_eq!(eq_gain(7.0, 0.0, 1.0, 100.0), 7.0);
        assert!(eq_gain(7.0, 0.0, 1.0, 1000.0).abs() < 1e-4);
        assert!((eq_gain(7.0, 0.0, 1.0, 14000.0) - 1.0).abs() < 1e-4);
        let between = eq_gain(6.0, 0.0, 0.0, 316.0); // a mitad de camino
        assert!(between > 2.0 && between < 4.0);
        assert_eq!(eq_gain(0.0, 0.0, 0.0, 500.0), 0.0);
    }

    #[test]
    fn compares_versions() {
        assert!(is_newer("0.6.0", "0.7.0"));
        assert!(is_newer("0.6.0", "v0.6.1"));
        assert!(is_newer("0.6", "0.6.1"));
        assert!(!is_newer("0.6.0", "0.6.0"));
        assert!(!is_newer("0.6.0", "v0.6.0"));
        assert!(!is_newer("0.10.0", "0.9.9"));
        assert!(is_newer("0.9.9", "0.10.0"));
        assert!(!is_newer("1.0.0", "0.9"));
        assert!(!is_newer("0.6.0", "basura"));
        assert!(is_newer("0.6.0", "0.7.0-beta"));
    }
}

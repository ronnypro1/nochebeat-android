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

/// Dice si un audio parece de WhatsApp, una grabación o un tono.
pub fn is_voice_note(folder: &str, name: &str) -> bool {
    let folder = folder.to_lowercase();
    let name = name.to_lowercase();
    // WhatsApp nombra así sus audios: AUD-20260101-WA0001, PTT-20260101-WA0002
    let from_chat =
        (name.starts_with("aud-") || name.starts_with("ptt-")) && name.contains("-wa");
    from_chat
        || folder.contains("whatsapp")
        || folder.split('/').any(|part| NOT_MUSIC.contains(&part))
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
}

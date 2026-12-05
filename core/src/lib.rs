//! Lógica de NocheBeat en Rust: no depende de Android y se prueba sola.

mod android;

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
    fn unknown_numbers_fall_back_to_list() {
        assert_eq!(Mode::from_number(99), Mode::List);
        assert_eq!(Mode::from_number(-1), Mode::List);
    }
}

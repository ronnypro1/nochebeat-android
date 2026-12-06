//! Puente con Kotlin (JNI). Los nombres deben coincidir con `Core.kt`.

use jni::objects::{JObject, JString};
use jni::objects::JFloatArray;
use jni::sys::{jboolean, jfloat, jfloatArray, jint};
use jni::JNIEnv;

use crate::{bands, eq_gain, is_newer, is_voice_note, Mode, BARS};

#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_nextMode(
    _env: JNIEnv,
    _this: JObject,
    mode: jint,
    has_queue: jboolean,
) -> jint {
    Mode::from_number(mode).next(has_queue != 0) as jint
}

#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_isVoiceNote(
    mut env: JNIEnv,
    _this: JObject,
    folder: JString,
    name: JString,
) -> jboolean {
    let folder = text(&mut env, &folder);
    let name = text(&mut env, &name);
    is_voice_note(&folder, &name) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_isNewer(
    mut env: JNIEnv,
    _this: JObject,
    current: JString,
    latest: JString,
) -> jboolean {
    let current = text(&mut env, &current);
    let latest = text(&mut env, &latest);
    is_newer(&current, &latest) as jboolean
}

/// Barras del visualizador para un trozo de audio mono; devuelve `BARS` números.
#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_spectrum(
    env: JNIEnv,
    _this: JObject,
    samples: JFloatArray,
) -> jfloatArray {
    let length = env.get_array_length(&samples).unwrap_or(0).max(0) as usize;
    let mut buffer = vec![0.0_f32; length];
    let _ = env.get_float_array_region(&samples, 0, &mut buffer);
    let result = bands(&buffer);
    let out = env.new_float_array(BARS as i32).expect("array");
    let _ = env.set_float_array_region(&out, 0, &result);
    out.into_raw()
}

#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_equalizerGain(
    _env: JNIEnv,
    _this: JObject,
    low: jfloat,
    mid: jfloat,
    high: jfloat,
    hz: jfloat,
) -> jfloat {
    eq_gain(low, mid, high, hz)
}

fn text(env: &mut JNIEnv, value: &JString) -> String {
    env.get_string(value).map(String::from).unwrap_or_default()
}

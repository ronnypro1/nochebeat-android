//! Puente con Kotlin (JNI). Los nombres deben coincidir con `Core.kt`.

use jni::objects::{JObject, JString};
use jni::sys::{jboolean, jint};
use jni::JNIEnv;

use crate::{is_voice_note, Mode};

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

fn text(env: &mut JNIEnv, value: &JString) -> String {
    env.get_string(value).map(String::from).unwrap_or_default()
}

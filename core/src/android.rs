//! Puente con Kotlin (JNI). Los nombres deben coincidir con `Core.kt`.

use jni::objects::JObject;
use jni::sys::{jboolean, jint};
use jni::JNIEnv;

use crate::Mode;

#[no_mangle]
pub extern "system" fn Java_io_github_ronnypro1_nochebeat_Core_nextMode(
    _env: JNIEnv,
    _this: JObject,
    mode: jint,
    has_queue: jboolean,
) -> jint {
    Mode::from_number(mode).next(has_queue != 0) as jint
}

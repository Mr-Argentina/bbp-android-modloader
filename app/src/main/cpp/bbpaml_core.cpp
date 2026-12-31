#include <jni.h>
#include <string>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static std::string g_modsDir;
static std::string g_savesDir;

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    const char* mPath = env->GetStringUTFChars(modsPath, nullptr);
    const char* sPath = env->GetStringUTFChars(savesPath, nullptr);
    g_modsDir = mPath;
    g_savesDir = sPath;
    env->ReleaseStringUTFChars(modsPath, mPath);
    env->ReleaseStringUTFChars(savesPath, sPath);
    LOGI("BBPAML Core listo. Mods: %s | Saves: %s", g_modsDir.c_str(), g_savesDir.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModToggle(
        JNIEnv* env, jobject, jstring featureName, jboolean enabled) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    LOGI("Toggle [%s] -> %s", name, enabled ? "ON" : "OFF");
    env->ReleaseStringUTFChars(featureName, name);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModSlider(
        JNIEnv* env, jobject, jstring featureName, jfloat value) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    LOGI("Slider [%s] -> %.2f", name, value);
    env->ReleaseStringUTFChars(featureName, name);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModAction(
        JNIEnv* env, jobject, jstring actionName) {
    const char* name = env->GetStringUTFChars(actionName, nullptr);
    LOGI("Action [%s] ejecutada", name);
    env->ReleaseStringUTFChars(actionName, name);
}

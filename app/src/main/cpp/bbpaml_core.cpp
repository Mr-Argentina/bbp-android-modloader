#include <jni.h>
#include <string>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static bool g_infiniteStamina = false;
static bool g_freezeBaldi = false;
static bool g_noClip = false;
static float g_walkSpeed = 16.0f;

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    const char* mPath = env->GetStringUTFChars(modsPath, nullptr);
    const char* sPath = env->GetStringUTFChars(savesPath, nullptr);
    LOGE("BBPAML Core inicializado. Mods: %s | Saves: %s", mPath, sPath);
    env->ReleaseStringUTFChars(modsPath, mPath);
    env->ReleaseStringUTFChars(savesPath, sPath);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModToggle(
        JNIEnv* env, jobject, jstring featureName, jboolean enabled) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    std::string feat(name);
    env->ReleaseStringUTFChars(featureName, name);

    if (feat.find("Stamina") != std::string::npos) g_infiniteStamina = enabled;
    else if (feat.find("Baldi") != std::string::npos) g_freezeBaldi = enabled;
    else if (feat.find("NoClip") != std::string::npos) g_noClip = enabled;

    LOGE("Toggle [%s] -> %s", feat.c_str(), enabled ? "ON" : "OFF");
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModSlider(
        JNIEnv* env, jobject, jstring featureName, jfloat value) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    std::string feat(name);
    env->ReleaseStringUTFChars(featureName, name);

    if (feat.find("Speed") != std::string::npos) g_walkSpeed = value;
    LOGE("Slider [%s] -> %.2f", feat.c_str(), value);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModAction(
        JNIEnv* env, jobject, jstring actionName) {
    const char* name = env->GetStringUTFChars(actionName, nullptr);
    std::string act(name);
    env->ReleaseStringUTFChars(actionName, name);

    if (act.find("Reset") != std::string::npos) {
        g_infiniteStamina = false;
        g_freezeBaldi = false;
        g_noClip = false;
        g_walkSpeed = 16.0f;
    }
    LOGE("Action [%s]", act.c_str());
}

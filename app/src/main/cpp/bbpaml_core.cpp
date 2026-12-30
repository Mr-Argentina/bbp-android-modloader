#include <jni.h>
#include <string>
#include <vector>
#include <dirent.h>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static std::string g_modsDir;
static std::string g_savesDir;

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env,
        jobject /* this */,
        jstring modsPath,
        jstring savesPath) {
    const char* mPath = env->GetStringUTFChars(modsPath, nullptr);
    const char* sPath = env->GetStringUTFChars(savesPath, nullptr);

    g_modsDir = mPath;
    g_savesDir = sPath;

    env->ReleaseStringUTFChars(modsPath, mPath);
    env->ReleaseStringUTFChars(savesPath, sPath);

    LOGI("BBPAML Core inicializado. Mods: %s | Saves: %s", g_modsDir.c_str(), g_savesDir.c_str());

    DIR* dir = opendir(g_modsDir.c_str());
    if (dir != nullptr) {
        struct dirent* entry;
        while ((entry = readdir(dir)) != nullptr) {
            std::string fileName = entry->d_name;
            if (fileName.size() > 7 && fileName.substr(fileName.size() - 7) == ".bbpaml") {
                LOGI("Mod activo detectado en perfil: %s", fileName.c_str());
            }
        }
        closedir(dir);
    }
}

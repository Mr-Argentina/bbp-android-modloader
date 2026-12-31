#include <jni.h>
#include <string>
#include <thread>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <dlfcn.h>
#include <android/log.h>
#include "And64InlineHook.hpp"

#define LOG_TAG "BBPAML_Core"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static bool g_infiniteStamina = false;
static bool g_freezeBaldi = false;
static bool g_noClip = false;
static float g_walkSpeed = 16.0f;
static bool g_hooksInstalled = false;
static int g_hookStatus = 0;

// Offsets de BB+ v0.14.7 (arm64-v8a)
constexpr uintptr_t RVA_PLAYER_UPDATE   = 0x1604280;
constexpr uintptr_t RVA_BALDI_GET_SPEED = 0x15D5C2C;

constexpr uintptr_t OFF_CHAR_CONTROLLER = 0x28;
constexpr uintptr_t OFF_WALK_SPEED      = 0x9C;
constexpr uintptr_t OFF_RUN_SPEED       = 0xA0;
constexpr uintptr_t OFF_STAMINA         = 0xA4;
constexpr uintptr_t OFF_STAMINA_MAX     = 0xB0;

// Funciones internas de Unity
typedef void* (*t_il2cpp_resolve_icall)(const char* name);
typedef void (*t_Collider_set_enabled)(void* collider, bool value);
static t_Collider_set_enabled fn_Collider_set_enabled = nullptr;

void (*orig_PlayerMovement_Update)(void* instance) = nullptr;
float (*orig_Baldi_get_Speed)(void* instance) = nullptr;

void hook_PlayerMovement_Update(void* instance) {
    if (instance != nullptr) {
        uintptr_t base = reinterpret_cast<uintptr_t>(instance);
        *reinterpret_cast<float*>(base + OFF_WALK_SPEED) = g_walkSpeed;
        *reinterpret_cast<float*>(base + OFF_RUN_SPEED)  = g_walkSpeed * 1.5f;

        if (g_infiniteStamina) {
            float maxStam = *reinterpret_cast<float*>(base + OFF_STAMINA_MAX);
            if (maxStam <= 0.0f) maxStam = 100.0f;
            *reinterpret_cast<float*>(base + OFF_STAMINA) = maxStam;
        }

        // Activar o desactivar colisiones (NoClip) usando el CharacterController (0x28)
        if (fn_Collider_set_enabled != nullptr) {
            void* cc = *reinterpret_cast<void**>(base + OFF_CHAR_CONTROLLER);
            if (cc != nullptr) {
                fn_Collider_set_enabled(cc, !g_noClip);
            }
        }
    }
    if (orig_PlayerMovement_Update) {
        orig_PlayerMovement_Update(instance);
    }
}

float hook_Baldi_get_Speed(void* instance) {
    if (g_freezeBaldi) {
        return 0.0f;
    }
    return orig_Baldi_get_Speed ? orig_Baldi_get_Speed(instance) : 0.0f;
}

uintptr_t findTrueLibraryBase(const char* libName, std::string& outFullPath) {
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) return 0;

    char line[512];
    uintptr_t baseAddr = 0;
    while (fgets(line, sizeof(line), fp)) {
        if (strstr(line, libName) && strstr(line, " 00000000 ")) {
            baseAddr = static_cast<uintptr_t>(strtoull(line, nullptr, 16));
            char* pathStart = strstr(line, "/");
            if (pathStart) {
                char* newline = strchr(pathStart, '\n');
                if (newline) *newline = '\0';
                outFullPath = pathStart;
            }
            break;
        }
    }
    fclose(fp);
    return baseAddr;
}

void installSafeA64Hooks() {
    if (g_hooksInstalled) return;
    g_hooksInstalled = true;

    uintptr_t il2cppBase = 0;
    std::string il2cppPath = "";
    for (int i = 0; i < 60; i++) {
        il2cppBase = findTrueLibraryBase("libil2cpp.so", il2cppPath);
        if (il2cppBase != 0) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (il2cppBase == 0) {
        g_hookStatus = -1;
        return;
    }

    std::this_thread::sleep_for(std::chrono::milliseconds(2000));

    // Resolver UnityEngine.Collider::set_enabled para NoClip
    if (!il2cppPath.empty()) {
        void* handle = dlopen(il2cppPath.c_str(), RTLD_NOLOAD);
        if (handle) {
            auto resolve_icall = (t_il2cpp_resolve_icall)dlsym(handle, "il2cpp_resolve_icall");
            if (resolve_icall) {
                fn_Collider_set_enabled = (t_Collider_set_enabled)resolve_icall("UnityEngine.Collider::set_enabled");
            }
        }
    }

#if defined(__aarch64__)
    A64HookFunction(
        reinterpret_cast<void*>(il2cppBase + RVA_PLAYER_UPDATE),
        reinterpret_cast<void*>(hook_PlayerMovement_Update),
        reinterpret_cast<void**>(&orig_PlayerMovement_Update)
    );
    A64HookFunction(
        reinterpret_cast<void*>(il2cppBase + RVA_BALDI_GET_SPEED),
        reinterpret_cast<void*>(hook_Baldi_get_Speed),
        reinterpret_cast<void**>(&orig_Baldi_get_Speed)
    );
    g_hookStatus = 1;
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    std::thread(installSafeA64Hooks).detach();
}

extern "C" JNIEXPORT jint JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_getHookStatus(JNIEnv* env, jobject) {
    return g_hookStatus;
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
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModSlider(
        JNIEnv* env, jobject, jstring featureName, jfloat value) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    std::string feat(name);
    env->ReleaseStringUTFChars(featureName, name);

    if (feat.find("Speed") != std::string::npos) g_walkSpeed = value;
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
}

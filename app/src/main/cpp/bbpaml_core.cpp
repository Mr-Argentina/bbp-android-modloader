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
static int32_t g_savedCollisionMask = -1;

// Offsets exactos de BB+ v0.14.7 (arm64-v8a)
constexpr uintptr_t RVA_PLAYER_UPDATE       = 0x1604280;
constexpr uintptr_t RVA_BALDI_GET_SPEED     = 0x15D5C2C;

constexpr uintptr_t OFF_PM_ENTITY           = 0x20;
constexpr uintptr_t OFF_PM_WALK_SPEED       = 0x9C;
constexpr uintptr_t OFF_PM_RUN_SPEED        = 0xA0;
constexpr uintptr_t OFF_PM_STAMINA          = 0xA4;
constexpr uintptr_t OFF_PM_STAMINA_MAX      = 0xB0;

constexpr uintptr_t OFF_ENTITY_COLLISION    = 0x28;

void (*orig_PlayerMovement_Update)(void* instance) = nullptr;
float (*orig_Baldi_get_Speed)(void* instance) = nullptr;

void hook_PlayerMovement_Update(void* instance) {
    if (instance != nullptr) {
        uintptr_t base = reinterpret_cast<uintptr_t>(instance);
        *reinterpret_cast<float*>(base + OFF_PM_WALK_SPEED) = g_walkSpeed;
        *reinterpret_cast<float*>(base + OFF_PM_RUN_SPEED)  = g_walkSpeed * 1.5f;

        if (g_infiniteStamina) {
            float maxStam = *reinterpret_cast<float*>(base + OFF_PM_STAMINA_MAX);
            if (maxStam <= 0.0f) maxStam = 100.0f;
            *reinterpret_cast<float*>(base + OFF_PM_STAMINA) = maxStam;
        }

        // NoClip real: poner Entity.collisionLayerMask (0x28) en 0
        void* entityPtr = *reinterpret_cast<void**>(base + OFF_PM_ENTITY);
        if (entityPtr != nullptr) {
            uintptr_t entBase = reinterpret_cast<uintptr_t>(entityPtr);
            int32_t* maskPtr = reinterpret_cast<int32_t*>(entBase + OFF_ENTITY_COLLISION);

            if (g_noClip) {
                if (*maskPtr != 0) {
                    g_savedCollisionMask = *maskPtr;
                    *maskPtr = 0;
                }
            } else {
                if (*maskPtr == 0 && g_savedCollisionMask != -1) {
                    *maskPtr = g_savedCollisionMask;
                }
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

uintptr_t findTrueLibraryBase(const char* libName) {
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) return 0;

    char line[512];
    uintptr_t baseAddr = 0;
    while (fgets(line, sizeof(line), fp)) {
        if (strstr(line, libName) && strstr(line, " 00000000 ")) {
            baseAddr = static_cast<uintptr_t>(strtoull(line, nullptr, 16));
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
    for (int i = 0; i < 60; i++) {
        il2cppBase = findTrueLibraryBase("libil2cpp.so");
        if (il2cppBase != 0) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (il2cppBase == 0) {
        g_hookStatus = -1;
        return;
    }

    std::this_thread::sleep_for(std::chrono::milliseconds(2000));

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
    LOGE("Hooks IL2CPP (Speed, Stamina, Freeze Baldi, Entity NoClip) activos.");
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

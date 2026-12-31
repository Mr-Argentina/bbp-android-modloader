#include <jni.h>
#include <string>
#include <thread>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <sys/mman.h>
#include <unistd.h>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static bool g_infiniteStamina = false;
static bool g_freezeBaldi = false;
static bool g_noClip = false;
static float g_walkSpeed = 16.0f;
static bool g_hooksInstalled = false;

// Offsets de BB+ v0.14.7 (arm64-v8a)
constexpr uintptr_t RVA_PLAYER_UPDATE   = 0x1604280;
constexpr uintptr_t RVA_BALDI_GET_SPEED = 0x15D5C2C;

constexpr uintptr_t OFF_WALK_SPEED      = 0x9C;
constexpr uintptr_t OFF_RUN_SPEED       = 0xA0;
constexpr uintptr_t OFF_STAMINA         = 0xA4;
constexpr uintptr_t OFF_STAMINA_MAX     = 0xB0;

// Trampolín ARM64 ligero (16 bytes originales + salto de regreso)
struct Arm64Hook {
    uint8_t* trampoline = nullptr;

    void* install(uintptr_t targetAddr, void* hookFunc) {
        size_t pageSize = sysconf(_SC_PAGESIZE);
        uintptr_t pageStart = targetAddr & ~(pageSize - 1);

        // Reservar memoria ejecutable para el trampolín (32 bytes)
        trampoline = static_cast<uint8_t*>(mmap(
            nullptr, pageSize,
            PROT_READ | PROT_WRITE | PROT_EXEC,
            MAP_PRIVATE | MAP_ANONYMOUS, -1, 0
        ));
        if (trampoline == MAP_FAILED) return nullptr;

        // Copiar las primeras 4 instrucciones (16 bytes) originales
        memcpy(trampoline, reinterpret_cast<void*>(targetAddr), 16);

        // Salto absoluto ARM64 desde el trampolín hacia targetAddr + 16
        uint32_t jmpBack[2] = { 0x58000050, 0xD61F0200 }; // LDR X16, #8 ; BR X16
        uintptr_t returnAddr = targetAddr + 16;
        memcpy(trampoline + 16, jmpBack, 8);
        memcpy(trampoline + 24, &returnAddr, 8);
        __builtin___clear_cache(reinterpret_cast<char*>(trampoline), reinterpret_cast<char*>(trampoline + 32));

        // Hacer escribible la página de libil2cpp.so e inyectar el salto hacia hookFunc
        if (mprotect(reinterpret_cast<void*>(pageStart), pageSize * 2, PROT_READ | PROT_WRITE | PROT_EXEC) == 0) {
            uintptr_t hookAddr = reinterpret_cast<uintptr_t>(hookFunc);
            memcpy(reinterpret_cast<void*>(targetAddr), jmpBack, 8);
            memcpy(reinterpret_cast<void*>(targetAddr + 8), &hookAddr, 8);
            __builtin___clear_cache(reinterpret_cast<char*>(targetAddr), reinterpret_cast<char*>(targetAddr + 16));
        }

        return trampoline;
    }
};

static Arm64Hook g_playerHook;
static Arm64Hook g_baldiHook;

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
    }
    if (orig_PlayerMovement_Update) {
        orig_PlayerMovement_Update(instance);
    }
}

float hook_Baldi_get_Speed(void* instance) {
    if (g_freezeBaldi) {
        return 0.0f;
    }
    if (orig_Baldi_get_Speed) {
        return orig_Baldi_get_Speed(instance);
    }
    return 0.0f;
}
uintptr_t findLibraryBase(const char* libName) {
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) return 0;

    char line[512];
    uintptr_t baseAddr = 0;
    while (fgets(line, sizeof(line), fp)) {
        if (strstr(line, libName) && strstr(line, "r-xp")) {
            baseAddr = static_cast<uintptr_t>(strtoull(line, nullptr, 16));
            break;
        }
    }
    fclose(fp);
    return baseAddr;
}

void installIl2CppHooksThread() {
    if (g_hooksInstalled) return;
    g_hooksInstalled = true;

    uintptr_t il2cppBase = 0;
    for (int i = 0; i < 60; i++) {
        il2cppBase = findLibraryBase("libil2cpp.so");
        if (il2cppBase != 0) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (il2cppBase == 0) {
        LOGI("No se encontro libil2cpp.so en memoria.");
        return;
    }

    std::this_thread::sleep_for(std::chrono::milliseconds(1500));
    LOGI("libil2cpp.so detectado en base: 0x%lx", (unsigned long)il2cppBase);

#if defined(__aarch64__)
    orig_PlayerMovement_Update = reinterpret_cast<void (*)(void*)>(
        g_playerHook.install(il2cppBase + RVA_PLAYER_UPDATE, reinterpret_cast<void*>(hook_PlayerMovement_Update))
    );
    orig_Baldi_get_Speed = reinterpret_cast<float (*)(void*)>(
        g_baldiHook.install(il2cppBase + RVA_BALDI_GET_SPEED, reinterpret_cast<void*>(hook_Baldi_get_Speed))
    );
    LOGI("Hooks nativos ARM64 instalados con exito.");
#endif
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    std::thread(installIl2CppHooksThread).detach();
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModToggle(
        JNIEnv* env, jobject, jstring featureName, jboolean enabled) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    std::string feat(name);
    env->ReleaseStringUTFChars(featureName, name);

    if (feat.find("Stamina") != std::string::npos) {
        g_infiniteStamina = enabled;
    } else if (feat.find("Baldi") != std::string::npos) {
        g_freezeBaldi = enabled;
    } else if (feat.find("NoClip") != std::string::npos) {
        g_noClip = enabled;
    }
    LOGI("Toggle [%s] -> %s", feat.c_str(), enabled ? "ON" : "OFF");
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_onModSlider(
        JNIEnv* env, jobject, jstring featureName, jfloat value) {
    const char* name = env->GetStringUTFChars(featureName, nullptr);
    std::string feat(name);
    env->ReleaseStringUTFChars(featureName, name);

    if (feat.find("Speed") != std::string::npos) {
        g_walkSpeed = value;
    }
    LOGI("Slider [%s] -> %.2f", feat.c_str(), value);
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
    LOGI("Action [%s] ejecutada", act.c_str());
}

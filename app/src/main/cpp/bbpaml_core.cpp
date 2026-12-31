#include <jni.h>
#include <string>
#include <thread>
#include <chrono>
#include <dlfcn.h>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static bool g_infiniteStamina = false;
static bool g_freezeBaldi = false;
static bool g_noClip = false;
static float g_walkSpeed = 16.0f;
static bool g_hooksInstalled = false;

// Offsets de campos de PlayerMovement (v0.14.7)
constexpr uintptr_t OFF_WALK_SPEED  = 0x9C;
constexpr uintptr_t OFF_RUN_SPEED   = 0xA0;
constexpr uintptr_t OFF_STAMINA     = 0xA4;
constexpr uintptr_t OFF_STAMINA_MAX = 0xB0;

// Estructura mínima de MethodInfo en Unity IL2CPP (el primer puntero es methodPointer)
struct Il2CppMethodInfo {
    void* methodPointer;
};

// Tipos de funciones exportadas por libil2cpp.so
typedef void* (*t_il2cpp_domain_get)();
typedef void** (*t_il2cpp_domain_get_assemblies)(void* domain, size_t* size);
typedef void* (*t_il2cpp_assembly_get_image)(void* assembly);
typedef void* (*t_il2cpp_class_from_name)(void* image, const char* namespaze, const char* name);
typedef Il2CppMethodInfo* (*t_il2cpp_class_get_method_from_name)(void* klass, const char* name, int argsCount);

void (*orig_PlayerMovement_Update)(void* instance, void* method) = nullptr;
float (*orig_Baldi_get_Speed)(void* instance, void* method) = nullptr;

void hook_PlayerMovement_Update(void* instance, void* method) {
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
        orig_PlayerMovement_Update(instance, method);
    }
}

float hook_Baldi_get_Speed(void* instance, void* method) {
    if (g_freezeBaldi) {
        return 0.0f;
    }
    if (orig_Baldi_get_Speed) {
        return orig_Baldi_get_Speed(instance, method);
    }
    return 0.0f;
}
void installIl2CppSafeHooksThread() {
    if (g_hooksInstalled) return;
    g_hooksInstalled = true;

    void* il2cppHandle = nullptr;
    for (int i = 0; i < 60; i++) {
        il2cppHandle = dlopen("libil2cpp.so", RTLD_NOLOAD);
        if (il2cppHandle != nullptr) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (!il2cppHandle) {
        LOGI("No se encontro libil2cpp.so cargado.");
        return;
    }

    // Esperar a que Unity termine de inicializar el dominio de IL2CPP
    std::this_thread::sleep_for(std::chrono::milliseconds(2500));

    auto il2cpp_domain_get = (t_il2cpp_domain_get)dlsym(il2cppHandle, "il2cpp_domain_get");
    auto il2cpp_domain_get_assemblies = (t_il2cpp_domain_get_assemblies)dlsym(il2cppHandle, "il2cpp_domain_get_assemblies");
    auto il2cpp_assembly_get_image = (t_il2cpp_assembly_get_image)dlsym(il2cppHandle, "il2cpp_assembly_get_image");
    auto il2cpp_class_from_name = (t_il2cpp_class_from_name)dlsym(il2cppHandle, "il2cpp_class_from_name");
    auto il2cpp_class_get_method_from_name = (t_il2cpp_class_get_method_from_name)dlsym(il2cppHandle, "il2cpp_class_get_method_from_name");

    if (!il2cpp_domain_get || !il2cpp_domain_get_assemblies || !il2cpp_assembly_get_image ||
        !il2cpp_class_from_name || !il2cpp_class_get_method_from_name) {
        LOGI("Faltan simbolos exportados de IL2CPP.");
        return;
    }

    void* domain = il2cpp_domain_get();
    if (!domain) return;

    size_t assemblyCount = 0;
    void** assemblies = il2cpp_domain_get_assemblies(domain, &assemblyCount);

    void* playerClass = nullptr;
    void* baldiClass = nullptr;

    for (size_t i = 0; i < assemblyCount; i++) {
        void* image = il2cpp_assembly_get_image(assemblies[i]);
        if (!image) continue;
        if (!playerClass) playerClass = il2cpp_class_from_name(image, "", "PlayerMovement");
        if (!baldiClass) baldiClass = il2cpp_class_from_name(image, "", "Baldi");
    }

    if (playerClass) {
        Il2CppMethodInfo* updateMethod = il2cpp_class_get_method_from_name(playerClass, "Update", 0);
        if (updateMethod && updateMethod->methodPointer) {
            orig_PlayerMovement_Update = reinterpret_cast<void (*)(void*, void*)>(updateMethod->methodPointer);
            updateMethod->methodPointer = reinterpret_cast<void*>(hook_PlayerMovement_Update);
            LOGI("PlayerMovement.Update enganchado limpiamente.");
        }
    }

    if (baldiClass) {
        Il2CppMethodInfo* speedMethod = il2cpp_class_get_method_from_name(baldiClass, "get_Speed", 0);
        if (speedMethod && speedMethod->methodPointer) {
            orig_Baldi_get_Speed = reinterpret_cast<float (*)(void*, void*)>(speedMethod->methodPointer);
            speedMethod->methodPointer = reinterpret_cast<void*>(hook_Baldi_get_Speed);
            LOGI("Baldi.get_Speed enganchado limpiamente.");
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    std::thread(installIl2CppSafeHooksThread).detach();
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

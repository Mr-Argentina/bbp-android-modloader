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

static size_t off_walkSpeed = 0;
static size_t off_runSpeed = 0;
static size_t off_stamina = 0;
static size_t off_staminaMax = 0;

struct Il2CppMethodInfo {
    void* methodPointer;
};

typedef void* (*t_il2cpp_domain_get)();
typedef void** (*t_il2cpp_domain_get_assemblies)(void* domain, size_t* size);
typedef void* (*t_il2cpp_assembly_get_image)(void* assembly);
typedef void* (*t_il2cpp_class_from_name)(void* image, const char* namespaze, const char* name);
typedef void* (*t_il2cpp_class_get_field_from_name)(void* klass, const char* name);
typedef size_t (*t_il2cpp_field_get_offset)(void* field);
typedef Il2CppMethodInfo* (*t_il2cpp_class_get_method_from_name)(void* klass, const char* name, int argsCount);

void (*orig_StaminaUpdate)(void* instance, float unmodifiedSpeed, void* method) = nullptr;
float (*orig_Baldi_get_Speed)(void* instance, void* method) = nullptr;

void hook_StaminaUpdate(void* instance, float unmodifiedSpeed, void* method) {
    if (instance != nullptr) {
        uintptr_t base = reinterpret_cast<uintptr_t>(instance);
        if (off_walkSpeed > 0) *reinterpret_cast<float*>(base + off_walkSpeed) = g_walkSpeed;
        if (off_runSpeed > 0)  *reinterpret_cast<float*>(base + off_runSpeed)  = g_walkSpeed * 1.5f;

        if (g_infiniteStamina && off_stamina > 0) {
            float maxStam = (off_staminaMax > 0) ? *reinterpret_cast<float*>(base + off_staminaMax) : 100.0f;
            if (maxStam <= 0.0f) maxStam = 100.0f;
            *reinterpret_cast<float*>(base + off_stamina) = maxStam;
        }
    }
    if (orig_StaminaUpdate) {
        orig_StaminaUpdate(instance, unmodifiedSpeed, method);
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
    if (!il2cppHandle) return;

    std::this_thread::sleep_for(std::chrono::milliseconds(3000));

    auto il2cpp_domain_get = (t_il2cpp_domain_get)dlsym(il2cppHandle, "il2cpp_domain_get");
    auto il2cpp_domain_get_assemblies = (t_il2cpp_domain_get_assemblies)dlsym(il2cppHandle, "il2cpp_domain_get_assemblies");
    auto il2cpp_assembly_get_image = (t_il2cpp_assembly_get_image)dlsym(il2cppHandle, "il2cpp_assembly_get_image");
    auto il2cpp_class_from_name = (t_il2cpp_class_from_name)dlsym(il2cppHandle, "il2cpp_class_from_name");
    auto il2cpp_class_get_field_from_name = (t_il2cpp_class_get_field_from_name)dlsym(il2cppHandle, "il2cpp_class_get_field_from_name");
    auto il2cpp_field_get_offset = (t_il2cpp_field_get_offset)dlsym(il2cppHandle, "il2cpp_field_get_offset");
    auto il2cpp_class_get_method_from_name = (t_il2cpp_class_get_method_from_name)dlsym(il2cppHandle, "il2cpp_class_get_method_from_name");

    if (!il2cpp_domain_get || !il2cpp_class_from_name || !il2cpp_class_get_method_from_name) return;

    void* domain = il2cpp_domain_get();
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

    if (playerClass && il2cpp_class_get_field_from_name && il2cpp_field_get_offset) {
        void* fWalk = il2cpp_class_get_field_from_name(playerClass, "walkSpeed");
        void* fRun  = il2cpp_class_get_field_from_name(playerClass, "runSpeed");
        void* fStam = il2cpp_class_get_field_from_name(playerClass, "stamina");
        void* fMax  = il2cpp_class_get_field_from_name(playerClass, "staminaMax");

        if (fWalk) off_walkSpeed  = il2cpp_field_get_offset(fWalk);
        if (fRun)  off_runSpeed   = il2cpp_field_get_offset(fRun);
        if (fStam) off_stamina    = il2cpp_field_get_offset(fStam);
        if (fMax)  off_staminaMax = il2cpp_field_get_offset(fMax);

        LOGI("Offsets PlayerMovement -> walk:0x%zx run:0x%zx stam:0x%zx", off_walkSpeed, off_runSpeed, off_stamina);

        Il2CppMethodInfo* stamMethod = il2cpp_class_get_method_from_name(playerClass, "StaminaUpdate", 1);
        if (stamMethod && stamMethod->methodPointer) {
            orig_StaminaUpdate = reinterpret_cast<void (*)(void*, float, void*)>(stamMethod->methodPointer);
            stamMethod->methodPointer = reinterpret_cast<void*>(hook_StaminaUpdate);
            LOGI("PlayerMovement.StaminaUpdate enganchado con exito.");
        }
    }

    if (baldiClass) {
        Il2CppMethodInfo* speedMethod = il2cpp_class_get_method_from_name(baldiClass, "get_Speed", 0);
        if (speedMethod && speedMethod->methodPointer) {
            orig_Baldi_get_Speed = reinterpret_cast<float (*)(void*, void*)>(speedMethod->methodPointer);
            speedMethod->methodPointer = reinterpret_cast<void*>(hook_Baldi_get_Speed);
            LOGI("Baldi.get_Speed enganchado con exito.");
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

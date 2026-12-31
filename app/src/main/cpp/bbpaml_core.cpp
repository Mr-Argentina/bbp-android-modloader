#include <jni.h>
#include <string>
#include <thread>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <dlfcn.h>
#include <android/log.h>

#define LOG_TAG "BBPAML_Core"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static bool g_infiniteStamina = false;
static bool g_freezeBaldi = false;
static bool g_noClip = false;
static float g_walkSpeed = 16.0f;
static bool g_threadRunning = false;
static std::string g_nativeLibPath;

// Tipos del API oficial de Unity IL2CPP
typedef void* (*t_il2cpp_domain_get)();
typedef void** (*t_il2cpp_domain_get_assemblies)(void* domain, size_t* size);
typedef void* (*t_il2cpp_assembly_get_image)(void* assembly);
typedef void* (*t_il2cpp_class_from_name)(void* image, const char* namespaze, const char* name);
typedef void* (*t_il2cpp_class_get_type)(void* klass);
typedef void* (*t_il2cpp_type_get_object)(void* type);
typedef void* (*t_il2cpp_class_get_field_from_name)(void* klass, const char* name);
typedef size_t (*t_il2cpp_field_get_offset)(void* field);
typedef void* (*t_il2cpp_class_get_method_from_name)(void* klass, const char* name, int argsCount);
typedef void* (*t_il2cpp_runtime_invoke)(void* method, void* obj, void** params, void** exc);
typedef void* (*t_il2cpp_thread_attach)(void* domain);

std::string findIl2CppFullPath() {
    FILE* fp = fopen("/proc/self/maps", "r");
    if (!fp) return "";
    char line[512];
    std::string foundPath = "";
    while (fgets(line, sizeof(line), fp)) {
        char* pathStart = strstr(line, "/");
        if (pathStart && strstr(pathStart, "libil2cpp.so")) {
            char* newline = strchr(pathStart, '\n');
            if (newline) *newline = '\0';
            foundPath = pathStart;
            break;
        }
    }
    fclose(fp);
    return foundPath;
}
void il2cppMemoryLoop() {
    if (g_threadRunning) return;
    g_threadRunning = true;

    LOGE("Hilo nativo iniciado. Buscando libil2cpp.so en /proc/self/maps...");

    std::string il2cppPath = "";
    for (int i = 0; i < 60; i++) {
        il2cppPath = findIl2CppFullPath();
        if (!il2cppPath.empty()) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (il2cppPath.empty()) {
        LOGE("ERROR: No se encontro libil2cpp.so en /proc/self/maps");
        return;
    }

    LOGE("libil2cpp.so encontrado en: %s", il2cppPath.c_str());
    std::this_thread::sleep_for(std::chrono::milliseconds(3000));

    void* handle = dlopen(il2cppPath.c_str(), RTLD_NOLOAD);
    if (!handle) handle = dlopen(il2cppPath.c_str(), RTLD_LAZY);
    if (!handle) {
        LOGE("ERROR: dlopen fallo: %s", dlerror());
        return;
    }

    auto il2cpp_domain_get = (t_il2cpp_domain_get)dlsym(handle, "il2cpp_domain_get");
    auto il2cpp_domain_get_assemblies = (t_il2cpp_domain_get_assemblies)dlsym(handle, "il2cpp_domain_get_assemblies");
    auto il2cpp_assembly_get_image = (t_il2cpp_assembly_get_image)dlsym(handle, "il2cpp_assembly_get_image");
    auto il2cpp_class_from_name = (t_il2cpp_class_from_name)dlsym(handle, "il2cpp_class_from_name");
    auto il2cpp_class_get_type = (t_il2cpp_class_get_type)dlsym(handle, "il2cpp_class_get_type");
    auto il2cpp_type_get_object = (t_il2cpp_type_get_object)dlsym(handle, "il2cpp_type_get_object");
    auto il2cpp_class_get_field_from_name = (t_il2cpp_class_get_field_from_name)dlsym(handle, "il2cpp_class_get_field_from_name");
    auto il2cpp_field_get_offset = (t_il2cpp_field_get_offset)dlsym(handle, "il2cpp_field_get_offset");
    auto il2cpp_class_get_method_from_name = (t_il2cpp_class_get_method_from_name)dlsym(handle, "il2cpp_class_get_method_from_name");
    auto il2cpp_runtime_invoke = (t_il2cpp_runtime_invoke)dlsym(handle, "il2cpp_runtime_invoke");
    auto il2cpp_thread_attach = (t_il2cpp_thread_attach)dlsym(handle, "il2cpp_thread_attach");

    if (!il2cpp_domain_get || !il2cpp_thread_attach || !il2cpp_runtime_invoke) {
        LOGE("ERROR: Faltan simbolos IL2CPP.");
        return;
    }

    void* domain = il2cpp_domain_get();
    il2cpp_thread_attach(domain);

    size_t assemblyCount = 0;
    void** assemblies = il2cpp_domain_get_assemblies(domain, &assemblyCount);

    void* playerClass = nullptr;
    void* unityObjClass = nullptr;

    for (size_t i = 0; i < assemblyCount; i++) {
        void* image = il2cpp_assembly_get_image(assemblies[i]);
        if (!image) continue;
        if (!playerClass) playerClass = il2cpp_class_from_name(image, "", "PlayerMovement");
        if (!unityObjClass) unityObjClass = il2cpp_class_from_name(image, "UnityEngine", "Object");
    }

    if (!playerClass || !unityObjClass) {
        LOGE("ERROR: No se encontro PlayerMovement o UnityEngine.Object");
        return;
    }

    size_t off_walkSpeed = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "walkSpeed"));
    size_t off_runSpeed  = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "runSpeed"));
    size_t off_stamina   = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "stamina"));
    size_t off_stamMax   = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "staminaMax"));

    void* findObjMethod = il2cpp_class_get_method_from_name(unityObjClass, "FindObjectOfType", 1);
    void* playerTypeObj = il2cpp_type_get_object(il2cpp_class_get_type(playerClass));

    LOGE("IL2CPP conectado! Offsets -> walk:0x%zx run:0x%zx stam:0x%zx", off_walkSpeed, off_runSpeed, off_stamina);

    // Bucle en tiempo real mientras la partida este activa
    while (true) {
        std::this_thread::sleep_for(std::chrono::milliseconds(100));
        if (!findObjMethod || !playerTypeObj) continue;

        void* args[1] = { playerTypeObj };
        void* exc = nullptr;
        void* playerInstance = il2cpp_runtime_invoke(findObjMethod, nullptr, args, &exc);

        if (playerInstance != nullptr && exc == nullptr) {
            uintptr_t base = reinterpret_cast<uintptr_t>(playerInstance);
            *reinterpret_cast<float*>(base + off_walkSpeed) = g_walkSpeed;
            *reinterpret_cast<float*>(base + off_runSpeed)  = g_walkSpeed * 1.5f;

            if (g_infiniteStamina) {
                float maxStam = *reinterpret_cast<float*>(base + off_stamMax);
                if (maxStam <= 0.0f) maxStam = 100.0f;
                *reinterpret_cast<float*>(base + off_stamina) = maxStam;
            }
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    std::thread(il2cppMemoryLoop).detach();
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
    LOGE("Toggle [%s] -> %s", feat.c_str(), enabled ? "ON" : "OFF");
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

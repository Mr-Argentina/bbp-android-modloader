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
static bool g_initStarted = false;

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
typedef void* (*t_il2cpp_resolve_icall)(const char* name);

// Variables cacheadas de IL2CPP
static t_il2cpp_runtime_invoke fn_runtime_invoke = nullptr;
static void* m_FindObjectOfType = nullptr;
static void* t_PlayerMovement = nullptr;
static void* t_Baldi = nullptr;

static size_t off_walkSpeed = 0;
static size_t off_runSpeed = 0;
static size_t off_stamina = 0;
static size_t off_stamMax = 0;

static void* g_cachedPlayer = nullptr;
static int g_frameCounter = 0;

// Esta funcion corre SIEMPRE en el hilo principal de Unity
void onUnityMainThreadTick() {
    if (!fn_runtime_invoke || !m_FindObjectOfType || !t_PlayerMovement) return;

    g_frameCounter++;
    // Refrescar referencia del jugador cada 60 ticks (~1 segundo)
    if (g_frameCounter >= 60 || g_cachedPlayer == nullptr) {
        g_frameCounter = 0;
        void* args[1] = { t_PlayerMovement };
        void* exc = nullptr;
        void* found = fn_runtime_invoke(m_FindObjectOfType, nullptr, args, &exc);
        g_cachedPlayer = (exc == nullptr) ? found : nullptr;
    }

    if (g_cachedPlayer != nullptr) {
        uintptr_t base = reinterpret_cast<uintptr_t>(g_cachedPlayer);
        if (off_walkSpeed > 0) *reinterpret_cast<float*>(base + off_walkSpeed) = g_walkSpeed;
        if (off_runSpeed > 0)  *reinterpret_cast<float*>(base + off_runSpeed)  = g_walkSpeed * 1.5f;

        if (g_infiniteStamina && off_stamina > 0) {
            float maxStam = (off_stamMax > 0) ? *reinterpret_cast<float*>(base + off_stamMax) : 100.0f;
            if (maxStam <= 0.0f) maxStam = 100.0f;
            *reinterpret_cast<float*>(base + off_stamina) = maxStam;
        }
    }
}
// Hook ligero en UnityEngine.Time::get_deltaTime (sin trampolin ni instrucciones relativas)
typedef float (*t_get_deltaTime)();
static t_get_deltaTime orig_get_deltaTime = nullptr;

float hook_get_deltaTime() {
    onUnityMainThreadTick();
    return orig_get_deltaTime ? orig_get_deltaTime() : 0.016f;
}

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

void setupSafeMainThreadHook() {
    if (g_initStarted) return;
    g_initStarted = true;

    std::string il2cppPath = "";
    for (int i = 0; i < 60; i++) {
        il2cppPath = findIl2CppFullPath();
        if (!il2cppPath.empty()) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }
    if (il2cppPath.empty()) return;

    std::this_thread::sleep_for(std::chrono::milliseconds(3000));

    void* handle = dlopen(il2cppPath.c_str(), RTLD_NOLOAD);
    if (!handle) handle = dlopen(il2cppPath.c_str(), RTLD_LAZY);
    if (!handle) return;

    auto il2cpp_domain_get = (t_il2cpp_domain_get)dlsym(handle, "il2cpp_domain_get");
    auto il2cpp_domain_get_assemblies = (t_il2cpp_domain_get_assemblies)dlsym(handle, "il2cpp_domain_get_assemblies");
    auto il2cpp_assembly_get_image = (t_il2cpp_assembly_get_image)dlsym(handle, "il2cpp_assembly_get_image");
    auto il2cpp_class_from_name = (t_il2cpp_class_from_name)dlsym(handle, "il2cpp_class_from_name");
    auto il2cpp_class_get_type = (t_il2cpp_class_get_type)dlsym(handle, "il2cpp_class_get_type");
    auto il2cpp_type_get_object = (t_il2cpp_type_get_object)dlsym(handle, "il2cpp_type_get_object");
    auto il2cpp_class_get_field_from_name = (t_il2cpp_class_get_field_from_name)dlsym(handle, "il2cpp_class_get_field_from_name");
    auto il2cpp_field_get_offset = (t_il2cpp_field_get_offset)dlsym(handle, "il2cpp_field_get_offset");
    auto il2cpp_class_get_method_from_name = (t_il2cpp_class_get_method_from_name)dlsym(handle, "il2cpp_class_get_method_from_name");
    auto il2cpp_resolve_icall = (t_il2cpp_resolve_icall)dlsym(handle, "il2cpp_resolve_icall");
    fn_runtime_invoke = (t_il2cpp_runtime_invoke)dlsym(handle, "il2cpp_runtime_invoke");

    if (!il2cpp_domain_get || !fn_runtime_invoke || !il2cpp_resolve_icall) return;

    void* domain = il2cpp_domain_get();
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

    if (playerClass && unityObjClass) {
        off_walkSpeed = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "walkSpeed"));
        off_runSpeed  = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "runSpeed"));
        off_stamina   = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "stamina"));
        off_stamMax   = il2cpp_field_get_offset(il2cpp_class_get_field_from_name(playerClass, "staminaMax"));

        m_FindObjectOfType = il2cpp_class_get_method_from_name(unityObjClass, "FindObjectOfType", 1);
        t_PlayerMovement = il2cpp_type_get_object(il2cpp_class_get_type(playerClass));

        // Obtener el icall de Time::get_deltaTime y enlazarlo via MethodInfo de UnityEngine.Time
        void* timeClass = nullptr;
        for (size_t i = 0; i < assemblyCount; i++) {
            void* image = il2cpp_assembly_get_image(assemblies[i]);
            if (image && !timeClass) timeClass = il2cpp_class_from_name(image, "UnityEngine", "Time");
        }
        if (timeClass) {
            void** deltaMethod = (void**)il2cpp_class_get_method_from_name(timeClass, "get_deltaTime", 0);
            if (deltaMethod && *deltaMethod) {
                orig_get_deltaTime = (t_get_deltaTime)(*deltaMethod);
                *deltaMethod = (void*)hook_get_deltaTime;
                LOGE("Hook seguro en Time.get_deltaTime activado en el hilo principal.");
            }
        }
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_mrargentina_bbpmodload_NativeBridge_initLoader(
        JNIEnv* env, jobject, jstring modsPath, jstring savesPath) {
    std::thread(setupSafeMainThreadHook).detach();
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

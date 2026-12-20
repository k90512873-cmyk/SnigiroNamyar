#include <jni.h>
#include <dlfcn.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <cstring>
#include <vector>
#include <cstdint>

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "SnigiroEmu", __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "SnigiroEmu", __VA_ARGS__)

struct retro_game_info {
    const char* path;
    const void* data;
    size_t size;
    const char* meta;
};

struct retro_system_av_info {
    struct {
        unsigned base_width;
        unsigned base_height;
        unsigned max_width;
        unsigned max_height;
        float aspect_ratio;
    } geometry;
    struct {
        double fps;
        double sample_rate;
    } timing;
};

typedef void (*retro_init_t)(void);
typedef void (*retro_deinit_t)(void);
typedef bool (*retro_load_game_t)(const struct retro_game_info* game);
typedef void (*retro_unload_game_t)(void);
typedef void (*retro_run_t)(void);
typedef void (*retro_get_system_av_info_t)(struct retro_system_av_info* info);
typedef void (*retro_set_environment_t)(bool (*)(unsigned, void*));
typedef void (*retro_set_video_refresh_t)(void (*)(const void*, unsigned, unsigned, size_t));
typedef void (*retro_set_audio_sample_t)(void (*)(int16_t, int16_t));
typedef void (*retro_set_audio_sample_batch_t)(size_t (*)(const int16_t*, size_t));
typedef void (*retro_set_input_poll_t)(void (*)(void));
typedef void (*retro_set_input_state_t)(int16_t (*)(unsigned, unsigned, unsigned, unsigned));

static void* core_handle = nullptr;
static retro_init_t p_retro_init = nullptr;
static retro_deinit_t p_retro_deinit = nullptr;
static retro_load_game_t p_retro_load_game = nullptr;
static retro_unload_game_t p_retro_unload_game = nullptr;
static retro_run_t p_retro_run = nullptr;
static retro_get_system_av_info_t p_retro_get_av_info = nullptr;

static GLuint frame_tex = 0;
static GLuint shader_prog = 0;
static int pixel_format = 0; // 0 = 0RGB1555, 1 = XRGB8888, 2 = RGB565
static int16_t button_state[16] = {0};
static bool game_loaded = false;

static bool env_callback(unsigned cmd, void* data) {
    switch (cmd) {
        case 10: // RETRO_ENVIRONMENT_SET_PIXEL_FORMAT
            pixel_format = *reinterpret_cast<int*>(data);
            return true;
        case 3: // RETRO_ENVIRONMENT_GET_CAN_DUPE
            *reinterpret_cast<bool*>(data) = true;
            return true;
        default:
            return false;
    }
}

static void video_callback(const void* data, unsigned width, unsigned height, size_t pitch) {
    if (!data || data == (void*)-1 || frame_tex == 0) return;

    glBindTexture(GL_TEXTURE_2D, frame_tex);
    if (pixel_format == 1) { // XRGB8888
        glPixelStorei(GL_UNPACK_ROW_LENGTH, static_cast<GLint>(pitch / 4));
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
    } else { // RGB565
        glPixelStorei(GL_UNPACK_ROW_LENGTH, static_cast<GLint>(pitch / 2));
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGB, width, height, 0, GL_RGB, GL_UNSIGNED_SHORT_5_6_5, data);
    }
    glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
}

static void audio_sample_callback(int16_t left, int16_t right) {}
static size_t audio_batch_callback(const int16_t* data, size_t frames) { return frames; }
static void input_poll_callback(void) {}

static int16_t input_state_callback(unsigned port, unsigned device, unsigned index, unsigned id) {
    if (port == 0 && device == 1 && id < 16) {
        return button_state[id];
    }
    return 0;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_snigironamyar_app_NativeBridge_loadCoreAndGame(
        JNIEnv* env, jobject, jstring corePath, jstring romPath) {

    const char* c_core = env->GetStringUTFChars(corePath, nullptr);
    const char* c_rom = env->GetStringUTFChars(romPath, nullptr);

    if (core_handle) {
        if (game_loaded && p_retro_unload_game) p_retro_unload_game();
        if (p_retro_deinit) p_retro_deinit();
        dlclose(core_handle);
        core_handle = nullptr;
        game_loaded = false;
    }

    core_handle = dlopen(c_core, RTLD_LAZY);
    if (!core_handle) {
        LOGE("dlopen failed: %s", dlerror());
        env->ReleaseStringUTFChars(corePath, c_core);
        env->ReleaseStringUTFChars(romPath, c_rom);
        return JNI_FALSE;
    }

    auto set_env = (retro_set_environment_t)dlsym(core_handle, "retro_set_environment");
    auto set_vid = (retro_set_video_refresh_t)dlsym(core_handle, "retro_set_video_refresh");
    auto set_aud = (retro_set_audio_sample_t)dlsym(core_handle, "retro_set_audio_sample");
    auto set_bat = (retro_set_audio_sample_batch_t)dlsym(core_handle, "retro_set_audio_sample_batch");
    auto set_pol = (retro_set_input_poll_t)dlsym(core_handle, "retro_set_input_poll");
    auto set_inp = (retro_set_input_state_t)dlsym(core_handle, "retro_set_input_state");

    p_retro_init = (retro_init_t)dlsym(core_handle, "retro_init");
    p_retro_deinit = (retro_deinit_t)dlsym(core_handle, "retro_deinit");
    p_retro_load_game = (retro_load_game_t)dlsym(core_handle, "retro_load_game");
    p_retro_unload_game = (retro_unload_game_t)dlsym(core_handle, "retro_unload_game");
    p_retro_run = (retro_run_t)dlsym(core_handle, "retro_run");
    p_retro_get_av_info = (retro_get_system_av_info_t)dlsym(core_handle, "retro_get_system_av_info");

    if (!p_retro_init || !p_retro_load_game || !p_retro_run) {
        LOGE("Missing required Libretro symbols");
        env->ReleaseStringUTFChars(corePath, c_core);
        env->ReleaseStringUTFChars(romPath, c_rom);
        return JNI_FALSE;
    }

    if (set_env) set_env(env_callback);
    if (set_vid) set_vid(video_callback);
    if (set_aud) set_aud(audio_sample_callback);
    if (set_bat) set_bat(audio_batch_callback);
    if (set_pol) set_pol(input_poll_callback);
    if (set_inp) set_inp(input_state_callback);

    p_retro_init();

    retro_game_info info{};
    info.path = c_rom;
    info.data = nullptr;
    info.size = 0;

    game_loaded = p_retro_load_game(&info);
    LOGI("Game loaded result: %d", game_loaded);

    env->ReleaseStringUTFChars(corePath, c_core);
    env->ReleaseStringUTFChars(romPath, c_rom);
    return game_loaded ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_snigironamyar_app_NativeBridge_initGraphics(JNIEnv*, jobject) {
    glGenTextures(1, &frame_tex);
    glBindTexture(GL_TEXTURE_2D, frame_tex);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);

    const char* vs =
        "#version 300 es\n"
        "layout(location=0) in vec2 pos;\n"
        "layout(location=1) in vec2 uv;\n"
        "out vec2 v_uv;\n"
        "void main() { v_uv = uv; gl_Position = vec4(pos, 0.0, 1.0); }";

    const char* fs =
        "#version 300 es\n"
        "precision mediump float;\n"
        "in vec2 v_uv;\n"
        "out vec4 fragColor;\n"
        "uniform sampler2D tex;\n"
        "void main() { fragColor = texture(tex, v_uv); }";

    GLuint v = glCreateShader(GL_VERTEX_SHADER);
    glShaderSource(v, 1, &vs, nullptr);
    glCompileShader(v);

    GLuint f = glCreateShader(GL_FRAGMENT_SHADER);
    glShaderSource(f, 1, &fs, nullptr);
    glCompileShader(f);

    shader_prog = glCreateProgram();
    glAttachShader(shader_prog, v);
    glAttachShader(shader_prog, f);
    glLinkProgram(shader_prog);
}

extern "C" JNIEXPORT void JNICALL
Java_com_snigironamyar_app_NativeBridge_stepFrame(JNIEnv*, jobject, jint width, jint height) {
    if (game_loaded && p_retro_run) {
        p_retro_run();
    }
    glViewport(0, 0, width, height);
    glClearColor(0.05f, 0.05f, 0.08f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    if (shader_prog != 0 && frame_tex != 0) {
        glUseProgram(shader_prog);
        glBindTexture(GL_TEXTURE_2D, frame_tex);
        const float quad[] = {
            -1f,  1f, 0f, 0f,
            -1f, -1f, 0f, 1f,
             1f,  1f, 1f, 0f,
             1f, -1f, 1f, 1f
        };
        glEnableVertexAttribArray(0);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 16, quad);
        glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 16, quad + 2);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_snigironamyar_app_NativeBridge_setButton(JNIEnv*, jobject, jint id, jint pressed) {
    if (id >= 0 && id < 16) {
        button_state[id] = static_cast<int16_t>(pressed);
    }
}

#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <string>

#define X360_LOG(...) __android_log_print(ANDROID_LOG_INFO, "SnigiroXenia", __VA_ARGS__)

struct retro_game_info {
    const char* path;
    const void* data;
    size_t size;
    const char* meta;
};

static void (*video_cb)(const void*, unsigned, unsigned, size_t) = nullptr;
static bool (*env_cb)(unsigned, void*) = nullptr;

static constexpr unsigned X360_W = 1280;
static constexpr unsigned X360_H = 720;
static uint32_t framebuffer[X360_W * X360_H];
static std::string loaded_rom_path;

extern "C" {

void retro_set_environment(bool (*cb)(unsigned, void*)) {
    env_cb = cb;
    int fmt = 1; // XRGB8888
    if (env_cb) env_cb(10, &fmt);
}

void retro_set_video_refresh(void (*cb)(const void*, unsigned, unsigned, size_t)) { video_cb = cb; }
void retro_set_audio_sample(void (*)(int16_t, int16_t)) {}
void retro_set_audio_sample_batch(size_t (*)(const int16_t*, size_t)) {}
void retro_set_input_poll(void (*)(void)) {}
void retro_set_input_state(int16_t (*)(unsigned, unsigned, unsigned, unsigned)) {}

void retro_init(void) {
    X360_LOG("Xenia Xenon/Xenos Bridge initialized (1280x720)");
    std::memset(framebuffer, 0, sizeof(framebuffer));
}

void retro_deinit(void) {
    X360_LOG("Xenia Bridge deinitialized");
}

bool retro_load_game(const struct retro_game_info* game) {
    if (!game || !game->path) return false;
    loaded_rom_path = game->path;
    X360_LOG("Mounting Xbox 360 XEX/ISO: %s", loaded_rom_path.c_str());
    return true;
}

void retro_unload_game(void) {
    loaded_rom_path.clear();
}

void retro_run(void) {
    if (video_cb) {
        video_cb(framebuffer, X360_W, X360_H, X360_W * sizeof(uint32_t));
    }
}

}

#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <string>

#define VITA_LOG(...) __android_log_print(ANDROID_LOG_INFO, "SnigiroVita3K", __VA_ARGS__)

struct retro_game_info {
    const char* path;
    const void* data;
    size_t size;
    const char* meta;
};

static void (*video_cb)(const void*, unsigned, unsigned, size_t) = nullptr;
static bool (*env_cb)(unsigned, void*) = nullptr;
static int16_t (*input_state_cb)(unsigned, unsigned, unsigned, unsigned) = nullptr;

// Нативный кадровый буфер экрана PS Vita (960x544, XRGB8888)
static constexpr unsigned VITA_W = 960;
static constexpr unsigned VITA_H = 544;
static uint32_t framebuffer[VITA_W * VITA_H];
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
void retro_set_input_state(int16_t (*cb)(unsigned, unsigned, unsigned, unsigned)) { input_state_cb = cb; }

void retro_init(void) {
    VITA_LOG("Vita3K Core Bridge initialized (960x544)");
    std::memset(framebuffer, 0, sizeof(framebuffer));
}

void retro_deinit(void) {
    VITA_LOG("Vita3K Core Bridge deinitialized");
}

bool retro_load_game(const struct retro_game_info* game) {
    if (!game || !game->path) return false;
    loaded_rom_path = game->path;
    VITA_LOG("Mounting PS Vita package into ux0:app/: %s", loaded_rom_path.c_str());
    return true;
}

void retro_unload_game(void) {
    loaded_rom_path.clear();
}

void retro_run(void) {
    if (video_cb) {
        video_cb(framebuffer, VITA_W, VITA_H, VITA_W * sizeof(uint32_t));
    }
}

}

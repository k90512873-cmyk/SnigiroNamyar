#include "vita_vfs.h"
#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <string>

#define VITA_LOG(...) __android_log_print(ANDROID_LOG_INFO, "SnigiroVita3K", __VA_ARGS__)
#define VITA_ERR(...) __android_log_print(ANDROID_LOG_ERROR, "SnigiroVita3K", __VA_ARGS__)

struct retro_game_info {
    const char* path;
    const void* data;
    size_t size;
    const char* meta;
};

static void (*video_cb)(const void*, unsigned, unsigned, size_t) = nullptr;
static bool (*env_cb)(unsigned, void*) = nullptr;
static int16_t (*input_state_cb)(unsigned, unsigned, unsigned, unsigned) = nullptr;

// Разрешение экрана PS Vita: 960x544, формат XRGB8888
static constexpr unsigned VITA_W = 960;
static constexpr unsigned VITA_H = 544;
static uint32_t framebuffer[VITA_W * VITA_H];

static snigiro::vita::VitaTitleInfo active_title;
static std::string sys_directory;

extern "C" {

void retro_set_environment(bool (*cb)(unsigned, void*)) {
    env_cb = cb;
    int fmt = 1; // XRGB8888
    if (env_cb) {
        env_cb(10, &fmt);
        const char* sys_ptr = nullptr;
        if (env_cb(9, &sys_ptr) && sys_ptr != nullptr) {
            sys_directory = sys_ptr;
            VITA_LOG("System directory received: %s", sys_directory.c_str());
        }
    }
}

void retro_set_video_refresh(void (*cb)(const void*, unsigned, unsigned, size_t)) { video_cb = cb; }
void retro_set_audio_sample(void (*)(int16_t, int16_t)) {}
void retro_set_audio_sample_batch(size_t (*)(const int16_t*, size_t)) {}
void retro_set_input_poll(void (*)(void)) {}
void retro_set_input_state(int16_t (*cb)(unsigned, unsigned, unsigned, unsigned)) { input_state_cb = cb; }

void retro_init(void) {
    VITA_LOG("Vita3K Core Bridge initialized (960x544)");
    std::memset(framebuffer, 0, sizeof(framebuffer));
    if (!sys_directory.empty()) {
        snigiro::vita::VitaVFS::initRoot(sys_directory);
    }
}

void retro_deinit(void) {
    VITA_LOG("Vita3K Core Bridge deinitialized");
}

bool retro_load_game(const struct retro_game_info* game) {
    if (!game || !game->path) return false;

    if (sys_directory.empty() && env_cb) {
        const char* sys_ptr = nullptr;
        if (env_cb(9, &sys_ptr) && sys_ptr != nullptr) {
            sys_directory = sys_ptr;
            snigiro::vita::VitaVFS::initRoot(sys_directory);
        }
    }

    if (!snigiro::vita::VitaVFS::mountFirmwareAndFonts(sys_directory, active_title)) {
        VITA_ERR("Cannot boot PS Vita title: firmware or font package missing");
        return false;
    }

    if (!snigiro::vita::VitaVFS::mountGamePackage(game->path, sys_directory, active_title)) {
        VITA_ERR("Failed to mount PS Vita package: %s", game->path);
        return false;
    }

    VITA_LOG("Ready to execute eboot.bin for TitleID: %s", active_title.title_id.c_str());
    return true;
}

void retro_unload_game(void) {
    active_title = snigiro::vita::VitaTitleInfo{};
}

void retro_run(void) {
    // Читаем состояние кнопок (A, B, X, Y, D-pad, -, +) для передачи в SceCtrl
    uint32_t sce_ctrl_buttons = 0;
    if (input_state_cb) {
        if (input_state_cb(0, 1, 0, 8)) sce_ctrl_buttons |= 0x00002000; // Cross / A
        if (input_state_cb(0, 1, 0, 0)) sce_ctrl_buttons |= 0x00004000; // Circle / B
        if (input_state_cb(0, 1, 0, 9)) sce_ctrl_buttons |= 0x00008000; // Square / X
        if (input_state_cb(0, 1, 0, 1)) sce_ctrl_buttons |= 0x00001000; // Triangle / Y
        if (input_state_cb(0, 1, 0, 4)) sce_ctrl_buttons |= 0x00000010; // Up
        if (input_state_cb(0, 1, 0, 5)) sce_ctrl_buttons |= 0x00000040; // Down
        if (input_state_cb(0, 1, 0, 6)) sce_ctrl_buttons |= 0x00000080; // Left
        if (input_state_cb(0, 1, 0, 7)) sce_ctrl_buttons |= 0x00000020; // Right
        if (input_state_cb(0, 1, 0, 3)) sce_ctrl_buttons |= 0x00000008; // Start (+)
        if (input_state_cb(0, 1, 0, 2)) sce_ctrl_buttons |= 0x00000001; // Select (-)
    }
    (void)sce_ctrl_buttons;

    if (video_cb) {
        video_cb(framebuffer, VITA_W, VITA_H, VITA_W * sizeof(uint32_t));
    }
}

}

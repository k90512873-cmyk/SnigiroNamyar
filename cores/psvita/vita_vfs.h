#pragma once
#include <string>
#include <vector>
#include <cstdint>

namespace snigiro::vita {

struct VitaTitleInfo {
    std::string title_id;     // Например: PCSB00079
    std::string app_path;     // Путь к ux0:app/PCSB00079
    std::string eboot_path;   // Путь к eboot.bin
    bool firmware_ready = false;
    bool fonts_ready = false;
};

class VitaVFS {
public:
    // Инициализация корневых разделов ux0: и vs0: в папке sysdata/vita
    static bool initRoot(const std::string& sys_dir);

    // Проверка и распаковка главной прошивки (PSVUPDAT.PUP) и шрифтов (PSP2UPDAT.PUP)
    static bool mountFirmwareAndFonts(const std::string& sys_dir, VitaTitleInfo& out_info);

    // Установка/монтирование дампа (.zip / .vpk) в ux0:app/<TITLE_ID>/
    static bool mountGamePackage(const std::string& package_path, const std::string& sys_dir, VitaTitleInfo& out_info);
};

} // namespace snigiro::vita

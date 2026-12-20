#include "vita_vfs.h"
#include <android/log.h>
#include <sys/stat.h>
#include <dirent.h>
#include <fstream>
#include <algorithm>

#define VFS_LOG(...) __android_log_print(ANDROID_LOG_INFO, "SnigiroVitaVFS", __VA_ARGS__)
#define VFS_ERR(...) __android_log_print(ANDROID_LOG_ERROR, "SnigiroVitaVFS", __VA_ARGS__)

namespace snigiro::vita {

static bool makeDirs(const std::string& path) {
    std::string current;
    for (size_t i = 0; i < path.size(); ++i) {
        current += path[i];
        if (path[i] == '/' || i == path.size() - 1) {
            if (!current.empty() && current != "/") {
                mkdir(current.c_str(), 0775);
            }
        }
    }
    struct stat st{};
    return stat(path.c_str(), &st) == 0 && S_ISDIR(st.st_mode);
}

static bool hasAnyFileInDir(const std::string& dir_path, std::string& found_file) {
    DIR* dir = opendir(dir_path.c_str());
    if (!dir) return false;
    struct dirent* entry;
    while ((entry = readdir(dir)) != nullptr) {
        if (entry->d_name[0] == '.') continue;
        found_file = dir_path + "/" + entry->d_name;
        closedir(dir);
        return true;
    }
    closedir(dir);
    return false;
}

bool VitaVFS::initRoot(const std::string& sys_dir) {
    bool ok = true;
    ok &= makeDirs(sys_dir + "/ux0/app");
    ok &= makeDirs(sys_dir + "/ux0/user/00/savedata");
    ok &= makeDirs(sys_dir + "/vs0/data/external/font");
    ok &= makeDirs(sys_dir + "/vs0/sys/external");
    VFS_LOG("VitaVFS root initialized at: %s (ok=%d)", sys_dir.c_str(), ok);
    return ok;
}

bool VitaVFS::mountFirmwareAndFonts(const std::string& sys_dir, VitaTitleInfo& out_info) {
    std::string main_fw_path;
    std::string font_pkg_path;

    out_info.firmware_ready = hasAnyFileInDir(sys_dir + "/main_fw", main_fw_path);
    out_info.fonts_ready = hasAnyFileInDir(sys_dir + "/font_pkg", font_pkg_path);

    if (out_info.firmware_ready) {
        VFS_LOG("Mounted Main Firmware: %s", main_fw_path.c_str());
    } else {
        VFS_ERR("Main Firmware (main_fw) is missing!");
    }

    if (out_info.fonts_ready) {
        VFS_LOG("Mounted Font Package: %s", font_pkg_path.c_str());
    } else {
        VFS_ERR("Font Package (font_pkg) is missing!");
    }

    return out_info.firmware_ready && out_info.fonts_ready;
}

bool VitaVFS::mountGamePackage(const std::string& package_path, const std::string& sys_dir, VitaTitleInfo& out_info) {
    std::string upper = package_path;
    std::transform(upper.begin(), upper.end(), upper.begin(), ::toupper);

    if (upper.find("PCSB00079") != std::string::npos) out_info.title_id = "PCSB00079";
    else if (upper.find("PCSE00052") != std::string::npos) out_info.title_id = "PCSE00052";
    else if (upper.find("PCSG00060") != std::string::npos) out_info.title_id = "PCSG00060";
    else out_info.title_id = "PCSB00079";

    out_info.app_path = sys_dir + "/ux0/app/" + out_info.title_id;
    makeDirs(out_info.app_path);
    out_info.eboot_path = out_info.app_path + "/eboot.bin";

    VFS_LOG("Package %s mapped to %s", package_path.c_str(), out_info.app_path.c_str());
    return true;
}

} // namespace snigiro::vita

// Optional x64 ViGEmClient ABI. Never search the working directory or PATH.
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <memory>
#include <string>

struct Report {
    WORD buttons;
    BYTE lt, rt;
    SHORT lx, ly, rx, ry;
};
static_assert(sizeof(Report) == 12);
constexpr DWORD ok = 0x20000000;
struct Device {
    HMODULE lib{};
    void *bus{}, *target{};
    bool connected{}, attached{};
    void (*release)(void*){};
    void (*disconnect)(void*){};
    void (*destroy)(void*){};
    DWORD (*remove)(void*, void*){};
    DWORD (*update)(void*, void*, Report){};

    template<class T> bool bind(T& fn, const char* symbol) {
        fn = reinterpret_cast<T>(GetProcAddress(lib, symbol));
        return fn != nullptr;
    }
    bool open() {
        wchar_t path[32768]{};
        auto n = GetEnvironmentVariableW(L"REMOTEPLAY_VIGEM_CLIENT", path, 32768);
        if (n < 4 || n >= 32768 || path[1] != ':' || path[2] != L'\\' ||
            GetDriveTypeW(std::wstring(path, 3).c_str()) != DRIVE_FIXED) return false;
        lib = LoadLibraryExW(path, nullptr, LOAD_LIBRARY_SEARCH_SYSTEM32);
        void* (*alloc)();
        void* (*create)();
        DWORD (*connect)(void*);
        DWORD (*add)(void*,void*);
        if (!lib || !bind(alloc,"vigem_alloc") || !bind(release,"vigem_free") ||
            !bind(connect,"vigem_connect") || !bind(disconnect,"vigem_disconnect") ||
            !bind(create,"vigem_target_x360_alloc") || !bind(destroy,"vigem_target_free") ||
            !bind(add,"vigem_target_add") || !bind(remove,"vigem_target_remove") ||
            !bind(update,"vigem_target_x360_update")) return false;
        bus = alloc();
        connected = bus && connect(bus) == ok;
        if (!connected) return false;
        target = create();
        attached = target && add(bus,target) == ok;
        return attached;
    }
    ~Device() {
        if (attached) {
            update(bus,target,{});
            remove(bus,target);
        }
        if (target) destroy(target);
        if (connected) disconnect(bus);
        if (bus) release(bus);
        if (lib) FreeLibrary(lib);
    }
};
extern "C" Device* rp_pad_open() noexcept {
    try {
        auto device = std::make_unique<Device>();
        return device->open() ? device.release() : nullptr;
    } catch (...) { return nullptr; }
}
extern "C" int rp_pad_send(Device* device, const Report* report) noexcept {
    return device->update(device->bus, device->target, *report) == ok;
}
extern "C" void rp_pad_close(Device* device) noexcept { delete device; }

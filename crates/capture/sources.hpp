// Only the capture worker can resolve a catalogue number into a native handle.
struct Description {
    unsigned id{}, kind{}, width{}, height{};
    int left{}, top{};
    wchar_t name[96]{};
};
struct Target {
    Description desc;
    HWND window{};
    HMONITOR display{};
    DWORD pid{}, thread{};
    bool valid() const {
        if (window) {
            RECT bounds{};
            if (!GetWindowRect(window,&bounds) || bounds.right-bounds.left!=int(desc.width) ||
                bounds.bottom-bounds.top!=int(desc.height)) return false;
            DWORD owner=0;
            return IsWindowVisible(window) && !IsIconic(window) &&
                GetWindowThreadProcessId(window,&owner)==thread && owner==pid;
        }
        MONITORINFOEXW info{};
        info.cbSize=sizeof(info);
        return GetMonitorInfoW(display,&info) && !wcscmp(info.szDevice,desc.name) &&
            int(desc.width)==info.rcMonitor.right-info.rcMonitor.left &&
            int(desc.height)==info.rcMonitor.bottom-info.rcMonitor.top;
    }
};
struct Inventory {
    Target rows[32]{};
    unsigned count{};
};
thread_local Inventory inventory;
thread_local unsigned serial=0;

static BOOL CALLBACK screen_entry(HMONITOR handle,HDC,LPRECT,LPARAM context) {
    auto& list=*reinterpret_cast<Inventory*>(context);
    MONITORINFOEXW info{};
    info.cbSize=sizeof(info);
    if (list.count==32) return FALSE;
    if (GetMonitorInfoW(handle,&info)) {
        auto& item=list.rows[list.count++];
        item.display=handle;
        item.desc.kind=(info.dwFlags&MONITORINFOF_PRIMARY)?2:1;
        item.desc.left=info.rcMonitor.left;
        item.desc.top=info.rcMonitor.top;
        item.desc.width=info.rcMonitor.right-item.desc.left;
        item.desc.height=info.rcMonitor.bottom-item.desc.top;
        wcscpy_s(item.desc.name,info.szDevice);
    }
    return TRUE;
}
static BOOL CALLBACK window_entry(HWND handle,LPARAM context) {
    auto& list=*reinterpret_cast<Inventory*>(context);
    if (list.count==32) return FALSE;
    Target item{};
    item.window=handle;
    item.thread=GetWindowThreadProcessId(handle,&item.pid);
    RECT bounds{};
    if (item.pid==GetCurrentProcessId() || !item.thread || !IsWindowVisible(handle) || IsIconic(handle) ||
        GetWindow(handle,GW_OWNER) || handle==GetShellWindow() ||
        (GetWindowLongPtrW(handle,GWL_EXSTYLE)&WS_EX_TOOLWINDOW) ||
        !GetWindowRect(handle,&bounds) || !GetWindowTextW(handle,item.desc.name,96)) return TRUE;
    item.desc.kind=3;
    item.desc.width=bounds.right-bounds.left;
    item.desc.height=bounds.bottom-bounds.top;
    if (item.desc.width && item.desc.height) list.rows[list.count++]=item;
    return TRUE;
}
extern "C" unsigned rp_list(Description* out) noexcept {
    Inventory next{};
    EnumDisplayMonitors(nullptr,nullptr,screen_entry,reinterpret_cast<LPARAM>(&next));
    EnumWindows(window_entry,reinterpret_cast<LPARAM>(&next));
    for (unsigned i=0;i<next.count;i++) {
        auto& t=next.rows[i];
        for (unsigned j=0;j<inventory.count;j++) {
            auto& old=inventory.rows[j];
            if (old.display==t.display && old.window==t.window && old.pid==t.pid &&
                old.thread==t.thread && old.desc.kind==t.desc.kind &&
                old.desc.width==t.desc.width && old.desc.height==t.desc.height &&
                (t.window || !wcscmp(old.desc.name,t.desc.name))) {
                t.desc.id=old.desc.id;
                break;
            }
        }
        if (!t.desc.id) t.desc.id=++serial;
        out[i]=t.desc;
    }
    inventory=next;
    return next.count;
}
static Target resolve_target(uintptr_t id) {
    for (unsigned i=0;i<inventory.count;i++) {
        const auto& t=inventory.rows[i];
        if (t.desc.id==id && t.valid()) return t;
    }
    throw E_ACCESSDENIED;
}

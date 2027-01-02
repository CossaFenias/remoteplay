// User-session Windows services for the internal server. No elevation or service.
#define NOMINMAX
#include <winsock2.h>
#include <windows.h>
#include <commdlg.h>
#include <iphlpapi.h>
#include <sddl.h>
#include <pdh.h>
#include <pdhmsg.h>
#include <shellapi.h>
#include <algorithm>
#include <string>
#include <vector>
#include <array>
#include <cstdint>

// The sampling thread owns the query until thread exit. No device names leave it.
struct Performance {
    PDH_HQUERY query{};
    PDH_HCOUNTER gpu{};
    ULONGLONG idle{},total{};
    Performance() {
        if (PdhOpenQueryW(nullptr,0,&query)==ERROR_SUCCESS)
            PdhAddEnglishCounterW(query,L"\\GPU Engine(*)\\Utilization Percentage",0,&gpu);
    }
    ~Performance() { if (query) PdhCloseQuery(query); }
};
static ULONGLONG ticks(FILETIME t) {
    return (ULONGLONG(t.dwHighDateTime)<<32) | t.dwLowDateTime;
}
extern "C" void rp_counters(unsigned* out) noexcept {
    static thread_local Performance p;
    MEMORYSTATUSEX memory{};
    memory.dwLength=sizeof(memory);
    if (GlobalMemoryStatusEx(&memory)) out[1]=memory.dwMemoryLoad;
    FILETIME idle{},kernel{},user{};
    if (GetSystemTimes(&idle,&kernel,&user)) {
        auto total=ticks(kernel)+ticks(user), current=ticks(idle);
        if (p.total && total>p.total && current-p.idle<=total-p.total)
            out[0]=100-unsigned(100*(current-p.idle)/(total-p.total));
        p.total=total;
        p.idle=current;
    }
    if (!p.gpu || PdhCollectQueryData(p.query)!=ERROR_SUCCESS) return;
    DWORD size=0,n=0;
    if (PdhGetFormattedCounterArrayW(p.gpu,PDH_FMT_LONG,&size,&n,nullptr)!=PDH_MORE_DATA ||
        !size || size>4*1024*1024) return;
    // PDH stores the strings after the array. HeapAlloc guarantees native alignment.
    auto rows=static_cast<PDH_FMT_COUNTERVALUE_ITEM_W*>(HeapAlloc(GetProcessHeap(),0,size));
    if (!rows) return;
    if (PdhGetFormattedCounterArrayW(p.gpu,PDH_FMT_LONG,&size,&n,rows)==ERROR_SUCCESS) {
        for (DWORD i=0;i<n;++i) {
            auto value=rows[i].FmtValue;
            if (value.CStatus>1 || value.longValue<0 || value.longValue>100) continue;
            unsigned v=unsigned(value.longValue);
            if (out[2]>100 || out[2]<v) out[2]=v;
            if (rows[i].szName && wcsstr(rows[i].szName,L"engtype_VideoEncode") &&
                (out[3]>100 || out[3]<v)) out[3]=v;
        }
    }
    HeapFree(GetProcessHeap(),0,rows);
}

extern "C" int rp_choose_adb(wchar_t* path) noexcept {
    OPENFILENAMEW dialog{};
    dialog.lStructSize = sizeof(dialog);
    dialog.lpstrFile = path;
    dialog.nMaxFile = 4096;
    dialog.lpstrFilter = L"Android Debug Bridge (adb.exe)\0adb.exe\0\0";
    dialog.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_NOCHANGEDIR;
    return GetOpenFileNameW(&dialog) != FALSE;
}

extern "C" unsigned rp_lan() noexcept {
    // Prefer an active private IPv4 interface with a gateway, then a LAN-only link.
    try {
        ULONG n=16384;
        std::vector<BYTE> data(n);
        for (int tries=0; tries<3 && n<=1024*1024; ++tries) {
            data.resize(n);
            auto first=reinterpret_cast<IP_ADAPTER_ADDRESSES*>(data.data());
            auto err=GetAdaptersAddresses(AF_INET,GAA_FLAG_INCLUDE_GATEWAYS,nullptr,first,&n);
            if (err==ERROR_BUFFER_OVERFLOW) continue;
            if (err!=NO_ERROR) break;
            unsigned fallback=0;
            for(auto a=first;a;a=a->Next) {
                if(a->OperStatus!=IfOperStatusUp || a->IfType==IF_TYPE_SOFTWARE_LOOPBACK) continue;
                for(auto u=a->FirstUnicastAddress;u;u=u->Next) {
                    if(u->Address.lpSockaddr->sa_family!=AF_INET || u->DadState!=IpDadStatePreferred) continue;
                    auto v=ntohl(reinterpret_cast<sockaddr_in*>(u->Address.lpSockaddr)->sin_addr.s_addr);
                    if((v>>24)==10 || (v>>20)==0xac1 || (v>>16)==0xc0a8 || (v>>16)==0xa9fe) {
                        if(a->FirstGatewayAddress) return v;
                        if(!fallback) fallback=v;
                    }
                }
            }
            return fallback;
        }
    } catch (...) {}
    return 0;
}

extern "C" int rp_power(unsigned state) noexcept {
    return SetThreadExecutionState(ES_CONTINUOUS | (state?ES_SYSTEM_REQUIRED:0) |
        (state==2?ES_DISPLAY_REQUIRED:0))!=0;
}

// Bound the saved physical rectangle to the nearest remaining work area.
extern "C" void rp_fit(int* xywh) noexcept {
    RECT r{xywh[0],xywh[1],xywh[0]+xywh[2],xywh[1]+xywh[3]};
    MONITORINFO info{sizeof(MONITORINFO)};
    if (!GetMonitorInfoW(MonitorFromRect(&r,MONITOR_DEFAULTTONEAREST),&info)) return;
    auto a=info.rcWork;
    xywh[2]=std::min<int>(xywh[2],a.right-a.left);
    xywh[3]=std::min<int>(xywh[3],a.bottom-a.top);
    xywh[0]=std::clamp<int>(xywh[0],a.left,a.right-xywh[2]);
    xywh[1]=std::clamp<int>(xywh[1],a.top,a.bottom-xywh[3]);
}

// -1 queries the per-user Run value. Only an explicit preferences action writes it.
extern "C" int rp_startup(int enable, int portable) noexcept {
    constexpr auto path=L"Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    constexpr auto name=L"RemotePlay-RS-Dev";
    DWORD n=0;
    if(enable<0) return RegGetValueW(HKEY_CURRENT_USER,path,name,RRF_RT_REG_SZ,nullptr,nullptr,&n)==ERROR_SUCCESS;
    if(!enable) {
        auto rc=RegDeleteKeyValueW(HKEY_CURRENT_USER,path,name);
        return rc==ERROR_SUCCESS || rc==ERROR_FILE_NOT_FOUND;
    }
    wchar_t exe[260]{},cmd[260]{};
    DWORD size=GetModuleFileNameW(nullptr,exe,260);
    if(!size || size>=230) return 0;
    swprintf_s(cmd,L"\"%s\" --tray%s",exe,portable?L" --portable":L"");
    return RegSetKeyValueW(HKEY_CURRENT_USER,path,name,REG_SZ,cmd,DWORD((wcslen(cmd)+1)*2))==ERROR_SUCCESS;
}

namespace {
constexpr UINT IconEvent=WM_APP+31;
struct Tray {
    HWND window{};
    NOTIFYICONDATAW icon{};
    UINT restore=RegisterWindowMessageW(L"TaskbarCreated");
    unsigned state=99, pending=0, flags=0;
    bool installed=false;
    wchar_t labels[9][96]{};

    static LRESULT CALLBACK process(HWND w,UINT msg,WPARAM wp,LPARAM lp) noexcept {
        auto t=reinterpret_cast<Tray*>(GetWindowLongPtrW(w,GWLP_USERDATA));
        if(t && msg==t->restore) t->installed=false;
        if(t && msg==IconEvent) {
            if(lp==WM_LBUTTONUP) t->pending=1;
            if(lp==WM_RBUTTONUP || lp==WM_CONTEXTMENU) {
                HMENU menu=CreatePopupMenu();
                if(!menu) return 0;
                for(unsigned i=0;i<9;i++) {
                    if(i==1 || i==6 || i==8) AppendMenuW(menu,MF_SEPARATOR,0,nullptr);
                    AppendMenuW(menu,MF_STRING|((t->flags&(1u<<i))?MF_ENABLED:MF_GRAYED),i+1,t->labels[i]);
                }
                POINT p{};
                GetCursorPos(&p);
                SetForegroundWindow(w);
                t->pending=TrackPopupMenu(menu,TPM_RETURNCMD|TPM_RIGHTBUTTON,p.x,p.y,0,w,nullptr);
                PostMessageW(w,WM_NULL,0,0);
                DestroyMenu(menu);
            }
            return 0;
        }
        return DefWindowProcW(w,msg,wp,lp);
    }
    Tray() {
        WNDCLASSW wc{};
        wc.hInstance=GetModuleHandleW(nullptr);
        wc.lpfnWndProc=process;
        wc.lpszClassName=L"RemotePlayRS.Tray.1";
        RegisterClassW(&wc);
        window=CreateWindowExW(WS_EX_TOOLWINDOW,wc.lpszClassName,L"",WS_POPUP,
            0,0,0,0,nullptr,nullptr,wc.hInstance,nullptr);
        if(!window) return;
        SetWindowLongPtrW(window,GWLP_USERDATA,reinterpret_cast<LONG_PTR>(this));
        icon.cbSize=sizeof(icon);
        icon.hWnd=window;
        icon.uID=1;
        icon.uCallbackMessage=IconEvent;
    }
    ~Tray(){
        if(installed) Shell_NotifyIconW(NIM_DELETE,&icon);
        if(icon.hIcon) DestroyIcon(icon.hIcon);
        if(window) DestroyWindow(window);
    }
    void update(unsigned value,unsigned enabled,const wchar_t* text,bool notify) {
        if(!window || value>4) return;
        flags=enabled;
        // Input is exactly ten NUL-terminated strings, each in a 96-unit slot.
        for(int i=0;i<9;i++) wcscpy_s(labels[i],text+96*(i+1));
        if(installed && value==state && !wcscmp(icon.szTip,text)) return;
        wcscpy_s(icon.szTip,text);
        if(state!=value) {
            constexpr DWORD colors[]={0xff8996aa,0xff3499ff,0xff32da99,0xffffc245,0xffff5366};
            DWORD pixels[256]{};
            BYTE mask[32]{};
            for(int y=0;y<16;y++) for(int x=0;x<16;x++){
                bool mark=(y==2||y==12)?(x>=1&&x<=14):((x==1||x==14)&&y>2&&y<12);
                mark|=y==14 && x>=5 && x<=10;
                mark|=value==0?(x>=5&&x<=10&&y==7):
                    value==1?(x>=6&&x<=9&&y>=6&&y<=9):
                    value==2?(x>=6&&x<=10&&abs(y-7)<=10-x):
                    value==3?(x==7&&(y==10||(y>=4&&y<=8))):
                    ((x==y||x==14-y)&&y>=4&&y<=10);
                pixels[y*16+x]=mark?colors[value]:0xff10131a;
            }
            auto next=CreateIcon(nullptr,16,16,1,32,mask,reinterpret_cast<BYTE*>(pixels));
            if(!next) return;
            if(icon.hIcon) DestroyIcon(icon.hIcon);
            icon.hIcon=next;
        }
        icon.uFlags=NIF_ICON|NIF_TIP|NIF_MESSAGE;
        if(installed && notify && value!=state){
            icon.uFlags|=NIF_INFO;
            wcscpy_s(icon.szInfoTitle,L"RemotePlay-RS");
            wcscpy_s(icon.szInfo,text);
            icon.dwInfoFlags=NIIF_INFO;
        }
        state=value;
        installed=Shell_NotifyIconW(installed?NIM_MODIFY:NIM_ADD,&icon)!=FALSE;
    }
};

// First-instance local pipe scoped to the token's logon SID. Reject network clients.
struct Identity {
    wchar_t name[256]{};
    PSECURITY_DESCRIPTOR sd=nullptr;
    Identity(){
        HANDLE token=nullptr;
        if(!OpenProcessToken(GetCurrentProcess(),TOKEN_QUERY,&token)) return;
        alignas(TOKEN_GROUPS) BYTE data[1024]{};
        DWORD n=0;
        BOOL ok=GetTokenInformation(token,TokenLogonSid,data,sizeof(data),&n);
        CloseHandle(token);
        auto groups=reinterpret_cast<TOKEN_GROUPS*>(data);
        LPWSTR sid=nullptr;
        if(!ok || !groups->GroupCount || !ConvertSidToStringSidW(groups->Groups[0].Sid,&sid)) return;
        swprintf_s(name,L"\\\\.\\pipe\\RemotePlayRS-dev-%s",sid);
        wchar_t acl[256]{};
        swprintf_s(acl,L"D:P(A;;GA;;;%s)",sid);
        LocalFree(sid);
        ConvertStringSecurityDescriptorToSecurityDescriptorW(acl,SDDL_REVISION_1,&sd,nullptr);
    }
    ~Identity(){if(sd) LocalFree(sd);}
};
struct Shell {
    Tray tray;
    HANDLE pipe=INVALID_HANDLE_VALUE;
    ULONGLONG since=0;
    bool replied=false;
    Shell(){
        Identity id;
        if(!id.sd) return;
        SECURITY_ATTRIBUTES sa{sizeof(sa),id.sd,FALSE};
        pipe=CreateNamedPipeW(id.name,PIPE_ACCESS_DUPLEX|FILE_FLAG_FIRST_PIPE_INSTANCE,
            PIPE_TYPE_MESSAGE|PIPE_READMODE_MESSAGE|PIPE_NOWAIT|PIPE_REJECT_REMOTE_CLIENTS,
            1,4096,256,1000,&sa);
    }
    ~Shell(){if(pipe!=INVALID_HANDLE_VALUE) CloseHandle(pipe);}
    void reset(){
        DisconnectNamedPipe(pipe);
        since=0;
        replied=false;
    }
};
}

extern "C" Shell* rp_shell() noexcept {
    auto s=new(std::nothrow) Shell;
    if(s && s->pipe==INVALID_HANDLE_VALUE){delete s;return nullptr;}
    return s;
}
extern "C" void rp_drop(Shell* s) noexcept {delete s;}
extern "C" unsigned rp_tray(Shell* s,unsigned state,unsigned flags,const wchar_t* labels,int notify) noexcept {
    s->tray.update(state,flags,labels,notify!=0);
    unsigned command=s->tray.pending;
    s->tray.pending=0;
    return command | (s->tray.installed?256:0);
}

extern "C" unsigned rp_receive(Shell* s,char* data) noexcept {
    if(!s->since){
        if(!ConnectNamedPipe(s->pipe,nullptr)){
            auto e=GetLastError();
            if(e==ERROR_NO_DATA) s->reset();
            if(e!=ERROR_PIPE_CONNECTED) return 0;
        }
        s->since=GetTickCount64();
    }
    DWORD n=0;
    if(GetTickCount64()-s->since>2500 || !PeekNamedPipe(s->pipe,nullptr,0,nullptr,&n,nullptr)){
        s->reset();
        return 0;
    }
    if(!n || s->replied) return 0;
    if(n>255 || !ReadFile(s->pipe,data,255,&n,nullptr)){s->reset();return 0;}
    return n;
}
extern "C" void rp_reply(Shell* s,const char* data,unsigned len) noexcept {
    DWORD n=0;
    if(!WriteFile(s->pipe,data,len,&n,nullptr)||n!=len) s->reset();
    else s->replied=true;
}
extern "C" unsigned rp_call(const char* cmd,unsigned len,char* out) noexcept {
    Identity id;
    if(!id.sd || !len || len>255) return 0;
    auto end=GetTickCount64()+3500;
    HANDLE h;
    do{
        h=CreateFileW(id.name,GENERIC_READ|GENERIC_WRITE,0,nullptr,OPEN_EXISTING,
            SECURITY_SQOS_PRESENT|SECURITY_IDENTIFICATION,nullptr);
        if(h!=INVALID_HANDLE_VALUE) break;
        if(GetLastError()!=ERROR_PIPE_BUSY || GetTickCount64()>=end) return 0;
        Sleep(40);
    }while(true);
    DWORD n=0,mode=PIPE_READMODE_MESSAGE|PIPE_NOWAIT;
    if(SetNamedPipeHandleState(h,&mode,nullptr,nullptr) && WriteFile(h,cmd,len,&n,nullptr) && n==len){
        while(GetTickCount64()<end){
            if(!PeekNamedPipe(h,nullptr,0,nullptr,&n,nullptr)) break;
            if(n && ReadFile(h,out,4096,&n,nullptr)){CloseHandle(h);return n;}
            Sleep(20);
        }
    }
    CloseHandle(h);
    return 0;
}
extern "C" void rp_console() noexcept {AttachConsole(ATTACH_PARENT_PROCESS);}

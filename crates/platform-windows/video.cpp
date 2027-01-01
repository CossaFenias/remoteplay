// The ABI owns one apartment and one pipeline on the Rust video worker.
#define NOMINMAX
#include <windows.h>
#include <d3d11.h>
#include <d3d10.h>
#include <dxgi1_2.h>
#include <mfapi.h>
#include <mfidl.h>
#include <mferror.h>
#include <mftransform.h>
#include <strmif.h>
#include <codecapi.h>
#include <winrt/base.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Graphics.Capture.h>
#include <winrt/Windows.Graphics.DirectX.Direct3D11.h>
#include <windows.graphics.capture.interop.h>
#include <windows.graphics.directx.direct3d11.interop.h>
#include <algorithm>
#include <vector>
#include <memory>
#include <cstring>

using winrt::check_hresult;
using winrt::com_ptr;
constexpr UINT W = 1280, H = 720, Capacity = 512 * 1024;
#include "../capture/monitor.hpp"
#include "../video/encoder.hpp"

struct Pipeline {
    Monitor monitor;
    Encoder encoder;
    Pipeline(unsigned source, unsigned mode, unsigned knobs) {
        monitor.open(source, mode != 2);
        encoder.open(monitor, mode, knobs);
    }
};

extern "C" uintptr_t rp_primary() noexcept {
    return reinterpret_cast<uintptr_t>(MonitorFromPoint(POINT{0,0}, MONITOR_DEFAULTTOPRIMARY));
}

extern "C" Pipeline* rp_open(unsigned source, unsigned mode, unsigned knobs, uintptr_t selected, unsigned* actual) noexcept {
    try { winrt::init_apartment(winrt::apartment_type::multi_threaded); }
    catch (...) { return nullptr; }
    if (SUCCEEDED(MFStartup(MF_VERSION))) {
        try {
            auto p = std::make_unique<Pipeline>(source, mode, knobs);
            if (source && reinterpret_cast<uintptr_t>(p->monitor.selected) != selected) throw E_FAIL;
            *actual = p->monitor.kind | (p->encoder.hardware ? 4 : 0);
            return p.release();
        } catch (...) {}
        MFShutdown();
    }
    winrt::uninit_apartment();
    return nullptr;
}

extern "C" int rp_next(Pipeline* p, unsigned frame, unsigned char* dst, unsigned* sync) noexcept {
    try {
        return p->encoder.step(p->monitor, frame, dst, sync);
    } catch (...) { return -1; }
}

extern "C" void rp_close(Pipeline* p) noexcept {
    delete p;
    MFShutdown();
    winrt::uninit_apartment();
}

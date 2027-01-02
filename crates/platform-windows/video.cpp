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
#include <string>
constexpr UINT Capacity = 512 * 1024;
// One live pipeline per worker apartment. Parameters are immutable until rp_close.
thread_local UINT W, H, Frames, Mbps;
thread_local bool Hevc;
#include "../capture/sources.hpp"
#include "../capture/monitor.hpp"
#include "../video/encoder.hpp"

struct Pipeline {
    Monitor monitor;
    Encoder encoder;
    Pipeline(unsigned source, unsigned mode, unsigned knobs, uintptr_t selected) {
        monitor.open(source, mode != 2, selected, (knobs>>16)&3);
        encoder.open(monitor, mode, knobs);
    }
};

extern "C" Pipeline* rp_open(unsigned source, unsigned mode, unsigned knobs, uintptr_t selected, const unsigned* format, unsigned* actual) noexcept {
    W=format[0]; H=format[1]; Frames=format[2]; Mbps=format[3]; Hevc=format[4]!=0;
    if (W<850 || W>2560 || H<480 || H>1440 || (W|H)&1 ||
        (Frames!=30 && Frames!=60) || !Mbps || Mbps>30) return nullptr;
    try { winrt::init_apartment(winrt::apartment_type::multi_threaded); }
    catch (...) { return nullptr; }
    if (SUCCEEDED(MFStartup(MF_VERSION))) {
        try {
            auto p = std::make_unique<Pipeline>(source, mode, knobs, selected);
            *actual = p->monitor.kind | (p->encoder.hardware ? 4 : 0) | (p->encoder.vendor << 8);
            return p.release();
        } catch (...) {}
        MFShutdown();
    }
    winrt::uninit_apartment();
    return nullptr;
}

extern "C" int rp_next(Pipeline* p, unsigned frame, unsigned char* dst, unsigned* sync) noexcept {
    try {
        p->monitor.acquired=0;
        *sync=0;
        int result=p->encoder.step(p->monitor, frame, dst, sync);
        // Bit zero is IDR. Count fresh inputs even if the MFT delays output.
        *sync |= p->monitor.acquired << 1;
        return result;
    } catch (...) { return -1; }
}

extern "C" void rp_close(Pipeline* p) noexcept {
    delete p;
    MFShutdown();
    winrt::uninit_apartment();
}

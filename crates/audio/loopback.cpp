// Single apartment per capture worker. No pointers escape to another thread.
#define NOMINMAX
#include <windows.h>
#include <mmdeviceapi.h>
#include <audioclient.h>
#include <endpointvolume.h>
#include <wrl/client.h>
#include <opus.h>
#include <algorithm>
#include <array>
#include <memory>
#include <string>
#include <cstring>

namespace {
using Microsoft::WRL::ComPtr;
void check(HRESULT code) {
    if (FAILED(code)) throw code;
}
struct Apartment {
    Apartment() { check(CoInitializeEx(nullptr, COINIT_MULTITHREADED)); }
    ~Apartment() { CoUninitialize(); }
};
struct Devices {
    Apartment apartment;
    ComPtr<IMMDeviceEnumerator> list;
    Devices() { check(CoCreateInstance(__uuidof(MMDeviceEnumerator), nullptr,
        CLSCTX_ALL, IID_PPV_ARGS(&list))); }
    ComPtr<IMMDevice> current() {
        ComPtr<IMMDevice> device;
        check(list->GetDefaultAudioEndpoint(eRender, eConsole, &device));
        return device;
    }
};
std::wstring identity(IMMDevice* device) {
    LPWSTR value = nullptr;
    check(device->GetId(&value));
    std::unique_ptr<wchar_t, decltype(&CoTaskMemFree)> owned(value, CoTaskMemFree);
    return std::wstring(value);
}

struct Encoder {
    std::unique_ptr<OpusEncoder, decltype(&opus_encoder_destroy)> codec{
        opus_encoder_create(48000, 2, OPUS_APPLICATION_RESTRICTED_LOWDELAY, nullptr),
        opus_encoder_destroy};
    Encoder() {
        if (!codec || opus_encoder_ctl(codec.get(), OPUS_SET_BITRATE(128000)) ||
            opus_encoder_ctl(codec.get(), OPUS_SET_VBR(0))) throw E_FAIL;
    }
    int encode(const float* input, unsigned char* output) {
        return opus_encode_float(codec.get(), input, 480, output, 400);
    }
};

struct MuteLease {
    bool owned;
    explicit MuteLease(bool initial) : owned(!initial) {}
    void observe(bool muted) { owned = owned && muted; }
    bool restore(bool current) const { return owned && current; }
};

struct Capture {
    Devices devices;
    Encoder encoder;
    ComPtr<IAudioClient> stream;
    ComPtr<IAudioCaptureClient> capture;
    std::wstring id;
    DWORD rate;
    WORD channels, stride;
    bool floating;
    ULONGLONG checked = 0;
    // At most one 10 ms frame and a partial successor. Discard old frames on stalls.
    std::array<float, 960> pcm{};
    std::array<float, 960> ready{};
    unsigned filled = 0, phase = 0;
    float previousLeft = 0, previousRight = 0;
    bool first = true;
    bool complete = false;
    Capture() {
        auto device = devices.current();
        id = identity(device.Get());
        check(device->Activate(__uuidof(IAudioClient), CLSCTX_ALL, nullptr,
            reinterpret_cast<void**>(stream.GetAddressOf())));
        WAVEFORMATEX* f = nullptr;
        check(stream->GetMixFormat(&f));
        std::unique_ptr<WAVEFORMATEX, decltype(&CoTaskMemFree)> owned(f, CoTaskMemFree);
        DWORD tag = f->wFormatTag;
        if (tag == WAVE_FORMAT_EXTENSIBLE && f->cbSize >= 22)
            tag = reinterpret_cast<WAVEFORMATEXTENSIBLE*>(f)->SubFormat.Data1;
        floating = tag == WAVE_FORMAT_IEEE_FLOAT && f->wBitsPerSample == 32;
        rate = f->nSamplesPerSec;
        channels = f->nChannels;
        stride = f->nBlockAlign;
        if ((!floating && !(tag == WAVE_FORMAT_PCM && f->wBitsPerSample == 16)) ||
            rate < 8000 || rate > 384000 || !channels || channels > 32 ||
            stride != channels * (floating ? 4 : 2)) throw E_INVALIDARG;
        check(stream->Initialize(AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_LOOPBACK,
            300000, 0, f, nullptr));
        check(stream->GetService(IID_PPV_ARGS(&capture)));
        check(stream->Start());
    }
    ~Capture() { stream->Stop(); }
    float sample(const BYTE* p, int i) const {
        if (!p) return 0;
        if (floating) {
            float v;
            std::memcpy(&v, p + 4 * i, 4);
            return v;
        }
        short v;
        std::memcpy(&v, p + 2 * i, 2);
        return v / 32768.f;
    }
    void push(const BYTE* p) {
        float left = sample(p, 0), right = channels > 1 ? sample(p, 1) : left;
        for (int i = 2; i < channels; ++i) {
            float v = sample(p, i) * .5f;
            if (i < 4 || !(i & 1)) left += v;
            if (i < 4 || (i & 1)) right += v;
        }
        if (first) {
            previousLeft = left;
            previousRight = right;
            first = false;
        }
        phase += 48000;
        while (phase >= rate) {
            phase -= rate;
            float fraction = phase / 48000.f;
            pcm[filled++] = std::clamp(left + (previousLeft - left) * fraction, -1.f, 1.f);
            pcm[filled++] = std::clamp(right + (previousRight - right) * fraction, -1.f, 1.f);
            if (filled == pcm.size()) {
                ready = pcm;
                complete = true;
                filled = 0;
            }
        }
        previousLeft = left;
        previousRight = right;
    }
    int next(unsigned char* out) {
        auto now = GetTickCount64();
        if (now - checked >= 300) {
            checked = now;
            if (identity(devices.current().Get()) != id) return -1;
        }
        for (int i = 0; i < 8; ++i) {
            UINT32 count = 0;
            check(capture->GetNextPacketSize(&count));
            if (!count) break;
            BYTE* data = nullptr;
            DWORD flags = 0;
            check(capture->GetBuffer(&data, &count, &flags, nullptr, nullptr));
            if (flags & AUDCLNT_BUFFERFLAGS_DATA_DISCONTINUITY) {
                filled = phase = 0;
                first = true;
                complete = false;
            }
            for (UINT32 j = 0; j < count; ++j)
                push(flags & AUDCLNT_BUFFERFLAGS_SILENT ? nullptr : data + j * stride);
            check(capture->ReleaseBuffer(count));
        }
        if (!complete) return 0;
        complete = false;
        return encoder.encode(ready.data(), out);
    }
};
}

// The helper holds the endpoint reference and restores only its own change.
// Parent death closes the private pipe. Never change the scalar volume.
extern "C" int rp_guard() noexcept {
    try {
        HANDLE input = GetStdHandle(STD_INPUT_HANDLE), output = GetStdHandle(STD_OUTPUT_HANDLE);
        if (GetFileType(input) != FILE_TYPE_PIPE || GetFileType(output) != FILE_TYPE_PIPE) return 1;
        wchar_t id[512]{};
        DWORD bytes = 0;
        if (!ReadFile(input, id, sizeof(id), &bytes, nullptr) || bytes != sizeof(id) || id[511]) return 1;
        Devices devices;
        auto device = devices.current();
        if (identity(device.Get()) != id) return 1;
        ComPtr<IAudioEndpointVolume> volume;
        check(device->Activate(__uuidof(IAudioEndpointVolume), CLSCTX_ALL, nullptr,
            reinterpret_cast<void**>(volume.GetAddressOf())));
        BOOL muted = FALSE;
        check(volume->GetMute(&muted));
        MuteLease lease(muted != FALSE);
        if (lease.owned) check(volume->SetMute(TRUE, nullptr));
        if (WriteFile(output, "1", 1, &bytes, nullptr)) {
            for (;;) {
                DWORD available = 0;
                if (!PeekNamedPipe(input, nullptr, 0, nullptr, &available, nullptr) || available) break;
                if (SUCCEEDED(volume->GetMute(&muted))) lease.observe(muted != FALSE);
                Sleep(40);
            }
        }
        if (SUCCEEDED(volume->GetMute(&muted)) && lease.restore(muted != FALSE))
            check(volume->SetMute(FALSE, nullptr));
        return 0;
    } catch (...) { return 1; }
}

extern "C" void* rp_sound_open(wchar_t* id) noexcept {
    try {
        auto source = std::make_unique<Capture>();
        if (source->id.size() >= 512) return nullptr;
        std::copy(source->id.begin(), source->id.end(), id);
        return source.release();
    } catch (...) { return nullptr; }
}
extern "C" int rp_sound_next(Capture* source, unsigned char* out) noexcept {
    try { return source->next(out); } catch (...) { return -1; }
}
extern "C" void rp_sound_close(Capture* source) noexcept { delete source; }

// Offline impulse test. No endpoint or user volume is touched.
extern "C" unsigned rp_endpoint_check() noexcept {
    try { Devices d; return d.current().Get()!=nullptr ? 8u : 0u; }
    catch (...) { return 0; }
}
extern "C" int rp_sound_test() noexcept {
    try {
        MuteLease alreadyMuted(true), manual(false), disconnected(false);
        manual.observe(false);
        manual.observe(true);
        if (alreadyMuted.restore(true) || manual.restore(true) ||
            disconnected.restore(false) || !disconnected.restore(true)) return -1;
        Encoder encoder;
        std::unique_ptr<OpusDecoder, decltype(&opus_decoder_destroy)> decoder{
            opus_decoder_create(48000, 2, nullptr), opus_decoder_destroy};
        if (!decoder) return -1;
        std::array<float, 960> pcm{};
        pcm[0] = .8f;
        unsigned char out[400];
        int n = encoder.encode(pcm.data(), out);
        if (n != 160 || opus_decode_float(decoder.get(), out, n, pcm.data(), 480, 0) != 480) return -1;
        for (int i = 0; i < 480; ++i) if (pcm[i*2] > .1f) return i;
    } catch (...) {}
    return -1;
}

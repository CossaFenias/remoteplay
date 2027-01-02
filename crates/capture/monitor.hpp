// WGC isolates windows. DXGI duplication is strictly monitor-only.
namespace cap = winrt::Windows::Graphics::Capture;
namespace dx = winrt::Windows::Graphics::DirectX;

struct Monitor {
    unsigned kind = 0, acquired = 0;
    Target target_item{};
    unsigned cursor{};
    POINT pointer{};
    ULONGLONG moved{};
    bool cursor_control=false, visible=true;
    void update_cursor() {
        if (!cursor_control) return;
        POINT pos{};
        if (GetCursorPos(&pos) && (pos.x!=pointer.x || pos.y!=pointer.y)) {
            moved=GetTickCount64();
            pointer=pos;
        }
        bool show=cursor==1 || (!cursor && GetTickCount64()-moved<1800);
        if (visible!=show) {
            session.IsCursorCaptureEnabled(show);
            visible=show;
        }
    }
    UINT width{}, height{};
    com_ptr<ID3D11Device> device;
    com_ptr<ID3D11DeviceContext> context;
    com_ptr<IDXGIOutputDuplication> duplication;
    cap::Direct3D11CaptureFramePool pool{nullptr};
    cap::GraphicsCaptureSession session{nullptr};
    com_ptr<ID3D11VideoProcessorEnumerator> formats;
    com_ptr<ID3D11VideoProcessor> processor;
    com_ptr<ID3D11Texture2D> source, staging;
    bool ready = false;

    void close_pool() noexcept {
        try { if (session) session.Close(); } catch (...) {}
        try { if (pool) pool.Close(); } catch (...) {}
        session = nullptr;
        pool = nullptr;
    }
    ~Monitor() { close_pool(); }

    void open(unsigned choice, bool want_gpu, uintptr_t id, unsigned policy) {
        if (!choice && !want_gpu) return;
        check_hresult(D3D11CreateDevice(nullptr, D3D_DRIVER_TYPE_HARDWARE, nullptr,
            D3D11_CREATE_DEVICE_BGRA_SUPPORT | D3D11_CREATE_DEVICE_VIDEO_SUPPORT,
            nullptr, 0, D3D11_SDK_VERSION, device.put(), nullptr, context.put()));
        context.as<ID3D10Multithread>()->SetMultithreadProtected(TRUE);
        if (!choice) return;
        target_item=resolve_target(id);
        cursor=policy;
        auto selected=target_item.display;
        auto window=target_item.window;
        if (choice != 3) {
            try {
                if (!cap::GraphicsCaptureSession::IsSupported()) throw E_NOTIMPL;
                auto factory = winrt::get_activation_factory<cap::GraphicsCaptureItem, IGraphicsCaptureItemInterop>();
                cap::GraphicsCaptureItem item{nullptr};
                if (window) check_hresult(factory->CreateForWindow(window,winrt::guid_of<cap::GraphicsCaptureItem>(),winrt::put_abi(item)));
                else check_hresult(factory->CreateForMonitor(selected,winrt::guid_of<cap::GraphicsCaptureItem>(),winrt::put_abi(item)));
                auto size = item.Size();
                width = size.Width;
                height = size.Height;
                winrt::Windows::Foundation::IInspectable wrapper{nullptr};
                check_hresult(CreateDirect3D11DeviceFromDXGIDevice(device.as<IDXGIDevice>().get(),
                    reinterpret_cast<IInspectable**>(winrt::put_abi(wrapper))));
                pool = cap::Direct3D11CaptureFramePool::CreateFreeThreaded(
                    wrapper.as<dx::Direct3D11::IDirect3DDevice>(), dx::DirectXPixelFormat::B8G8R8A8UIntNormalized,2,size);
                session = pool.CreateCaptureSession(item);
                try {
                    session.IsCursorCaptureEnabled(cursor!=2);
                    visible=cursor!=2;
                    cursor_control=true;
                    update_cursor();
                } catch (...) { if (cursor) throw; cursor_control=false; }
                session.StartCapture();
                kind = 2;
                return;
            } catch (...) { close_pool(); if (choice == 2) throw; }
        }
        // A failed WGC startup may leave a partially initialized capture item.
        // Recheck the selected display before considering desktop duplication.
        if (window || cursor || !target_item.valid()) throw E_NOTIMPL;
        com_ptr<IDXGIAdapter> adapter;
        check_hresult(device.as<IDXGIDevice>()->GetAdapter(adapter.put()));
        for (UINT i=0;;++i) {
            com_ptr<IDXGIOutput> output;
            check_hresult(adapter->EnumOutputs(i,output.put()));
            DXGI_OUTPUT_DESC d{};
            check_hresult(output->GetDesc(&d));
            if (d.Monitor != selected) continue;
            if (d.Rotation != DXGI_MODE_ROTATION_IDENTITY) throw E_NOTIMPL;
            check_hresult(output.as<IDXGIOutput1>()->DuplicateOutput(device.get(),duplication.put()));
            DXGI_OUTDUPL_DESC desc{};
            duplication->GetDesc(&desc);
            width = desc.ModeDesc.Width;
            height = desc.ModeDesc.Height;
            kind = 3;
            return;
        }
    }

    com_ptr<ID3D11Texture2D> texture(UINT w, UINT h, DXGI_FORMAT fmt, bool cpu=false) {
        D3D11_TEXTURE2D_DESC d{};
        d.Width=w; d.Height=h; d.MipLevels=d.ArraySize=d.SampleDesc.Count=1;
        d.Format=fmt;
        d.Usage=cpu?D3D11_USAGE_STAGING:D3D11_USAGE_DEFAULT;
        d.CPUAccessFlags=cpu?D3D11_CPU_ACCESS_READ:0;
        d.BindFlags=cpu?0:D3D11_BIND_RENDER_TARGET;
        com_ptr<ID3D11Texture2D> t;
        check_hresult(device->CreateTexture2D(&d,nullptr,t.put()));
        return t;
    }

    void copy(ID3D11Texture2D* frame) {
        D3D11_TEXTURE2D_DESC d{};
        frame->GetDesc(&d);
        if (d.Width!=width || d.Height!=height || d.Format!=DXGI_FORMAT_B8G8R8A8_UNORM) throw E_FAIL;
        context->CopyResource(source.get(),frame);
        ++acquired;
        ready=true;
    }

    bool acquire() {
        if (!target_item.valid()) throw E_ACCESSDENIED;
        update_cursor();
        if (!source) source=texture(width,height,DXGI_FORMAT_B8G8R8A8_UNORM);
        if (kind==2) {
            for(int i=0;i<2;i++) {
                auto frame=pool.TryGetNextFrame();
                if (!frame) break;
                auto size=frame.ContentSize();
                if (size.Width!=int(width) || size.Height!=int(height)) throw E_FAIL;
                com_ptr<ID3D11Texture2D> t;
                auto access=frame.Surface().as<Windows::Graphics::DirectX::Direct3D11::IDirect3DDxgiInterfaceAccess>();
                check_hresult(access->GetInterface(__uuidof(ID3D11Texture2D),t.put_void()));
                copy(t.get());
                frame.Close();
            }
        } else {
            DXGI_OUTDUPL_FRAME_INFO data{};
            com_ptr<IDXGIResource> resource;
            HRESULT hr=duplication->AcquireNextFrame(0,&data,resource.put());
            if (hr!=DXGI_ERROR_WAIT_TIMEOUT) {
                check_hresult(hr);
                try { copy(resource.as<ID3D11Texture2D>().get()); }
                catch (...) { duplication->ReleaseFrame(); throw; }
                check_hresult(duplication->ReleaseFrame());
            }
        }
        return ready;
    }

    com_ptr<ID3D11Texture2D> convert() {
        auto video=device.as<ID3D11VideoDevice>();
        auto vc=context.as<ID3D11VideoContext>();
        if (!processor) {
            D3D11_VIDEO_PROCESSOR_CONTENT_DESC d{};
            d.InputFrameFormat=D3D11_VIDEO_FRAME_FORMAT_PROGRESSIVE;
            d.InputFrameRate=d.OutputFrameRate={Frames,1};
            d.InputWidth=width; d.InputHeight=height;
            d.OutputWidth=W; d.OutputHeight=H;
            d.Usage=D3D11_VIDEO_USAGE_PLAYBACK_NORMAL;
            check_hresult(video->CreateVideoProcessorEnumerator(&d,formats.put()));
            check_hresult(video->CreateVideoProcessor(formats.get(),0,processor.put()));
            // Android restores the source aspect from the authenticated catalogue.
            RECT rect{0,0,LONG(W),LONG(H)};
            vc->VideoProcessorSetStreamDestRect(processor.get(),0,TRUE,&rect);
            D3D11_VIDEO_COLOR black{};
            black.RGBA.A=1.f;
            vc->VideoProcessorSetOutputBackgroundColor(processor.get(),FALSE,&black);
        }
        auto out=texture(W,H,DXGI_FORMAT_NV12);
        D3D11_VIDEO_PROCESSOR_INPUT_VIEW_DESC in{};
        in.ViewDimension=D3D11_VPIV_DIMENSION_TEXTURE2D;
        D3D11_VIDEO_PROCESSOR_OUTPUT_VIEW_DESC target{};
        target.ViewDimension=D3D11_VPOV_DIMENSION_TEXTURE2D;
        com_ptr<ID3D11VideoProcessorInputView> read;
        com_ptr<ID3D11VideoProcessorOutputView> write;
        check_hresult(video->CreateVideoProcessorInputView(source.get(),formats.get(),&in,read.put()));
        check_hresult(video->CreateVideoProcessorOutputView(out.get(),formats.get(),&target,write.put()));
        D3D11_VIDEO_PROCESSOR_STREAM stream{};
        stream.Enable=TRUE; stream.pInputSurface=read.get();
        check_hresult(vc->VideoProcessorBlt(processor.get(),write.get(),0,1,&stream));
        return out;
    }

    void download(ID3D11Texture2D* nv12, BYTE* dst) {
        if (!staging) staging=texture(W,H,DXGI_FORMAT_NV12,true);
        context->CopyResource(staging.get(),nv12);
        D3D11_MAPPED_SUBRESOURCE map{};
        check_hresult(context->Map(staging.get(),0,D3D11_MAP_READ,0,&map));
        for (UINT y=0;y<H*3/2;y++) memcpy(dst+y*W,static_cast<BYTE*>(map.pData)+y*map.RowPitch,W);
        context->Unmap(staging.get(),0);
    }
};

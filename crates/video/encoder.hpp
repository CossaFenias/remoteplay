// NV12 test signal with a travelling bar and a six-digit frame counter.
inline void pattern(BYTE* dst, UINT frame) {
    memset(dst,32,W*H);
    memset(dst+W*H,128,W*H/2);
    for (UINT y=0;y<H;y++) memset(dst+y*W+(frame*6)%(W-24),175,24);
    constexpr UINT glyphs[]={0x7b6f,0x2492,0x73e7,0x73cf,0x5bc9,0x79cf,0x79ef,0x7249,0x7bef,0x7bcf};
    for (int digit=5;digit>=0;--digit,frame/=10) {
        UINT bits=glyphs[frame%10];
        for (int i=0;i<15;++i) if (bits & (1<<(14-i)))
            for (int y=0;y<28;y++)
                memset(dst+((H-160)/2+32*(i/3)+y)*W+(W-736)/2+128*digit+(i%3)*32,235,28);
    }
}

struct Encoder {
    bool hardware=false;
    unsigned vendor=0;
    com_ptr<IMFTransform> transform;
    com_ptr<IMFDXGIDeviceManager> manager;
    com_ptr<IMFMediaEventGenerator> events;
    com_ptr<IMFActivate> activation;
    std::vector<BYTE> bytes = std::vector<BYTE>(W*H*3/2);
    unsigned needs=0, available=0;

    ~Encoder() {
        if (transform) transform->ProcessMessage(MFT_MESSAGE_COMMAND_FLUSH,0);
        if (activation) activation->ShutdownObject();
    }
    void option(const GUID& key, ULONG value, bool required, bool boolean=false) {
        auto codec=transform.try_as<ICodecAPI>();
        VARIANT v{};
        if (boolean) {v.vt=VT_BOOL; v.boolVal=value?VARIANT_TRUE:VARIANT_FALSE;}
        else {v.vt=VT_UI4; v.ulVal=value;}
        HRESULT hr=codec?codec->SetValue(&key,&v):E_NOTIMPL;
        if (required) check_hresult(hr);
    }
    static com_ptr<IMFMediaType> format(GUID subtype) {
        com_ptr<IMFMediaType> t;
        check_hresult(MFCreateMediaType(t.put()));
        check_hresult(t->SetGUID(MF_MT_MAJOR_TYPE,MFMediaType_Video));
        check_hresult(t->SetGUID(MF_MT_SUBTYPE,subtype));
        check_hresult(MFSetAttributeSize(t.get(),MF_MT_FRAME_SIZE,W,H));
        check_hresult(MFSetAttributeRatio(t.get(),MF_MT_FRAME_RATE,Frames,1));
        check_hresult(MFSetAttributeRatio(t.get(),MF_MT_PIXEL_ASPECT_RATIO,1,1));
        check_hresult(t->SetUINT32(MF_MT_INTERLACE_MODE,MFVideoInterlace_Progressive));
        return t;
    }
    void open(Monitor& m, unsigned mode, unsigned opts) {
        hardware=mode!=2;
        MFT_REGISTER_TYPE_INFO input{MFMediaType_Video,MFVideoFormat_NV12};
        MFT_REGISTER_TYPE_INFO output{MFMediaType_Video,Hevc?MFVideoFormat_HEVC:MFVideoFormat_H264};
        IMFActivate** list=nullptr;
        UINT32 count=0;
        check_hresult(MFTEnumEx(MFT_CATEGORY_VIDEO_ENCODER,
            (hardware?MFT_ENUM_FLAG_HARDWARE:MFT_ENUM_FLAG_SYNCMFT)|MFT_ENUM_FLAG_SORTANDFILTER,
            &input,&output,&list,&count));
        for (UINT32 i=0;i<count;++i) {
            if (i==((opts>>8)&15)) activation.attach(list[i]); else list[i]->Release();
        }
        CoTaskMemFree(list);
        if (!activation) throw E_NOTIMPL;
        if (hardware) {
            wchar_t name[256]{};
            if (SUCCEEDED(activation->GetString(MFT_FRIENDLY_NAME_Attribute,name,256,nullptr))) {
                std::wstring label(name);
                if (label.find(L"Intel")!=label.npos) vendor=1;
                else if (label.find(L"NVIDIA")!=label.npos) vendor=2;
                else if (label.find(L"AMD")!=label.npos) vendor=3;
            }
        }
        check_hresult(activation->ActivateObject(__uuidof(IMFTransform),transform.put_void()));
        com_ptr<IMFAttributes> attrs;
        if (hardware) {
            check_hresult(transform->GetAttributes(attrs.put()));
            check_hresult(attrs->SetUINT32(MF_TRANSFORM_ASYNC_UNLOCK,TRUE));
            events=transform.as<IMFMediaEventGenerator>();
            UINT reset=0;
            check_hresult(MFCreateDXGIDeviceManager(&reset,manager.put()));
            check_hresult(manager->ResetDevice(m.device.get(),reset));
            check_hresult(transform->ProcessMessage(MFT_MESSAGE_SET_D3D_MANAGER,reinterpret_cast<ULONG_PTR>(manager.get())));
        }
        auto out=format(output.guidSubtype);
        check_hresult(out->SetUINT32(MF_MT_AVG_BITRATE,Mbps*1000000));
        check_hresult(out->SetUINT32(MF_MT_MPEG2_PROFILE,Hevc?1u:UINT((opts&2)?eAVEncH264VProfile_Main:eAVEncH264VProfile_Base)));
        option(CODECAPI_AVLowLatencyMode,!(opts&4),opts&4,true);
        option(CODECAPI_AVEncMPVDefaultBPictureCount,0,false);
        option(CODECAPI_AVEncMPVGOPSize,(opts&8)?Frames/2:Frames,opts&8);
        option(CODECAPI_AVEncCommonQualityVsSpeed,(opts&16)?70:30,opts&16);
        option(CODECAPI_AVEncCommonRateControlMode,(opts&32)?eAVEncCommonRateControlMode_PeakConstrainedVBR:eAVEncCommonRateControlMode_CBR,opts&32);
        check_hresult(transform->SetOutputType(0,out.get(),0));
        auto in=format(MFVideoFormat_NV12);
        check_hresult(in->SetUINT32(MF_MT_DEFAULT_STRIDE,W));
        check_hresult(transform->SetInputType(0,in.get(),0));
        check_hresult(transform->ProcessMessage(MFT_MESSAGE_NOTIFY_BEGIN_STREAMING,0));
        check_hresult(transform->ProcessMessage(MFT_MESSAGE_NOTIFY_START_OF_STREAM,0));
    }

    void poll() {
        if (!events) return;
        for (int i=0;i<16;i++) {
            com_ptr<IMFMediaEvent> ev;
            HRESULT hr=events->GetEvent(MF_EVENT_FLAG_NO_WAIT,ev.put());
            if (hr==MF_E_NO_EVENTS_AVAILABLE) break;
            check_hresult(hr);
            MediaEventType type{};
            check_hresult(ev->GetStatus(&hr));
            check_hresult(hr);
            check_hresult(ev->GetType(&type));
            if (type==METransformNeedInput) ++needs;
            if (type==METransformHaveOutput) ++available;
            if (type==MEError) throw E_FAIL;
        }
    }

    void feed(Monitor& m, unsigned frame) {
        auto begin=Tick::now();
        if (m.kind && !m.acquire()) return;
        auto acquired=Tick::now();
        if (m.kind) phases[0]=micros(acquired-begin);
        com_ptr<ID3D11Texture2D> texture;
        if (m.kind) texture=m.convert();
        else { pattern(bytes.data(),frame); ++m.acquired; }
        if (m.kind) phases[1]=micros(Tick::now()-acquired);
        com_ptr<IMFMediaBuffer> buffer;
        if (hardware) {
            if (!texture) {
                texture=m.texture(W,H,DXGI_FORMAT_NV12);
                m.context->UpdateSubresource(texture.get(),0,nullptr,bytes.data(),W,0);
            }
            check_hresult(MFCreateDXGISurfaceBuffer(__uuidof(ID3D11Texture2D),texture.get(),0,FALSE,buffer.put()));
        } else {
            if (texture) m.download(texture.get(),bytes.data());
            check_hresult(MFCreateMemoryBuffer(DWORD(bytes.size()),buffer.put()));
            BYTE* ptr=nullptr;
            check_hresult(buffer->Lock(&ptr,nullptr,nullptr));
            memcpy(ptr,bytes.data(),bytes.size());
            check_hresult(buffer->Unlock());
        }
        check_hresult(buffer->SetCurrentLength(DWORD(bytes.size())));
        com_ptr<IMFSample> sample;
        check_hresult(MFCreateSample(sample.put()));
        check_hresult(sample->AddBuffer(buffer.get()));
        check_hresult(sample->SetSampleTime(frame*10000000LL/Frames));
        check_hresult(sample->SetSampleDuration(10000000/Frames));
        HRESULT hr=transform->ProcessInput(0,sample.get(),0);
        if (hr!=MF_E_NOTACCEPTING) {
            check_hresult(hr);
            if (hardware) --needs;
        }
    }

    int step(Monitor& m, unsigned frame, BYTE* dst, unsigned* sync) {
        poll();
        if (!hardware || needs) feed(m,frame);
        poll();
        if (hardware && !available) return 0;
        MFT_OUTPUT_STREAM_INFO info{};
        check_hresult(transform->GetOutputStreamInfo(0,&info));
        com_ptr<IMFSample> sample;
        if (!(info.dwFlags & MFT_OUTPUT_STREAM_PROVIDES_SAMPLES)) {
            if (info.cbSize>8*1024*1024) throw E_FAIL;
            check_hresult(MFCreateSample(sample.put()));
            com_ptr<IMFMediaBuffer> buf;
            check_hresult(MFCreateMemoryBuffer(std::max<DWORD>(info.cbSize,Capacity),buf.put()));
            check_hresult(sample->AddBuffer(buf.get()));
        }
        MFT_OUTPUT_DATA_BUFFER output{};
        output.pSample=sample.get();
        DWORD flags=0;
        HRESULT hr=transform->ProcessOutput(0,1,&output,&flags);
        if (hardware) --available;
        if (output.pEvents) output.pEvents->Release();
        if (output.pSample!=sample.get()) sample.attach(output.pSample);
        if (hr==MF_E_TRANSFORM_NEED_MORE_INPUT) return 0;
        if (hr==MF_E_TRANSFORM_STREAM_CHANGE) {
            com_ptr<IMFMediaType> changed;
            check_hresult(transform->GetOutputAvailableType(0,0,changed.put()));
            check_hresult(transform->SetOutputType(0,changed.get(),0));
            return 0;
        }
        check_hresult(hr);
        if (!sample) return 0;
        com_ptr<IMFMediaBuffer> data;
        check_hresult(sample->ConvertToContiguousBuffer(data.put()));
        DWORD len=0;
        check_hresult(data->GetCurrentLength(&len));
        if (!len || len>Capacity) throw E_FAIL;
        BYTE* ptr=nullptr;
        check_hresult(data->Lock(&ptr,nullptr,nullptr));
        memcpy(dst,ptr,len);
        check_hresult(data->Unlock());
        // Preserve in-band parameter sets and prepend missing ones to an IDR.
        bool sps=false,idr=false;
        for (DWORD i=0;i+3<len;i++) if (!dst[i]&&!dst[i+1]&&dst[i+2]==1) {
            auto type=Hevc?((dst[i+3]>>1)&63):(dst[i+3]&31);
            if (type==(Hevc?32:7)) sps=true;
            if (Hevc?(type==19 || type==20):type==5) idr=true;
        }
        if (idr && !sps) {
            com_ptr<IMFMediaType> current;
            check_hresult(transform->GetOutputCurrentType(0,current.put()));
            UINT32 n=0;
            check_hresult(current->GetBlobSize(MF_MT_MPEG_SEQUENCE_HEADER,&n));
            if (!n || n>Capacity-len) throw E_FAIL;
            memmove(dst+n,dst,len);
            check_hresult(current->GetBlob(MF_MT_MPEG_SEQUENCE_HEADER,dst,n,nullptr));
            len+=n;
        }
        *sync=idr;
        return int(len);
    }
};

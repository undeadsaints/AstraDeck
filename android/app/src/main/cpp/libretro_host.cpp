#include <jni.h>

#include <aaudio/AAudio.h>
#include <android/log.h>
#include <dlfcn.h>
#include <unistd.h>
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl3.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <map>
#include <mutex>
#include <string>
#include <vector>

#include "libretro.h"

#define LOG_TAG "AstraDeckCore"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct Host {
    void *core = nullptr;

    // libretro entry points
    void (*retro_init)() = nullptr;
    void (*retro_deinit)() = nullptr;
    unsigned (*retro_api_version)() = nullptr;
    void (*retro_set_environment)(retro_environment_t) = nullptr;
    void (*retro_set_video_refresh)(retro_video_refresh_t) = nullptr;
    void (*retro_set_audio_sample)(retro_audio_sample_t) = nullptr;
    void (*retro_set_audio_sample_batch)(retro_audio_sample_batch_t) = nullptr;
    void (*retro_set_input_poll)(retro_input_poll_t) = nullptr;
    void (*retro_set_input_state)(retro_input_state_t) = nullptr;
    void (*retro_set_controller_port_device)(unsigned, unsigned) = nullptr;
    void (*retro_reset)() = nullptr;
    void (*retro_run)() = nullptr;
    bool (*retro_load_game)(const retro_game_info *) = nullptr;
    void (*retro_unload_game)() = nullptr;
    void (*retro_get_system_info)(retro_system_info *) = nullptr;
    void (*retro_get_system_av_info)(retro_system_av_info *) = nullptr;
    size_t (*retro_get_memory_size)(unsigned) = nullptr;
    void *(*retro_get_memory_data)(unsigned) = nullptr;
    size_t (*retro_serialize_size)() = nullptr;
    bool (*retro_serialize)(void *, size_t) = nullptr;
    bool (*retro_unserialize)(const void *, size_t) = nullptr;

    std::string systemDir;
    std::string saveDir;
    std::string savePath;

    // Some cores, Mupen64Plus-Next included, ask the frontend to supply the
    // ROM bytes instead of opening the path themselves.
    bool needFullpath = true;
    std::vector<uint8_t> romData;

    // Video: software frames converted to Android-friendly RGBA bytes.
    std::vector<uint32_t> pixels;
    unsigned frameWidth = 0;
    unsigned frameHeight = 0;
    unsigned pixelFormat = RETRO_PIXEL_FORMAT_0RGB1555;

    // Hardware rendering. Cores such as Mupen64Plus-Next and PPSSPP only
    // speak GLES to the frontend. We give them an off-screen pbuffer context
    // and an FBO, then read the finished frame back into `pixels` so the
    // existing Surface presenter keeps working unchanged.
    bool hwRender = false;
    bool hwContextReady = false;
    bool hwFrameValid = false;
    retro_hw_render_callback hwCallback{};
    EGLDisplay eglDisplay = EGL_NO_DISPLAY;
    EGLContext eglContext = EGL_NO_CONTEXT;
    EGLSurface eglSurface = EGL_NO_SURFACE;
    GLuint hwTexture = 0;
    GLuint hwFbo = 0;
    unsigned hwWidth = 0;
    unsigned hwHeight = 0;
    std::vector<uint8_t> hwPixels;

    std::atomic<uint32_t> buttons{0};
    std::atomic<int16_t> axisX{0};
    std::atomic<int16_t> axisY{0};
    std::atomic<int16_t> axisRX{0};
    std::atomic<int16_t> axisRY{0};

    // Libretro controller-port device (RETRO_DEVICE_JOYPAD by default). PCSX
    // needs RETRO_DEVICE_PSE_DUALSHOCK before its pad reports analog sticks,
    // L2/R2 and L3/R3.
    std::atomic<unsigned> portDevice{RETRO_DEVICE_JOYPAD};

    // Audio ring buffer. Single producer (core frame thread) and single
    // consumer (AAudio callback), guarded by a short-lived mutex.
    AAudioStream *audio = nullptr;
    std::mutex audioMutex;
    std::vector<int16_t> audioRing;
    size_t audioRead = 0;
    size_t audioWrite = 0;
    size_t audioCount = 0;
    bool audioPaused = false;

    std::map<std::string, std::string> variables;
    double fps = 60.0;
    std::atomic<bool> shutdownRequested{false};
};

Host *gHost = nullptr;

int logPriority(enum retro_log_level level) {
    switch (level) {
        case RETRO_LOG_DEBUG:
            return ANDROID_LOG_DEBUG;
        case RETRO_LOG_INFO:
            return ANDROID_LOG_INFO;
        case RETRO_LOG_WARN:
            return ANDROID_LOG_WARN;
        case RETRO_LOG_ERROR:
            return ANDROID_LOG_ERROR;
        default:
            return ANDROID_LOG_INFO;
    }
}

void coreLog(enum retro_log_level level, const char *fmt, ...) {
    va_list args;
    va_start(args, fmt);
    __android_log_vprint(logPriority(level), LOG_TAG, fmt, args);
    va_end(args);
}

inline uint32_t rgba(uint8_t r, uint8_t g, uint8_t b) {
    // Bitmap.Config.ARGB_8888 expects R,G,B,A bytes in memory. On a
    // little-endian device that is the word 0xAABBGGRR.
    return 0xFF000000u | (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
}

uintptr_t currentFramebuffer() {
    return gHost != nullptr ? static_cast<uintptr_t>(gHost->hwFbo) : 0;
}

retro_proc_address_t hardwareProcAddress(const char *name) {
    auto symbol = reinterpret_cast<retro_proc_address_t>(eglGetProcAddress(name));
    if (symbol == nullptr) {
        symbol = reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT, name));
    }
    return symbol;
}

bool initEgl(Host *host, enum retro_hw_context_type type, unsigned major) {
    if (host->eglDisplay != EGL_NO_DISPLAY) return true;

    int clientVersion = 2;
    if (type == RETRO_HW_CONTEXT_OPENGLES3 ||
        (type == RETRO_HW_CONTEXT_OPENGLES_VERSION && major >= 3)) {
        clientVersion = 3;
    }

    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY) {
        LOGE("eglGetDisplay failed");
        return false;
    }
    if (eglInitialize(display, nullptr, nullptr) != EGL_TRUE) {
        LOGE("eglInitialize failed: 0x%x", eglGetError());
        eglTerminate(display);
        return false;
    }

    const EGLint renderable = clientVersion >= 3
        ? EGL_OPENGL_ES3_BIT_KHR
        : EGL_OPENGL_ES2_BIT;
    const EGLint configAttrs[] = {
        EGL_RENDERABLE_TYPE, renderable,
        EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 24,
        EGL_STENCIL_SIZE, 8,
        EGL_NONE,
    };
    EGLConfig config = nullptr;
    EGLint configCount = 0;
    if (eglChooseConfig(display, configAttrs, &config, 1, &configCount) != EGL_TRUE ||
        configCount < 1 || config == nullptr) {
        LOGE("no EGL config for ES%d", clientVersion);
        eglTerminate(display);
        return false;
    }

    const EGLint contextAttrs[] = {
        EGL_CONTEXT_CLIENT_VERSION, clientVersion,
        EGL_NONE,
    };
    EGLContext context = eglCreateContext(display, config, EGL_NO_CONTEXT, contextAttrs);
    if (context == EGL_NO_CONTEXT) {
        LOGE("eglCreateContext ES%d failed: 0x%x", clientVersion, eglGetError());
        eglTerminate(display);
        return false;
    }
    const EGLint surfaceAttrs[] = {EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE};
    EGLSurface surface = eglCreatePbufferSurface(display, config, surfaceAttrs);
    if (surface == EGL_NO_SURFACE) {
        LOGE("eglCreatePbufferSurface failed: 0x%x", eglGetError());
        eglDestroyContext(display, context);
        eglTerminate(display);
        return false;
    }
    if (eglMakeCurrent(display, surface, surface, context) != EGL_TRUE) {
        LOGE("eglMakeCurrent failed: 0x%x", eglGetError());
        eglDestroySurface(display, surface);
        eglDestroyContext(display, context);
        eglTerminate(display);
        return false;
    }

    host->eglDisplay = display;
    host->eglContext = context;
    host->eglSurface = surface;
    LOGI("EGL ES%d context ready", clientVersion);
    return true;
}

bool ensureHwTarget(Host *host, unsigned width, unsigned height) {
    if (width == 0 || height == 0) return false;
    if (host->hwFbo != 0 && host->hwWidth >= width && host->hwHeight >= height) {
        return true;
    }

    GLuint texture = 0;
    GLuint fbo = 0;
    glGenTextures(1, &texture);
    glBindTexture(GL_TEXTURE_2D, texture);
    glTexImage2D(
        GL_TEXTURE_2D, 0, GL_RGBA, static_cast<GLsizei>(width),
        static_cast<GLsizei>(height), 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);

    glGenFramebuffers(1, &fbo);
    glBindFramebuffer(GL_FRAMEBUFFER, fbo);
    glFramebufferTexture2D(
        GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
    if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) {
        LOGE("hardware framebuffer is incomplete");
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDeleteFramebuffers(1, &fbo);
        glDeleteTextures(1, &texture);
        return false;
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);

    if (host->hwFbo != 0) glDeleteFramebuffers(1, &host->hwFbo);
    if (host->hwTexture != 0) glDeleteTextures(1, &host->hwTexture);
    host->hwTexture = texture;
    host->hwFbo = fbo;
    host->hwWidth = width;
    host->hwHeight = height;
    LOGI("hardware target %ux%u", width, height);
    return true;
}

bool prepareHwRender(Host *host, const retro_system_av_info &av) {
    if (!initEgl(host, host->hwCallback.context_type, host->hwCallback.version_major)) {
        return false;
    }
    unsigned width = std::max(av.geometry.max_width, av.geometry.base_width);
    unsigned height = std::max(av.geometry.max_height, av.geometry.base_height);
    width = std::min(std::max(width, 640u), 2048u);
    height = std::min(std::max(height, 480u), 1024u);
    if (!ensureHwTarget(host, width, height)) return false;

    if (host->hwCallback.context_reset != nullptr) {
        host->hwCallback.context_reset();
        host->hwContextReady = true;
    }
    // Hand the context to the render thread; only one thread may own it.
    eglMakeCurrent(host->eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    LOGI("hardware rendering ready at %ux%u", host->hwWidth, host->hwHeight);
    return true;
}

void destroyHwRender(Host *host) {
    if (host->eglDisplay == EGL_NO_DISPLAY) return;
    eglMakeCurrent(
        host->eglDisplay, host->eglSurface, host->eglSurface, host->eglContext);
    if (host->hwContextReady && host->hwCallback.context_destroy != nullptr) {
        host->hwCallback.context_destroy();
    }
    if (host->hwFbo != 0) {
        glDeleteFramebuffers(1, &host->hwFbo);
        host->hwFbo = 0;
    }
    if (host->hwTexture != 0) {
        glDeleteTextures(1, &host->hwTexture);
        host->hwTexture = 0;
    }
    eglMakeCurrent(
        host->eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    if (host->eglSurface != EGL_NO_SURFACE) {
        eglDestroySurface(host->eglDisplay, host->eglSurface);
        host->eglSurface = EGL_NO_SURFACE;
    }
    if (host->eglContext != EGL_NO_CONTEXT) {
        eglDestroyContext(host->eglDisplay, host->eglContext);
        host->eglContext = EGL_NO_CONTEXT;
    }
    eglTerminate(host->eglDisplay);
    host->eglDisplay = EGL_NO_DISPLAY;
    host->hwRender = false;
    host->hwContextReady = false;
    host->hwFrameValid = false;
}

void videoRefresh(const void *data, unsigned width, unsigned height, size_t pitch) {
    Host *host = gHost;
    if (host == nullptr) return;
    if (data == RETRO_HW_FRAME_BUFFER_VALID) {
        host->frameWidth = width;
        host->frameHeight = height;
        host->hwFrameValid = true;
        return;
    }
    host->hwFrameValid = false;
    if (data == nullptr || width == 0 || height == 0) return;

    host->frameWidth = width;
    host->frameHeight = height;
    host->pixels.resize(static_cast<size_t>(width) * height);

    const auto format = host->pixelFormat;
    for (unsigned y = 0; y < height; ++y) {
        const auto *row = reinterpret_cast<const uint8_t *>(data) + y * pitch;
        uint32_t *dst = host->pixels.data() + static_cast<size_t>(y) * width;
        if (format == RETRO_PIXEL_FORMAT_XRGB8888) {
            const auto *src = reinterpret_cast<const uint32_t *>(row);
            for (unsigned x = 0; x < width; ++x) {
                const uint32_t p = src[x];
                dst[x] = rgba((p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF);
            }
        } else {
            const auto *src = reinterpret_cast<const uint16_t *>(row);
            for (unsigned x = 0; x < width; ++x) {
                const uint32_t p = src[x];
                uint8_t r;
                uint8_t g;
                uint8_t b;
                if (format == RETRO_PIXEL_FORMAT_RGB565) {
                    const uint8_t r5 = (p >> 11) & 0x1F;
                    const uint8_t g6 = (p >> 5) & 0x3F;
                    const uint8_t b5 = p & 0x1F;
                    r = static_cast<uint8_t>((r5 << 3) | (r5 >> 2));
                    g = static_cast<uint8_t>((g6 << 2) | (g6 >> 4));
                    b = static_cast<uint8_t>((b5 << 3) | (b5 >> 2));
                } else {
                    const uint8_t r5 = (p >> 10) & 0x1F;
                    const uint8_t g5 = (p >> 5) & 0x1F;
                    const uint8_t b5 = p & 0x1F;
                    r = static_cast<uint8_t>((r5 << 3) | (r5 >> 2));
                    g = static_cast<uint8_t>((g5 << 3) | (g5 >> 2));
                    b = static_cast<uint8_t>((b5 << 3) | (b5 >> 2));
                }
                dst[x] = rgba(r, g, b);
            }
        }
    }
}

void pushAudio(const int16_t *samples, size_t sampleCount) {
    Host *host = gHost;
    if (host == nullptr || host->audioRing.empty()) return;
    std::lock_guard<std::mutex> lock(host->audioMutex);
    const size_t capacity = host->audioRing.size();
    for (size_t i = 0; i < sampleCount; ++i) {
        host->audioRing[host->audioWrite] = samples[i];
        host->audioWrite = (host->audioWrite + 1) % capacity;
        if (host->audioCount < capacity) {
            ++host->audioCount;
        } else {
            host->audioRead = (host->audioRead + 1) % capacity;
        }
    }
}

void audioSample(int16_t left, int16_t right) {
    const int16_t pair[2] = {left, right};
    pushAudio(pair, 2);
}

size_t audioSampleBatch(const int16_t *data, size_t frames) {
    if (data != nullptr && frames > 0) pushAudio(data, frames * 2);
    return frames;
}

void inputPoll() {}

int16_t inputState(unsigned port, unsigned device, unsigned index, unsigned id) {
    Host *host = gHost;
    if (host == nullptr || port != 0) return 0;

    // Subclassed devices (PCSX's RETRO_DEVICE_PSE_DUALSHOCK, for example) keep
    // their base type in the low byte. Compare against that so a core asking
    // for a DualShock still receives joypad buttons and analog axes.
    const unsigned base = device & RETRO_DEVICE_MASK;
    if (base == RETRO_DEVICE_JOYPAD) {
        const uint32_t mask = host->buttons.load(std::memory_order_relaxed);
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) {
            return static_cast<int16_t>(mask & 0xFFFFu);
        }
        if (index == 0 && id < 32) return (mask >> id) & 1u;
        return 0;
    }
    if (base == RETRO_DEVICE_ANALOG) {
        if (id == RETRO_DEVICE_ID_ANALOG_X) {
            if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) return host->axisX.load();
            if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) return host->axisRX.load();
        } else if (id == RETRO_DEVICE_ID_ANALOG_Y) {
            if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) return host->axisY.load();
            if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) return host->axisRY.load();
        }
    }
    return 0;
}

aaudio_data_callback_result_t audioCallback(
        AAudioStream *stream,
        void *userData,
        void *audioData,
        int32_t numFrames) {
    (void) stream;
    auto *host = static_cast<Host *>(userData);
    auto *out = static_cast<int16_t *>(audioData);
    const size_t requested = static_cast<size_t>(numFrames) * 2;
    size_t written = 0;
    if (host != nullptr) {
        std::lock_guard<std::mutex> lock(host->audioMutex);
        const size_t capacity = host->audioRing.size();
        while (written < requested && host->audioCount > 0 && capacity > 0) {
            out[written++] = host->audioRing[host->audioRead];
            host->audioRead = (host->audioRead + 1) % capacity;
            --host->audioCount;
        }
    }
    while (written < requested) out[written++] = 0;
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

bool environment(unsigned cmd, void *data) {
    Host *host = gHost;
    if (host == nullptr) return false;

    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            if (data == nullptr) return false;
            host->pixelFormat = *static_cast<const enum retro_pixel_format *>(data);
            return host->pixelFormat == RETRO_PIXEL_FORMAT_0RGB1555 ||
                   host->pixelFormat == RETRO_PIXEL_FORMAT_RGB565 ||
                   host->pixelFormat == RETRO_PIXEL_FORMAT_XRGB8888;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data != nullptr) *static_cast<bool *>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (data != nullptr) *static_cast<const char **>(data) = host->systemDir.c_str();
            return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (data != nullptr) *static_cast<const char **>(data) = host->saveDir.c_str();
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE: {
            if (data == nullptr) return false;
            auto *callback = static_cast<retro_log_callback *>(data);
            callback->log = coreLog;
            return true;
        }
        case RETRO_ENVIRONMENT_SET_VARIABLES: {
            const auto *vars = static_cast<const retro_variable *>(data);
            while (vars != nullptr && vars->key != nullptr) {
                std::string value = vars->value != nullptr ? vars->value : "";
                const size_t separator = value.find("; ");
                if (separator != std::string::npos) value = value.substr(separator + 2);
                const size_t bar = value.find('|');
                if (bar != std::string::npos) value = value.substr(0, bar);
                host->variables[vars->key] = value;
                ++vars;
            }
            return true;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto *var = static_cast<retro_variable *>(data);
            if (var == nullptr || var->key == nullptr) return false;
            const auto it = host->variables.find(var->key);
            if (it == host->variables.end()) return false;
            var->value = it->second.c_str();
            return true;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data != nullptr) *static_cast<bool *>(data) = false;
            return true;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            if (data != nullptr) *static_cast<bool *>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_INPUT_MAX_USERS:
            if (data != nullptr) *static_cast<unsigned *>(data) = 1;
            return true;
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_GEOMETRY:
        case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        case RETRO_ENVIRONMENT_SET_PERFORMANCE_LEVEL:
            return true;
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE:
            if (data != nullptr) *static_cast<int *>(data) = 3;
            return true;
        case RETRO_ENVIRONMENT_GET_LANGUAGE:
            if (data != nullptr) *static_cast<unsigned *>(data) = RETRO_LANGUAGE_ENGLISH;
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER: {
            auto *callback = static_cast<retro_hw_render_callback *>(data);
            if (callback == nullptr) return false;
            const auto type = callback->context_type;
            if (type != RETRO_HW_CONTEXT_OPENGLES2 &&
                type != RETRO_HW_CONTEXT_OPENGLES3 &&
                type != RETRO_HW_CONTEXT_OPENGLES_VERSION) {
                LOGE("core asked for unsupported hardware context %d", static_cast<int>(type));
                return false;
            }
            host->hwCallback = *callback;
            host->hwCallback.get_current_framebuffer = currentFramebuffer;
            host->hwCallback.get_proc_address = hardwareProcAddress;
            host->hwRender = true;
            *callback = host->hwCallback;
            LOGI("core requested hardware rendering (context %d)", static_cast<int>(type));
            return true;
        }
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (data != nullptr) {
                *static_cast<enum retro_hw_context_type *>(data) =
                    RETRO_HW_CONTEXT_OPENGLES3;
            }
            return true;
        case RETRO_ENVIRONMENT_SET_HW_SHARED_CONTEXT:
            return false;
        case RETRO_ENVIRONMENT_GET_HW_RENDER_INTERFACE:
            return false;
        case RETRO_ENVIRONMENT_SHUTDOWN:
            host->shutdownRequested = true;
            return true;
        case RETRO_ENVIRONMENT_SET_MESSAGE: {
            const auto *message = static_cast<const retro_message *>(data);
            if (message != nullptr && message->msg != nullptr) {
                LOGI("core message: %s", message->msg);
            }
            return true;
        }
        default:
            return false;
    }
}

template<typename T>
bool resolve(void *handle, const char *name, T &out) {
    out = reinterpret_cast<T>(dlsym(handle, name));
    if (out == nullptr) LOGE("missing core symbol: %s", name);
    return out != nullptr;
}

std::string sanitizeError(const char *prefix, const char *detail) {
    std::string message = prefix != nullptr ? prefix : "Core error";
    if (detail != nullptr && detail[0] != '\0') {
        message += ": ";
        message += detail;
    }
    return message;
}

bool ensureAudio(Host *host, double sampleRate) {
    if (host == nullptr) return false;
    if (host->audio != nullptr) return true;

    const int32_t rate = sampleRate >= 8000.0 && sampleRate <= 192000.0
                         ? static_cast<int32_t>(std::lround(sampleRate))
                         : 48000;
    host->audioRing.assign(static_cast<size_t>(rate) * 4, 0);
    host->audioRead = 0;
    host->audioWrite = 0;
    host->audioCount = 0;

    AAudioStreamBuilder *builder = nullptr;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK || builder == nullptr) {
        LOGE("AAudio_createStreamBuilder failed");
        return false;
    }
    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSampleRate(builder, rate);
    AAudioStreamBuilder_setFramesPerDataCallback(builder, 256);
    AAudioStreamBuilder_setDataCallback(builder, audioCallback, host);

    AAudioStream *stream = nullptr;
    const aaudio_result_t result = AAudioStreamBuilder_openStream(builder, &stream);
    AAudioStreamBuilder_delete(builder);
    if (result != AAUDIO_OK || stream == nullptr) {
        LOGE("AAudio open failed: %s", AAudio_convertResultToText(result));
        return false;
    }
    host->audio = stream;
    const aaudio_result_t started = AAudioStream_requestStart(stream);
    if (started != AAUDIO_OK) {
        LOGE("AAudio start failed: %s", AAudio_convertResultToText(started));
        AAudioStream_close(stream);
        host->audio = nullptr;
        return false;
    }
    LOGI("audio stream ready at %d Hz", rate);
    return true;
}

void writeSaveRam(Host *host) {
    if (host == nullptr || host->retro_get_memory_size == nullptr ||
        host->retro_get_memory_data == nullptr || host->savePath.empty()) {
        return;
    }
    const size_t size = host->retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    void *data = host->retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    if (size == 0 || data == nullptr) return;
    const std::string temp = host->savePath + ".tmp";
    FILE *file = fopen(temp.c_str(), "wb");
    if (file == nullptr) {
        LOGE("could not open save file: %s", temp.c_str());
        return;
    }
    const size_t written = fwrite(data, 1, size, file);
    fclose(file);
    if (written != size) {
        LOGE("short save write: %zu of %zu", written, size);
        unlink(temp.c_str());
        return;
    }
    if (rename(temp.c_str(), host->savePath.c_str()) != 0) {
        LOGE("could not replace save file: %s", host->savePath.c_str());
        unlink(temp.c_str());
    }
}

void readSaveRam(Host *host) {
    if (host == nullptr || host->retro_get_memory_size == nullptr ||
        host->retro_get_memory_data == nullptr || host->savePath.empty()) {
        return;
    }
    const size_t size = host->retro_get_memory_size(RETRO_MEMORY_SAVE_RAM);
    void *data = host->retro_get_memory_data(RETRO_MEMORY_SAVE_RAM);
    if (size == 0 || data == nullptr) return;
    FILE *file = fopen(host->savePath.c_str(), "rb");
    if (file == nullptr) return;
    const size_t read = fread(data, 1, size, file);
    fclose(file);
    LOGI("restored %zu bytes of save RAM", read);
}

bool saveStateToFile(Host *host, const std::string &path) {
    if (host == nullptr || host->retro_serialize_size == nullptr ||
        host->retro_serialize == nullptr) {
        LOGE("core cannot serialize save states");
        return false;
    }
    const size_t size = host->retro_serialize_size();
    if (size == 0) {
        LOGE("core reported an empty save state");
        return false;
    }
    std::vector<uint8_t> data(size);
    if (!host->retro_serialize(data.data(), data.size())) {
        LOGE("retro_serialize failed for %zu bytes", size);
        return false;
    }

    const std::string temp = path + ".tmp";
    FILE *file = fopen(temp.c_str(), "wb");
    if (file == nullptr) {
        LOGE("could not open state file: %s", temp.c_str());
        return false;
    }
    const size_t written = fwrite(data.data(), 1, data.size(), file);
    fclose(file);
    if (written != data.size()) {
        LOGE("short state write: %zu of %zu", written, data.size());
        unlink(temp.c_str());
        return false;
    }
    if (rename(temp.c_str(), path.c_str()) != 0) {
        LOGE("could not replace state file: %s", path.c_str());
        unlink(temp.c_str());
        return false;
    }
    LOGI("saved state: %zu bytes", data.size());
    return true;
}

bool loadStateFromFile(Host *host, const std::string &path) {
    if (host == nullptr || host->retro_unserialize == nullptr) {
        LOGE("core cannot load save states");
        return false;
    }
    FILE *file = fopen(path.c_str(), "rb");
    if (file == nullptr) {
        LOGE("could not open state file: %s", path.c_str());
        return false;
    }
    if (fseek(file, 0, SEEK_END) != 0) {
        fclose(file);
        return false;
    }
    const long length = ftell(file);
    if (length <= 0 || fseek(file, 0, SEEK_SET) != 0) {
        fclose(file);
        LOGE("state file is empty: %s", path.c_str());
        return false;
    }
    std::vector<uint8_t> data(static_cast<size_t>(length));
    const size_t read = fread(data.data(), 1, data.size(), file);
    fclose(file);
    if (read != data.size()) {
        LOGE("short state read: %zu of %zu", read, data.size());
        return false;
    }
    if (!host->retro_unserialize(data.data(), data.size())) {
        LOGE("retro_unserialize rejected %zu bytes", data.size());
        return false;
    }
    LOGI("loaded state: %zu bytes", data.size());
    return true;
}

void releaseCore(Host *host) {
    if (host == nullptr) return;
    destroyHwRender(host);
    if (host->audio != nullptr) {
        AAudioStream_requestStop(host->audio);
        AAudioStream_close(host->audio);
        host->audio = nullptr;
    }
    if (host->core != nullptr) {
        if (host->retro_unload_game != nullptr) host->retro_unload_game();
        if (host->retro_deinit != nullptr) host->retro_deinit();
        dlclose(host->core);
        host->core = nullptr;
    }
}

bool readHardwareFrame(Host *host, uint8_t *out, size_t capacity, jint &packed) {
    if (!host->hwFrameValid || host->frameWidth == 0 || host->frameHeight == 0) {
        return false;
    }
    const unsigned width = host->frameWidth;
    const unsigned height = host->frameHeight;
    if (width > host->hwWidth || height > host->hwHeight) {
        LOGE(
            "hardware frame %ux%u exceeds the %ux%u target",
            width, height, host->hwWidth, host->hwHeight);
        return false;
    }
    const size_t bytes = static_cast<size_t>(width) * height * 4;
    if (capacity < bytes) return false;
    if (host->eglDisplay == EGL_NO_DISPLAY || host->eglContext == EGL_NO_CONTEXT) {
        return false;
    }
    if (eglMakeCurrent(
            host->eglDisplay, host->eglSurface, host->eglSurface,
            host->eglContext) != EGL_TRUE) {
        LOGE("eglMakeCurrent failed during render: 0x%x", eglGetError());
        return false;
    }

    glBindFramebuffer(GL_FRAMEBUFFER, host->hwFbo);
    glPixelStorei(GL_PACK_ALIGNMENT, 1);
    if (host->hwPixels.size() < bytes) host->hwPixels.resize(bytes);
    glReadPixels(
        0, 0, static_cast<GLsizei>(width), static_cast<GLsizei>(height),
        GL_RGBA, GL_UNSIGNED_BYTE, host->hwPixels.data());

    // GL reads bottom-up; Bitmap.copyPixelsFromBuffer expects top-down.
    host->pixels.resize(static_cast<size_t>(width) * height);
    const size_t rowBytes = static_cast<size_t>(width) * 4;
    for (unsigned y = 0; y < height; ++y) {
        const uint8_t *src = host->hwPixels.data() +
            static_cast<size_t>(height - 1 - y) * rowBytes;
        std::memcpy(
            host->pixels.data() + static_cast<size_t>(y) * width, src, rowBytes);
    }
    std::memcpy(out, host->pixels.data(), bytes);
    packed = static_cast<jint>((width << 16) | (height & 0xFFFF));
    return true;
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_astradeck_emulation_NativeCore_create(
        JNIEnv *env, jobject, jstring systemDir, jstring saveDir) {
    auto *host = new Host();
    if (systemDir != nullptr) {
        const char *chars = env->GetStringUTFChars(systemDir, nullptr);
        if (chars != nullptr) {
            host->systemDir = chars;
            env->ReleaseStringUTFChars(systemDir, chars);
        }
    }
    if (saveDir != nullptr) {
        const char *chars = env->GetStringUTFChars(saveDir, nullptr);
        if (chars != nullptr) {
            host->saveDir = chars;
            env->ReleaseStringUTFChars(saveDir, chars);
        }
    }
    gHost = host;
    return reinterpret_cast<jlong>(host);
}

JNIEXPORT jstring JNICALL
Java_com_astradeck_emulation_NativeCore_loadCore(
        JNIEnv *env, jobject, jlong handle, jstring corePath) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || corePath == nullptr) {
        return env->NewStringUTF("Core handle is not ready");
    }
    const char *pathChars = env->GetStringUTFChars(corePath, nullptr);
    if (pathChars == nullptr) return env->NewStringUTF("Core path is invalid");
    const std::string path = pathChars;
    env->ReleaseStringUTFChars(corePath, pathChars);

    void *core = dlopen(path.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (core == nullptr) {
        return env->NewStringUTF(sanitizeError("Could not load core", dlerror()).c_str());
    }
    host->core = core;

    bool ok = resolve(core, "retro_init", host->retro_init) &&
              resolve(core, "retro_deinit", host->retro_deinit) &&
              resolve(core, "retro_api_version", host->retro_api_version) &&
              resolve(core, "retro_set_environment", host->retro_set_environment) &&
              resolve(core, "retro_set_video_refresh", host->retro_set_video_refresh) &&
              resolve(core, "retro_set_audio_sample", host->retro_set_audio_sample) &&
              resolve(core, "retro_set_audio_sample_batch", host->retro_set_audio_sample_batch) &&
              resolve(core, "retro_set_input_poll", host->retro_set_input_poll) &&
              resolve(core, "retro_set_input_state", host->retro_set_input_state) &&
              resolve(core, "retro_set_controller_port_device",
                      host->retro_set_controller_port_device) &&
              resolve(core, "retro_run", host->retro_run) &&
              resolve(core, "retro_load_game", host->retro_load_game) &&
              resolve(core, "retro_unload_game", host->retro_unload_game) &&
              resolve(core, "retro_get_system_info", host->retro_get_system_info) &&
              resolve(core, "retro_get_system_av_info", host->retro_get_system_av_info);
    resolve(core, "retro_reset", host->retro_reset);
    resolve(core, "retro_get_memory_size", host->retro_get_memory_size);
    resolve(core, "retro_get_memory_data", host->retro_get_memory_data);
    resolve(core, "retro_serialize_size", host->retro_serialize_size);
    resolve(core, "retro_serialize", host->retro_serialize);
    resolve(core, "retro_unserialize", host->retro_unserialize);

    if (!ok) {
        dlclose(core);
        host->core = nullptr;
        return env->NewStringUTF("That core is missing part of the libretro API");
    }
    if (host->retro_api_version() != RETRO_API_VERSION) {
        releaseCore(host);
        return env->NewStringUTF("That core targets a different libretro API");
    }

    host->retro_set_environment(environment);
    host->retro_init();

    host->retro_set_video_refresh(videoRefresh);
    host->retro_set_audio_sample(audioSample);
    host->retro_set_audio_sample_batch(audioSampleBatch);
    host->retro_set_input_poll(inputPoll);
    host->retro_set_input_state(inputState);

    retro_system_info info{};
    host->retro_get_system_info(&info);
    host->needFullpath = info.need_fullpath;
    LOGI("loaded core %s %s (fullpath=%d)",
         info.library_name, info.library_version, info.need_fullpath ? 1 : 0);
    return nullptr;
}

JNIEXPORT jstring JNICALL
Java_com_astradeck_emulation_NativeCore_loadGame(
        JNIEnv *env, jobject, jlong handle, jstring romPath, jstring savePath) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || host->retro_load_game == nullptr) {
        return env->NewStringUTF("Load a core before loading a game");
    }
    if (romPath == nullptr) return env->NewStringUTF("ROM path is missing");
    const char *romChars = env->GetStringUTFChars(romPath, nullptr);
    if (romChars == nullptr) return env->NewStringUTF("ROM path is invalid");
    const std::string rom = romChars;
    env->ReleaseStringUTFChars(romPath, romChars);

    if (savePath != nullptr) {
        const char *saveChars = env->GetStringUTFChars(savePath, nullptr);
        if (saveChars != nullptr) {
            host->savePath = saveChars;
            env->ReleaseStringUTFChars(savePath, saveChars);
        }
    }

    if (access(rom.c_str(), R_OK) != 0) {
        return env->NewStringUTF("AstraDeck cannot open that ROM file");
    }

    retro_game_info game{};
    game.path = rom.c_str();
    game.data = nullptr;
    game.size = 0;
    game.meta = nullptr;
    host->romData.clear();
    if (!host->needFullpath) {
        FILE *file = fopen(rom.c_str(), "rb");
        if (file == nullptr) {
            return env->NewStringUTF("AstraDeck could not read that ROM");
        }
        long length = 0;
        if (fseek(file, 0, SEEK_END) == 0) length = ftell(file);
        if (length <= 0 || fseek(file, 0, SEEK_SET) != 0) {
            fclose(file);
            return env->NewStringUTF("That ROM file is empty");
        }
        host->romData.resize(static_cast<size_t>(length));
        const size_t read = fread(host->romData.data(), 1, host->romData.size(), file);
        fclose(file);
        if (read != host->romData.size()) {
            host->romData.clear();
            return env->NewStringUTF("AstraDeck could not read the whole ROM");
        }
        game.data = host->romData.data();
        game.size = host->romData.size();
        LOGI("passing %zu ROM bytes to the core", host->romData.size());
    }
    if (!host->retro_load_game(&game)) {
        return env->NewStringUTF("The core rejected this ROM");
    }

    host->retro_set_controller_port_device(0, host->portDevice.load());
    retro_system_av_info av{};
    host->retro_get_system_av_info(&av);
    host->fps = av.timing.fps > 1.0 ? av.timing.fps : 60.0;
    if (host->hwRender && !prepareHwRender(host, av)) {
        host->retro_unload_game();
        host->hwRender = false;
        return env->NewStringUTF(
            "This core needs a GLES3 context that Astra could not create");
    }
    readSaveRam(host);
    if (!ensureAudio(host, av.timing.sample_rate)) {
        LOGI("continuing without audio");
    }
    LOGI("game loaded, %.3f fps", host->fps);
    return nullptr;
}

JNIEXPORT jint JNICALL
Java_com_astradeck_emulation_NativeCore_renderFrame(
        JNIEnv *env, jobject, jlong handle, jobject destination) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || host->retro_run == nullptr || destination == nullptr) return 0;
    auto *out = static_cast<uint8_t *>(env->GetDirectBufferAddress(destination));
    const jlong capacity = env->GetDirectBufferCapacity(destination);
    if (out == nullptr || capacity <= 0) return 0;

    // The core renders on this thread, so the shared EGL context must be
    // current here, not just on the thread that created it. Without this,
    // GLES cores such as Mupen64Plus-Next see a null extension string and
    // can crash while probing the driver.
    if (host->hwRender &&
        host->eglDisplay != EGL_NO_DISPLAY &&
        host->eglContext != EGL_NO_CONTEXT) {
        if (eglMakeCurrent(
                host->eglDisplay, host->eglSurface, host->eglSurface,
                host->eglContext) != EGL_TRUE) {
            LOGE("eglMakeCurrent failed before retro_run: 0x%x", eglGetError());
        }
    }

    host->retro_run();

    if (host->hwRender) {
        jint packed = 0;
        return readHardwareFrame(host, out, static_cast<size_t>(capacity), packed)
            ? packed
            : 0;
    }

    if (host->frameWidth == 0 || host->frameHeight == 0) return 0;
    const size_t bytes = host->pixels.size() * sizeof(uint32_t);
    if (static_cast<size_t>(capacity) < bytes) {
        LOGE("frame buffer too small: %lld < %zu", static_cast<long long>(capacity), bytes);
        return 0;
    }
    memcpy(out, host->pixels.data(), bytes);
    return static_cast<jint>((host->frameWidth << 16) | (host->frameHeight & 0xFFFF));
}

JNIEXPORT void JNICALL
Java_com_astradeck_emulation_NativeCore_setInput(
        JNIEnv *, jobject, jlong handle, jint buttons, jint axisX, jint axisY,
        jint axisRX, jint axisRY) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr) return;
    host->buttons.store(static_cast<uint32_t>(buttons), std::memory_order_relaxed);
    host->axisX.store(static_cast<int16_t>(
            axisX < -32768 ? -32768 : (axisX > 32767 ? 32767 : axisX)));
    host->axisY.store(static_cast<int16_t>(
            axisY < -32768 ? -32768 : (axisY > 32767 ? 32767 : axisY)));
    host->axisRX.store(static_cast<int16_t>(
            axisRX < -32768 ? -32768 : (axisRX > 32767 ? 32767 : axisRX)));
    host->axisRY.store(static_cast<int16_t>(
            axisRY < -32768 ? -32768 : (axisRY > 32767 ? 32767 : axisRY)));
}

JNIEXPORT void JNICALL
Java_com_astradeck_emulation_NativeCore_setControllerPortDevice(
        JNIEnv *, jobject, jlong handle, jint device) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr) return;
    const unsigned value = static_cast<unsigned>(device);
    host->portDevice.store(value);
    // Stored for the next load as well: a caller may configure the port before
    // retro_load_game(), while PCSX expects the change after it.
    if (host->retro_set_controller_port_device != nullptr) {
        host->retro_set_controller_port_device(0, value);
    }
    LOGI("controller port 0 device set to 0x%x", value);
}

JNIEXPORT jboolean JNICALL
Java_com_astradeck_emulation_NativeCore_setCoreVariable(
        JNIEnv *env, jobject, jlong handle, jstring key, jstring value) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || key == nullptr || value == nullptr) return JNI_FALSE;
    const char *keyChars = env->GetStringUTFChars(key, nullptr);
    const char *valueChars = env->GetStringUTFChars(value, nullptr);
    if (keyChars == nullptr || valueChars == nullptr) {
        if (keyChars != nullptr) env->ReleaseStringUTFChars(key, keyChars);
        if (valueChars != nullptr) env->ReleaseStringUTFChars(value, valueChars);
        return JNI_FALSE;
    }
    const std::string option = keyChars;
    const std::string optionValue = valueChars;
    env->ReleaseStringUTFChars(key, keyChars);
    env->ReleaseStringUTFChars(value, valueChars);

    // Only override options the core actually published. That keeps a later
    // core revision with renamed values from receiving a value it rejects.
    if (host->variables.find(option) == host->variables.end()) {
        LOGI("core did not publish option %s", option.c_str());
        return JNI_FALSE;
    }
    host->variables[option] = optionValue;
    LOGI("core option %s = %s", option.c_str(), optionValue.c_str());
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_astradeck_emulation_NativeCore_setPaused(
        JNIEnv *, jobject, jlong handle, jboolean paused) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || host->audio == nullptr) return;
    host->audioPaused = paused == JNI_TRUE;
    if (paused == JNI_TRUE) {
        AAudioStream_requestPause(host->audio);
        AAudioStream_requestFlush(host->audio);
    } else {
        AAudioStream_requestStart(host->audio);
    }
}

JNIEXPORT jfloat JNICALL
Java_com_astradeck_emulation_NativeCore_fps(JNIEnv *, jobject, jlong handle) {
    Host *host = reinterpret_cast<Host *>(handle);
    return host != nullptr ? static_cast<jfloat>(host->fps) : 60.0f;
}

JNIEXPORT jboolean JNICALL
Java_com_astradeck_emulation_NativeCore_saveRam(JNIEnv *, jobject, jlong handle) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr) return JNI_FALSE;
    writeSaveRam(host);
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_astradeck_emulation_NativeCore_saveState(
        JNIEnv *env, jobject, jlong handle, jstring path) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || path == nullptr) return JNI_FALSE;
    const char *chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const std::string statePath = chars;
    env->ReleaseStringUTFChars(path, chars);
    return saveStateToFile(host, statePath) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_astradeck_emulation_NativeCore_loadState(
        JNIEnv *env, jobject, jlong handle, jstring path) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr || path == nullptr) return JNI_FALSE;
    const char *chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const std::string statePath = chars;
    env->ReleaseStringUTFChars(path, chars);
    return loadStateFromFile(host, statePath) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_astradeck_emulation_NativeCore_reset(JNIEnv *, jobject, jlong handle) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host != nullptr && host->retro_reset != nullptr) host->retro_reset();
}

JNIEXPORT jboolean JNICALL
Java_com_astradeck_emulation_NativeCore_shutdownRequested(JNIEnv *, jobject, jlong handle) {
    Host *host = reinterpret_cast<Host *>(handle);
    return host != nullptr && host->shutdownRequested.load() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_astradeck_emulation_NativeCore_destroy(JNIEnv *, jobject, jlong handle) {
    Host *host = reinterpret_cast<Host *>(handle);
    if (host == nullptr) return;
    writeSaveRam(host);
    releaseCore(host);
    if (gHost == host) gHost = nullptr;
    delete host;
}

}  // extern "C"

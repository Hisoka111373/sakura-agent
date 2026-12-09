#include <jni.h>
#include <whisper.h>
#include <mutex>
#include <stdexcept>
#include <string>
#include <thread>
#include <vector>

// One transcription at a time. The model is loaded for the job and freed right after,
// so it never competes with the chat model for RAM.
namespace {
std::mutex whisperMutex;
struct ContextGuard { whisper_context *ctx; ~ContextGuard() { if (ctx) whisper_free(ctx); } };
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_sakura_agent_NativeWhisper_nativeTranscribe(JNIEnv *env, jobject, jstring modelPath,
                                                     jfloatArray samples, jstring language, jint threads) {
    std::lock_guard<std::mutex> guard(whisperMutex);
    try {
        const char *rawPath = env->GetStringUTFChars(modelPath, nullptr);
        if (!rawPath) throw std::runtime_error("Could not read model path.");
        std::string path(rawPath);
        env->ReleaseStringUTFChars(modelPath, rawPath);
        const char *rawLang = env->GetStringUTFChars(language, nullptr);
        if (!rawLang) throw std::runtime_error("Could not read language.");
        std::string lang(rawLang);
        env->ReleaseStringUTFChars(language, rawLang);

        const jsize count = env->GetArrayLength(samples);
        if (count < 1600 || count > 16000 * 600) throw std::runtime_error("Audio length out of range.");
        std::vector<float> pcm(static_cast<size_t>(count));
        env->GetFloatArrayRegion(samples, 0, count, pcm.data());

        auto cparams = whisper_context_default_params();
        cparams.use_gpu = false;
        ContextGuard ctx{whisper_init_from_file_with_params(path.c_str(), cparams)};
        if (!ctx.ctx) throw std::runtime_error("Could not load the Whisper model. Check the file and available RAM.");

        auto params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
        params.n_threads = std::max(1, std::min<int>(threads, static_cast<int>(std::thread::hardware_concurrency() ? std::thread::hardware_concurrency() : 4)));
        params.print_progress = false; params.print_realtime = false;
        params.print_timestamps = false; params.print_special = false;
        params.translate = false; params.no_context = true;
        const bool autoDetect = lang == "auto";
        params.language = autoDetect ? "auto" : lang.c_str();
        params.detect_language = autoDetect;

        if (whisper_full(ctx.ctx, params, pcm.data(), static_cast<int>(pcm.size())) != 0)
            throw std::runtime_error("Whisper failed while transcribing.");
        std::string text;
        const int segments = whisper_full_n_segments(ctx.ctx);
        for (int i = 0; i < segments; ++i) {
            const char *piece = whisper_full_get_segment_text(ctx.ctx, i);
            if (piece) text += piece;
        }
        auto result = env->NewByteArray(static_cast<jsize>(text.size()));
        if (result) env->SetByteArrayRegion(result, 0, static_cast<jsize>(text.size()), reinterpret_cast<const jbyte *>(text.data()));
        return result;
    } catch (const std::exception &e) {
        env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
        return nullptr;
    }
}

#include <jni.h>
#include <llama.h>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <fstream>
#include <mutex>
#include <stdexcept>
#include <string>
#include <thread>
#include <vector>

// Single process engine; Java serializes requests, mutex protects teardown.
namespace {
std::mutex mutex;
std::atomic<bool> cancelled{false};
llama_model *model = nullptr;
llama_context *ctx = nullptr;
llama_sampler *sampler = nullptr;
bool initialized = false;
constexpr int contextSize = 2048;
// Larger prefill batches keep ARM64 cores busy without growing the KV cache.
constexpr int batchSize = 512;
std::atomic<int64_t> deadlineNanos{0};
// Tokens currently resident in the sequence-0 KV cache. Reusing the shared prefix
// (system prompt + previous turns) avoids re-evaluating it on every message, which
// is the main source of "keeps thinking" latency after the first turn.
std::vector<llama_token> cacheTokens;
int64_t nowNanos() {
    return std::chrono::duration_cast<std::chrono::nanoseconds>(std::chrono::steady_clock::now().time_since_epoch()).count();
}
bool timedOut() { const auto deadline = deadlineNanos.load(); return deadline != 0 && nowNanos() >= deadline; }
struct DeadlineGuard { ~DeadlineGuard() { deadlineNanos.store(0); } };
struct BatchGuard { llama_batch &batch; ~BatchGuard() { llama_batch_free(batch); } };
struct SamplerGuard { llama_sampler *sampler = nullptr; ~SamplerGuard() { if (sampler) llama_sampler_free(sampler); } };

size_t commonPrefix(const std::vector<llama_token> &a, const std::vector<llama_token> &b) {
    const size_t limit = std::min(a.size(), b.size());
    size_t i = 0;
    while (i < limit && a[i] == b[i]) ++i;
    return i;
}

bool abortDecode(void *) { return cancelled.load() || timedOut(); }
bool loadProgress(float, void *) { return !cancelled.load(); }

// Phones report all cores, including little ones; leave one free for the UI.
int optimalThreads() {
    const unsigned int detected = std::thread::hardware_concurrency();
    const int cores = detected > 0 ? static_cast<int>(detected) : 4;
    return std::clamp(cores > 4 ? cores - 1 : cores, 2, 6);
}

long readLong(const std::string &path) {
    std::ifstream file(path);
    long value = 0;
    if (file >> value) return value;
    return 0;
}

// Performance cores only (by cpu_capacity, falling back to max frequency). 0 = unknown.
int bigCoreCount() {
    std::vector<long> values;
    for (int i = 0; i < 16; ++i) {
        const std::string base = "/sys/devices/system/cpu/cpu" + std::to_string(i);
        long v = readLong(base + "/cpu_capacity");
        if (v <= 0) v = readLong(base + "/cpufreq/cpuinfo_max_freq");
        if (v > 0) values.push_back(v);
    }
    if (values.size() < 4) return 0;
    const long top = *std::max_element(values.begin(), values.end());
    return static_cast<int>(std::count_if(values.begin(), values.end(), [top](long v) { return v * 10 >= top * 6; }));
}

void unload() {
    if (sampler) llama_sampler_free(sampler);
    if (ctx) llama_free(ctx);
    if (model) llama_model_free(model);
    sampler = nullptr; ctx = nullptr; model = nullptr;
    cacheTokens.clear();
}

void fail(JNIEnv *env, const char *message) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), message);
}

void progress(JNIEnv *env, jobject callback, jmethodID method, int tokens, const std::string &text) {
    if (!callback) return;
    auto bytes = env->NewByteArray(text.size());
    if (!bytes) throw std::runtime_error("Progress allocation failed.");
    env->SetByteArrayRegion(bytes, 0, text.size(), reinterpret_cast<const jbyte *>(text.data()));
    env->CallVoidMethod(callback, method, tokens, bytes);
    env->DeleteLocalRef(bytes);
    if (env->ExceptionCheck()) { env->ExceptionClear(); throw std::runtime_error("Progress callback failed."); }
}

std::string bytes(JNIEnv *env, jbyteArray value) {
    if (!value) throw std::runtime_error("Missing UTF-8 input.");
    const auto size = env->GetArrayLength(value);
    if (size > 128 * 1024) throw std::runtime_error("Input too large.");
    std::string result(static_cast<size_t>(size), '\0');
    env->GetByteArrayRegion(value, 0, size, reinterpret_cast<jbyte *>(result.data()));
    return result;
}

std::string format(JNIEnv *env, jbyteArray system, jobjectArray roles, jobjectArray texts) {
    const int count = env->GetArrayLength(roles);
    if (count < 1 || count > 12 || count != env->GetArrayLength(texts))
        throw std::runtime_error("Invalid chat history.");
    std::vector<std::string> roleValues{"system"};
    std::vector<std::string> contents{bytes(env, system)};
    roleValues.reserve(count + 1); contents.reserve(count + 1);
    for (int i = 0; i < count; ++i) {
        auto role = static_cast<jstring>(env->GetObjectArrayElement(roles, i));
        const char *raw = env->GetStringUTFChars(role, nullptr);
        if (!raw) throw std::runtime_error("Could not read role.");
        std::string roleText(raw);
        env->ReleaseStringUTFChars(role, raw); env->DeleteLocalRef(role);
        if (roleText != "user" && roleText != "assistant") throw std::runtime_error("Invalid role.");
        auto text = static_cast<jbyteArray>(env->GetObjectArrayElement(texts, i));
        roleValues.push_back(roleText); contents.push_back(bytes(env, text));
        env->DeleteLocalRef(text);
    }
    std::vector<llama_chat_message> messages;
    for (size_t i = 0; i < contents.size(); ++i)
        messages.push_back({roleValues[i].c_str(), contents[i].c_str()});
    const char *templ = llama_model_chat_template(model, nullptr);
    if (!templ) throw std::runtime_error("This GGUF has no chat template. Use a supported instruct model.");
    std::vector<char> buffer(32768);
    int32_t size = llama_chat_apply_template(templ, messages.data(), messages.size(), true, buffer.data(), buffer.size());
    if (size < 0) throw std::runtime_error("Unsupported chat template.");
    if (size >= static_cast<int32_t>(buffer.size())) {
        if (size > 128 * 1024) throw std::runtime_error("Chat too large.");
        buffer.resize(static_cast<size_t>(size) + 1);
        size = llama_chat_apply_template(templ, messages.data(), messages.size(), true, buffer.data(), buffer.size());
        if (size < 0 || size >= static_cast<int32_t>(buffer.size())) throw std::runtime_error("Chat template failed.");
    }
    return std::string(buffer.data(), static_cast<size_t>(size));
}

std::vector<llama_token> tokenize(const std::string &text) {
    const auto vocab = llama_model_get_vocab(model);
    int32_t count = llama_tokenize(vocab, text.data(), text.size(), nullptr, 0, true, true);
    if (count >= 0) throw std::runtime_error("Tokenization failed.");
    std::vector<llama_token> result(static_cast<size_t>(-count));
    count = llama_tokenize(vocab, text.data(), text.size(), result.data(), result.size(), true, true);
    if (count <= 0) throw std::runtime_error("Tokenization failed.");
    result.resize(count);
    return result;
}

bool decode(const std::vector<llama_token> &tokens, size_t start, JNIEnv *env, jobject callback, jmethodID method) {
    auto batch = llama_batch_init(batchSize, 0, 1);
    BatchGuard batchGuard{batch};
    bool ok = true;
    for (size_t offset = start; offset < tokens.size(); offset += batchSize) {
        if (cancelled.load() || timedOut()) { ok = false; break; }
        const int count = static_cast<int>(std::min<size_t>(static_cast<size_t>(batchSize), tokens.size() - offset));
        batch.n_tokens = count;
        for (int i = 0; i < count; ++i) {
            const auto index = offset + i;
            batch.token[i] = tokens[index]; batch.pos[i] = static_cast<llama_pos>(index);
            batch.n_seq_id[i] = 1; batch.seq_id[i][0] = 0;
            batch.logits[i] = index == tokens.size() - 1;
        }
        if (llama_decode(ctx, batch) != 0) { ok = false; break; }
        const int percent = static_cast<int>((offset + count) * 100 / tokens.size());
        progress(env, callback, method, -(percent + 1), "");
    }
    return ok;
}
} // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeLoad(JNIEnv *env, jobject, jstring path) {
    std::lock_guard<std::mutex> guard(mutex);
    cancelled.store(false);
    deadlineNanos.store(0);
    unload();
    try {
        if (!initialized) { llama_backend_init(); initialized = true; }
        const char *raw = env->GetStringUTFChars(path, nullptr);
        if (!raw) throw std::runtime_error("Could not read model path.");
        std::string filename(raw);
        env->ReleaseStringUTFChars(path, raw);
        auto params = llama_model_default_params();
        params.n_gpu_layers = 0;
        params.progress_callback = loadProgress;
        model = llama_model_load_from_file(filename.c_str(), params);
        if (!model) throw std::runtime_error("GGUF load failed or was cancelled. Check model compatibility and available RAM.");
        auto cp = llama_context_default_params();
        cp.n_ctx = contextSize; cp.n_batch = batchSize; cp.n_ubatch = batchSize;
        const int threads = optimalThreads();
        cp.n_threads = threads; cp.n_threads_batch = threads;
        cp.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
        cp.type_k = GGML_TYPE_Q8_0; cp.type_v = GGML_TYPE_Q8_0;
        cp.no_perf = true;
        cp.abort_callback = abortDecode;
        ctx = llama_init_from_model(model, cp);
        if (!ctx) throw std::runtime_error("Context allocation failed. Try a smaller model.");
        sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
        llama_sampler_chain_add(sampler, llama_sampler_init_top_k(30));
        llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9f, 1));
        llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.6f));
        llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    } catch (const std::exception &e) { unload(); fail(env, e.what()); }
}

// Best-effort prefill after loading so the first real message skips thread/KV setup.
// Never throws: a failed warm-up must not invalidate a correctly loaded model.
extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeWarmup(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> guard(mutex);
    if (!model || !ctx || !sampler) return;
    try {
        // nativeLoad() owns cancellation reset. Do not clear a cancel requested
        // between loading and warm-up here.
        auto tokens = tokenize("hola");
        if (tokens.empty() || tokens.size() >= contextSize) return;
        auto batch = llama_batch_init(static_cast<int>(tokens.size()), 0, 1);
        BatchGuard batchGuard{batch};
        batch.n_tokens = static_cast<int>(tokens.size());
        for (size_t i = 0; i < tokens.size(); ++i) {
            batch.token[i] = tokens[i]; batch.pos[i] = static_cast<llama_pos>(i);
            batch.n_seq_id[i] = 1; batch.seq_id[i][0] = 0;
            batch.logits[i] = i + 1 == tokens.size();
        }
        if (llama_decode(ctx, batch) == 0) llama_memory_clear(llama_get_memory(ctx), true);
        llama_synchronize(ctx);
        llama_sampler_reset(sampler);
    } catch (...) { /* warm-up is optional */ }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_sakura_agent_NativeLlama_nativeRuntimeInfo(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> guard(mutex);
    std::string info;
    if (!ctx) {
        info = "motor sin modelo cargado";
    } else {
        info = "ctx=" + std::to_string(llama_n_ctx(ctx)) +
               " batch=" + std::to_string(llama_n_batch(ctx)) +
               " ubatch=" + std::to_string(llama_n_ubatch(ctx)) +
               " threads-auto=" + std::to_string(optimalThreads()) +
               " flash=on kv=q8_0 (solicitado) llama=" + std::string(llama_version());
    }
    return env->NewStringUTF(info.c_str());
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_sakura_agent_NativeLlama_nativeGenerate(JNIEnv *env, jobject, jbyteArray system,
                                                jobjectArray roles, jobjectArray texts,
                                                jint outputLimit, jlong timeoutMs, jobject callback,
                                                jbyteArray grammar) {
    std::lock_guard<std::mutex> guard(mutex);
    DeadlineGuard deadlineGuard;
    cancelled.store(false);
    deadlineNanos.store(0);
    try {
        deadlineNanos.store(nowNanos() + timeoutMs * 1000000);
        if (outputLimit < 1 || outputLimit > 384 || timeoutMs < 1000 || timeoutMs > 120000)
            throw std::runtime_error("Invalid generation limits.");
        jmethodID method = nullptr;
        if (callback) {
            auto cls = env->GetObjectClass(callback);
            method = env->GetMethodID(cls, "onProgress", "(I[B)V"); env->DeleteLocalRef(cls);
            if (!method) { env->ExceptionClear(); throw std::runtime_error("Invalid progress callback."); }
        }
        if (!model || !ctx || !sampler) throw std::runtime_error("Load a GGUF model first.");
        if (cancelled.load() || timedOut()) throw std::runtime_error("Tiempo de contexto agotado. Acorta mensaje/notas o usa un GGUF 0.5B y modo Bajo.");
        auto tokens = tokenize(format(env, system, roles, texts));
        constexpr int promptReserve = 64;
        if (tokens.size() + static_cast<size_t>(outputLimit) + static_cast<size_t>(promptReserve) >= static_cast<size_t>(contextSize))
            throw std::runtime_error("Context limit exceeded (2048 tokens). Use modo Bajo, un GGUF menor o acorta el mensaje.");
        if (cancelled.load() || timedOut()) throw std::runtime_error("Tiempo de contexto agotado. Acorta mensaje/notas o usa un GGUF 0.5B y modo Bajo.");
        auto *memory = llama_get_memory(ctx);
        size_t prefix = commonPrefix(cacheTokens, tokens);
        // Reusing the cache requires at least one fresh token whose logits we can sample.
        if (prefix >= tokens.size()) prefix = 0;
        bool reuse = prefix > 0;
        if (reuse && !llama_memory_seq_rm(memory, 0, static_cast<llama_pos>(prefix), -1)) {
            // Some backends cannot drop a suffix; fall back to a full re-evaluation.
            reuse = false; prefix = 0;
        }
        if (!reuse) {
            llama_memory_clear(memory, true);
            prefix = 0;
        }
        llama_sampler_reset(sampler);
        // Optional GBNF grammar: the model can only emit text the grammar accepts (used to force valid tool JSON).
        llama_sampler *active = sampler;
        SamplerGuard constrained;
        if (grammar) {
            const std::string rules = bytes(env, grammar);
            if (!rules.empty()) {
                auto chain = llama_sampler_chain_init(llama_sampler_chain_default_params());
                auto rulesSampler = llama_sampler_init_grammar(llama_model_get_vocab(model), rules.c_str(), "root");
                if (!rulesSampler) { llama_sampler_free(chain); throw std::runtime_error("Invalid grammar."); }
                llama_sampler_chain_add(chain, rulesSampler);
                llama_sampler_chain_add(chain, llama_sampler_init_top_k(20));
                llama_sampler_chain_add(chain, llama_sampler_init_temp(0.2f));
                llama_sampler_chain_add(chain, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
                constrained.sampler = chain;
                active = chain;
            }
        }
        progress(env,callback,method,0,"");
        if (!decode(tokens, prefix, env, callback, method)) {
            cacheTokens.clear();
            throw std::runtime_error(timedOut() ? "Tiempo de contexto agotado. Prueba Qwen 0.5B en Modelos y modo Bajo; no se genero una respuesta." : "Contexto cancelado o fallo de procesamiento.");
        }
        // KV now holds exactly tokens[0..tokens.size()); keep them for the next turn.
        cacheTokens = tokens;
        // Prefill must not consume the answer's entire cooperative time budget.
        deadlineNanos.store(nowNanos() + timeoutMs * 1000000);
        auto batch = llama_batch_init(1, 0, 1);
        BatchGuard batchGuard{batch};
        std::string output;
        bool decodeFailed = false;
        for (int step = 0; step < outputLimit && !cancelled.load() && !timedOut(); ++step) {
            const auto token = llama_sampler_sample(active, ctx, -1);
            const auto vocab = llama_model_get_vocab(model);
            if (llama_vocab_is_eog(vocab, token)) break;
            std::vector<char> piece(256);
            int size = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
            if (size < 0) {
                piece.resize(-size);
                size = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
            }
            if (size > 0) output.append(piece.data(), size);
            if (callback && (step == 0 || (step + 1) % 2 == 0)) progress(env,callback,method,step+1,output);
            batch.n_tokens = 1; batch.token[0] = token;
            batch.pos[0] = static_cast<llama_pos>(tokens.size() + step);
            batch.n_seq_id[0] = 1; batch.seq_id[0][0] = 0; batch.logits[0] = true;
            if (llama_decode(ctx, batch) != 0) { decodeFailed = true; break; }
            cacheTokens.push_back(token);
        }
        if (timedOut()) throw std::runtime_error("Tiempo de respuesta agotado. No se guardó la respuesta parcial. Usa modo Bajo, un GGUF menor o nube.");
        if (cancelled.load()) throw std::runtime_error("Generation cancelled.");
        if (decodeFailed) throw std::runtime_error("Generation failed. No partial result was saved.");
        if (output.empty()) throw std::runtime_error("The model returned no text.");
        auto result = env->NewByteArray(output.size());
        if (result) env->SetByteArrayRegion(result, 0, output.size(), reinterpret_cast<const jbyte *>(output.data()));
        return result;
    } catch (const std::exception &e) { cacheTokens.clear(); fail(env, e.what()); return nullptr; }
}

extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeCancel(JNIEnv *, jobject) { cancelled.store(true); }

extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeResetCancellation(JNIEnv *, jobject) { cancelled.store(false); }

extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeUnload(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> guard(mutex); unload();
}
extern "C" JNIEXPORT jint JNICALL
Java_com_sakura_agent_NativeLlama_nativeBigCores(JNIEnv *, jobject) { return bigCoreCount(); }

extern "C" JNIEXPORT jint JNICALL
Java_com_sakura_agent_NativeLlama_nativeDefaultThreads(JNIEnv *, jobject) { return optimalThreads(); }

// Generation threads only; prompt processing keeps using every suitable core.
extern "C" JNIEXPORT void JNICALL
Java_com_sakura_agent_NativeLlama_nativeSetThreads(JNIEnv *, jobject, jint threads) {
    std::lock_guard<std::mutex> guard(mutex);
    if (ctx) llama_set_n_threads(ctx, std::clamp<int>(threads, 1, 8), optimalThreads());
}

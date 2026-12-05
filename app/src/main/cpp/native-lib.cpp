#include <jni.h>
#include <string>
#include <vector>
#include <cstring>
#include <espeak-ng/speak_lib.h>
#include "whisper/whisper.h"

static std::vector<short> audioBuffer;
static struct whisper_context *wCtx = nullptr;

static int synthCallback(short *wav, int numsamples, espeak_EVENT *events) {
    if (wav != nullptr && numsamples > 0) {
        audioBuffer.insert(audioBuffer.end(), wav, wav + numsamples);
    }
    return 0;
}

// --- eSpeak NG (הקראת עברית) ---
extern "C" JNIEXPORT jint JNICALL
Java_com_example_offlinecallchat_EspeakNative_init(JNIEnv *env, jobject thiz, jstring dataPath) {
    const char *path = env->GetStringUTFChars(dataPath, nullptr);
    int sampleRate = espeak_Initialize(AUDIO_OUTPUT_SYNCHRONOUS, 0, path, 0);
    env->ReleaseStringUTFChars(dataPath, path);

    if (sampleRate > 0) {
        espeak_SetSynthCallback(synthCallback);
        espeak_SetVoiceByName("he");
        espeak_SetParameter(espeakRATE, 132, 0);
        espeak_SetParameter(espeakPITCH, 50, 0);
        espeak_SetParameter(espeakRANGE, 50, 0);
        espeak_SetParameter(espeakWORDGAP, 4, 0);
        espeak_SetParameter(espeakCAPITALS, 0, 0);
    }
    return sampleRate;
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_offlinecallchat_EspeakNative_setRate(JNIEnv *env, jobject thiz, jint rate) {
    espeak_SetParameter(espeakRATE, rate, 0);
}

extern "C" JNIEXPORT jshortArray JNICALL
Java_com_example_offlinecallchat_EspeakNative_synthesizeHebrew(JNIEnv *env, jobject thiz, jstring text) {
    audioBuffer.clear();
    const char *utfText = env->GetStringUTFChars(text, nullptr);
    std::string cleanText(utfText);
    env->ReleaseStringUTFChars(text, utfText);

    espeak_Synth(cleanText.c_str(), 0, 0, POS_CHARACTER, 0, espeakCHARS_UTF8, nullptr, nullptr);
    espeak_Synchronize();

    jshortArray result = env->NewShortArray(audioBuffer.size());
    if (!audioBuffer.empty()) {
        env->SetShortArrayRegion(result, 0, audioBuffer.size(), audioBuffer.data());
    }
    return result;
}

// --- whisper.cpp (תמלול עברי אופליין) ---
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_offlinecallchat_OfflineHebrewSttEngine_initWhisperNative(JNIEnv *env, jobject thiz, jstring modelPath) {
    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    if (wCtx != nullptr) {
        whisper_free(wCtx);
        wCtx = nullptr;
    }
    struct whisper_context_params cparams = whisper_context_default_params();
    wCtx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(modelPath, path);
    return (wCtx != nullptr) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_offlinecallchat_OfflineHebrewSttEngine_transcribePcmNative(JNIEnv *env, jobject thiz, jshortArray pcmData) {
    if (wCtx == nullptr) return env->NewStringUTF("");

    jsize len = env->GetArrayLength(pcmData);
    if (len <= 0) return env->NewStringUTF("");

    jshort *samples = env->GetShortArrayElements(pcmData, nullptr);
    std::vector<float> pcmf32(len);
    for (int i = 0; i < len; i++) {
        pcmf32[i] = (float) samples[i] / 32768.0f;
    }
    env->ReleaseShortArrayElements(pcmData, samples, JNI_ABORT);

    struct whisper_full_params wparams = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wparams.print_progress = false;
    wparams.print_special = false;
    wparams.print_realtime = false;
    wparams.print_timestamps = false;
    wparams.translate = false;
    wparams.language = "he";
    wparams.n_threads = 2;
    wparams.no_context = true;
    wparams.single_segment = true;

    if (whisper_full(wCtx, wparams, pcmf32.data(), pcmf32.size()) != 0) {
        return env->NewStringUTF("");
    }

    std::string fullText;
    int n_segments = whisper_full_n_segments(wCtx);
    for (int i = 0; i < n_segments; i++) {
        const char *seg = whisper_full_get_segment_text(wCtx, i);
        if (seg != nullptr) {
            fullText += seg;
        }
    }
    return env->NewStringUTF(fullText.c_str());
}

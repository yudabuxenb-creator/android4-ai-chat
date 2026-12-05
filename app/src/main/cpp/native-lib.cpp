#include <jni.h>
#include <string>
#include <vector>
#include <cstring>
#include <espeak-ng/speak_lib.h>

static std::vector<short> audioBuffer;

static int synthCallback(short *wav, int numsamples, espeak_EVENT *events) {
    if (wav != nullptr && numsamples > 0) {
        audioBuffer.insert(audioBuffer.end(), wav, wav + numsamples);
    }
    return 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_example_offlinecallchat_EspeakNative_init(JNIEnv *env, jobject thiz, jstring dataPath) {
    const char *path = env->GetStringUTFChars(dataPath, nullptr);
    int sampleRate = espeak_Initialize(AUDIO_OUTPUT_SYNCHRONOUS, 0, path, 0);
    env->ReleaseStringUTFChars(dataPath, path);

    if (sampleRate > 0) {
        espeak_SetSynthCallback(synthCallback);
        if (espeak_SetVoiceByName("he+m3") != EE_OK) {
            espeak_SetVoiceByName("he");
        }
        espeak_SetParameter(espeakRATE, 135, 0);
        espeak_SetParameter(espeakPITCH, 42, 0);
        espeak_SetParameter(espeakWORDGAP, 2, 0);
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
    std::string paddedText = std::string(" ") + utfText + " . ";
    env->ReleaseStringUTFChars(text, utfText);

    unsigned int size = paddedText.length() + 1;
    espeak_Synth(paddedText.c_str(), size, 0, POS_CHARACTER, 0, espeakCHARS_UTF8, nullptr, nullptr);
    espeak_Synchronize();

    jshortArray result = env->NewShortArray(audioBuffer.size());
    if (!audioBuffer.empty()) {
        env->SetShortArrayRegion(result, 0, audioBuffer.size(), audioBuffer.data());
    }
    return result;
}

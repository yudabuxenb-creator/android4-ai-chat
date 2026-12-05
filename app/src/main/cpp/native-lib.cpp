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
        espeak_SetVoiceByName("he");
        espeak_SetParameter(espeakRATE, 130, 0);
        espeak_SetParameter(espeakPITCH, 46, 0);
        espeak_SetParameter(espeakRANGE, 60, 0);
        espeak_SetParameter(espeakWORDGAP, 3, 0);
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

    // העברת 0 בגודל מונעת קריאת תווים עודפים בזיכרון כמספרים
    espeak_Synth(cleanText.c_str(), 0, 0, POS_CHARACTER, 0, espeakCHARS_UTF8, nullptr, nullptr);
    espeak_Synchronize();

    jshortArray result = env->NewShortArray(audioBuffer.size());
    if (!audioBuffer.empty()) {
        env->SetShortArrayRegion(result, 0, audioBuffer.size(), audioBuffer.data());
    }
    return result;
}

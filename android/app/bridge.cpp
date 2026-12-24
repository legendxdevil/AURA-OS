#include <jni.h>
#include "policy.h"

// Return a closed set of read actions. No Android permission state comes from prompts.
extern "C" JNIEXPORT jint JNICALL
Java_dev_aura_os_AuraService_authorize(JNIEnv* env, jobject, jstring phrase,
                                       jboolean unlockedOnce, jboolean locked) {
    if (!phrase || env->GetStringUTFLength(phrase) > 256) return 0;
    const char* text = env->GetStringUTFChars(phrase, nullptr);
    if (!text) return 0;
    const auto request = aura::parse(text);
    env->ReleaseStringUTFChars(phrase, text);
    if (request.action != aura::Action::Time && request.action != aura::Action::Battery)
        return 0;
    aura::State state;
    // The private Binder endpoint checks exact UID and permits explicit local requests only.
    state.trustedCaller = state.sameUser = true;
    state.firstUnlockDone = unlockedOnce;
    state.locked = locked;
    state.allowedByUser = state.supported = true;
    if (aura::assess(request, aura::Input::LocalUI, state) != aura::Result::Allow)
        return 0;
    return request.action == aura::Action::Time ? 1 : 2;
}

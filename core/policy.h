#pragma once
#include <cstdint>
#include <string_view>
namespace aura {
enum class Action {Unknown, Time, Battery, TorchOn, TorchOff, TimerSeconds, CameraPreview, PhotoDelay, Brightness, PlayStore};
struct Request { Action action = Action::Unknown; int value = 0; };
enum class Input { Voice, LocalUI };
struct State {
    bool trustedCaller = false, sameUser = false, firstUnlockDone = false;
    bool locked = true, allowedByUser = false, supported = false;
    bool microphoneAllowed = false, cameraAllowed = false, ownerMatched = false;
    bool confirmedByUnlockedUI = false;
};
enum class Result { Reject, Clarify, Unlock, Confirm, Allow };
Request parse(std::string_view text);
Result assess(Request r, Input input, const State& state);
}

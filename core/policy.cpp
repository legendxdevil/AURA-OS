#include "policy.h"
#include <string>
namespace aura {
namespace {
struct Phrase { const char* words; Action action; };
constexpr Phrase phrases[] = {
 {"time kya hai",Action::Time},{"time batao",Action::Time},{"what time is it",Action::Time},
 {"battery kitni hai",Action::Battery},{"battery status",Action::Battery},
 {"torch on karo",Action::TorchOn},{"torch chalu karo",Action::TorchOn},{"turn on flashlight",Action::TorchOn},
 {"torch band karo",Action::TorchOff},{"torch off karo",Action::TorchOff},{"turn off flashlight",Action::TorchOff},
 {"camera kholo",Action::CameraPreview},{"open camera",Action::CameraPreview},
 {"camera kholo lekin photo mat lena",Action::CameraPreview},
 {"photo lo",Action::PhotoDelay},{"take a photo",Action::PhotoDelay},
 {"play store kholo",Action::PlayStore},{"open play store",Action::PlayStore}
};
bool number(std::string_view s, std::string_view pre, std::string_view post, int& n) {
 if(s.size()<=pre.size()+post.size() || s.substr(0,pre.size())!=pre ||
    s.substr(s.size()-post.size())!=post) return false;
 auto digits=s.substr(pre.size(),s.size()-pre.size()-post.size());
 if(digits.size()>3) return false;
 n=0;
 for(char c:digits){ if(c<'0'||c>'9')return false; n=n*10+c-'0'; }
 return true;
}
}
Request parse(std::string_view text){
 if(text.size()>256) return {};
 std::string s;
 for(unsigned char c:text){
  if(c==' '||c=='\t'){if(!s.empty()&&s.back()!=' ')s+=' '; continue;}
  if(c>='A'&&c<='Z')c+='a'-'A';
  if((c<'a'||c>'z')&&(c<'0'||c>'9')&&c!='%')return {};
  s+=static_cast<char>(c);
 }
 if(!s.empty()&&s.back()==' ')s.pop_back();
 if(s.rfind("hey aura ",0)==0)s.erase(0,9);
 for(const auto& p:phrases)if(s==p.words)return {p.action,0};
 int n=0;
 if(number(s,"brightness ","% karo",n))return {Action::Brightness,n};
 if(number(s,""," minute ka timer lagao",n))return {Action::TimerSeconds,n*60};
 if(number(s,""," second baad photo lo",n))return {Action::PhotoDelay,n};
 return {};
}
Result assess(Request r, Input input, const State& s){
 if(!s.trustedCaller||!s.sameUser||!s.firstUnlockDone)return Result::Reject;
 if(input!=Input::LocalUI && (input!=Input::Voice||!s.microphoneAllowed||!s.ownerMatched))return Result::Reject;
 bool low=false;
 switch(r.action){
 case Action::Unknown:return Result::Clarify;
 case Action::TimerSeconds:
  if(r.value<1||r.value>3600)return Result::Reject;
  low=true; break;
 case Action::Brightness:
  if(r.value<1||r.value>100)return Result::Reject;
  break;
 case Action::PhotoDelay:
  if(r.value<0||r.value>30)return Result::Reject;
  break;
 case Action::Time: case Action::Battery: case Action::TorchOn: case Action::TorchOff:
  low=true; [[fallthrough]];
 case Action::PlayStore: case Action::CameraPreview:
  if(r.value!=0)return Result::Reject;
  break;
 default:return Result::Reject;
 }
 if(!s.allowedByUser||!s.supported)return Result::Reject;
 if(!low&&s.locked)return Result::Unlock;
 if((r.action==Action::CameraPreview||r.action==Action::PhotoDelay)&&!s.cameraAllowed)return Result::Reject;
 if(r.action==Action::PhotoDelay&&!s.confirmedByUnlockedUI)return Result::Confirm;
 return Result::Allow;
}
}

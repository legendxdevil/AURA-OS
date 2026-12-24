#include "policy.h"
#include <iostream>
#include <string>
#include <cstdlib>
using namespace aura;
static int checks;
#define CHECK(e) do { ++checks; if(!(e)){std::cerr<<"Failed line "<<__LINE__<<" "<<#e<<"\n";std::exit(1);} }while(false)
int main(){
 using A=Action;using R=Result;
 State s;
 auto voice=[&](Request r){return assess(r,Input::Voice,s);};
 CHECK(voice(parse("time batao"))==R::Reject);
 s.trustedCaller=s.sameUser=s.firstUnlockDone=s.allowedByUser=s.supported=true;
 s.microphoneAllowed=s.ownerMatched=true;
 CHECK(parse(" HEY  AURA TORCH ON karo ").action==A::TorchOn);
 CHECK(parse("camera kholo lekin photo mat lena").action==A::CameraPreview);
 for(auto x:{"photo mat lo","torch on karo aur photo lo","light kam karo","don't take a photo","photo lo\n","brightness -2% karo","photo lo please",""})CHECK(voice(parse(x))==R::Clarify);
 CHECK(parse(std::string(300,'a')).action==A::Unknown);
 CHECK(voice(parse("battery kitni hai"))==R::Allow);
 CHECK(voice(parse("camera kholo"))==R::Unlock);
 CHECK(voice(parse("play store kholo"))==R::Unlock);
 CHECK(voice(parse("5 second baad photo lo"))==R::Unlock);
 for(int n=0;n<1000;++n){
  auto timer=parse(std::to_string(n)+" minute ka timer lagao");
  CHECK(timer.value==n*60);
  CHECK(voice(timer)==(n>=1&&n<=60?R::Allow:R::Reject));
 }
 s.locked=false;
 CHECK(voice(parse("photo lo"))==R::Reject);
 s.cameraAllowed=true;
 CHECK(voice(parse("photo lo"))==R::Confirm);
 s.confirmedByUnlockedUI=true;
 CHECK(voice(parse("photo lo"))==R::Allow);
 for(int n=-5;n<=150;++n){
  CHECK(voice({A::Brightness,n})==(n>=1&&n<=100?R::Allow:R::Reject));
  CHECK(voice({A::PhotoDelay,n})==(n>=0&&n<=30?R::Allow:R::Reject));
 }
 CHECK(voice({static_cast<A>(999),0})==R::Reject);
 CHECK(voice({A::Time,1})==R::Reject);
 s.locked=true;
 CHECK(voice(parse("photo lo"))==R::Unlock);
 for(auto flag:{&State::trustedCaller,&State::sameUser,&State::firstUnlockDone,&State::allowedByUser,&State::supported,&State::microphoneAllowed,&State::ownerMatched}){
  s.*flag=false;
  CHECK(voice(parse("torch on karo"))==R::Reject);
  s.*flag=true;
 }
 s.ownerMatched=false;
 CHECK(assess(parse("time batao"),Input::LocalUI,s)==R::Allow);
 std::cout<<checks<<" checks passed\n";
}

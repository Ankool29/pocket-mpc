#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Mackity
#include "Mackity/Mackity.cpp"
#include "Mackity/MackityProc.cpp"
AudioEffectX* creer_Mackity() { return new Mackity(0); }

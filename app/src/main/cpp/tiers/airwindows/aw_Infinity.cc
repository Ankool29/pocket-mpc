#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Infinity
#include "Infinity/Infinity.cpp"
#include "Infinity/InfinityProc.cpp"
AudioEffectX* creer_Infinity() { return new Infinity(0); }

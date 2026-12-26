#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Pressure4
#include "Pressure4/Pressure4.cpp"
#include "Pressure4/Pressure4Proc.cpp"
AudioEffectX* creer_Pressure4() { return new Pressure4(0); }

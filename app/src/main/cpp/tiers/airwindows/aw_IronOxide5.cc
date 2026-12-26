#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_IronOxide5
#include "IronOxide5/IronOxide5.cpp"
#include "IronOxide5/IronOxide5Proc.cpp"
AudioEffectX* creer_IronOxide5() { return new IronOxide5(0); }

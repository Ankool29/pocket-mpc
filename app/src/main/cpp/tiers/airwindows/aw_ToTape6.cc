#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_ToTape6
#include "ToTape6/ToTape6.cpp"
#include "ToTape6/ToTape6Proc.cpp"
AudioEffectX* creer_ToTape6() { return new ToTape6(0); }

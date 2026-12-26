#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Chamber
#include "Chamber/Chamber.cpp"
#include "Chamber/ChamberProc.cpp"
AudioEffectX* creer_Chamber() { return new Chamber(0); }

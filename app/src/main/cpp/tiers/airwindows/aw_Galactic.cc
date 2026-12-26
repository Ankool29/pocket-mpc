#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Galactic
#include "Galactic/Galactic.cpp"
#include "Galactic/GalacticProc.cpp"
AudioEffectX* creer_Galactic() { return new Galactic(0); }

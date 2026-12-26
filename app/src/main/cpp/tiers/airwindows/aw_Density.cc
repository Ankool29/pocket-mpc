#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_Density
#include "Density/Density.cpp"
#include "Density/DensityProc.cpp"
AudioEffectX* creer_Density() { return new Density(0); }

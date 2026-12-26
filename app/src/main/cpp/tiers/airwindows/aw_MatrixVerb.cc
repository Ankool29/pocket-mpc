#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_MatrixVerb
#include "MatrixVerb/MatrixVerb.cpp"
#include "MatrixVerb/MatrixVerbProc.cpp"
AudioEffectX* creer_MatrixVerb() { return new MatrixVerb(0); }

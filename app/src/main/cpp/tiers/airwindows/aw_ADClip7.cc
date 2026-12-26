#include "audioeffectx.h"
#define createEffectInstance createEffectInstance_ADClip7
#include "ADClip7/ADClip7.cpp"
#include "ADClip7/ADClip7Proc.cpp"
AudioEffectX* creer_ADClip7() { return new ADClip7(0); }

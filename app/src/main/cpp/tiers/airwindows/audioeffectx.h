// Liaison minimale écrite pour Pocket MPC : juste ce que les effets Airwindows (Chris Johnson, MIT)
// attendent de leur hôte. Ne vient pas du SDK VST ni d'un autre projet.
#pragma once
#define __audioeffect__
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <set>
#include <string>
typedef int32_t VstInt32;
typedef int VstPlugCategory;
typedef int audioMasterCallback;
enum { kPlugCategEffect = 1, kPlugCategRoomFx = 2 };
enum { kVstMaxProgNameLen = 64, kVstMaxParamStrLen = 64, kVstMaxProductStrLen = 64, kVstMaxVendorStrLen = 64 };
class AudioEffectX {
public:
    AudioEffectX(audioMasterCallback, int, int) {}
    virtual ~AudioEffectX() {}
    virtual void processReplacing(float** in, float** out, VstInt32 n) = 0;
    virtual void setParameter(VstInt32 k, float v) = 0;
    virtual float getParameter(VstInt32 k) = 0;
    virtual void getParameterName(VstInt32 k, char* t) = 0;
    virtual void getParameterDisplay(VstInt32 k, char* t) = 0;
    float getSampleRate() const { return frequence; }
    void setSampleRate(float f) { frequence = f; }
protected:
    void setNumInputs(int) {}
    void setNumOutputs(int) {}
    void setUniqueID(unsigned long) {}
    void canProcessReplacing() {}
    void canDoubleReplacing() {}
    void programsAreChunks(bool) {}
    static void vst_strncpy(char* d, const char* s, size_t n) { std::strncpy(d, s, n); }
    static void float2string(float v, char* t, int n) { std::snprintf(t, (size_t)n, "%.2f", v); }
    static void int2string(int v, char* t, int n) { std::snprintf(t, (size_t)n, "%d", v); }
    static void dB2string(float v, char* t, int n) { std::snprintf(t, (size_t)n, "%.1f", 20.f * std::log10(v + 1e-9f)); }
private:
    float frequence = 48000.f;
};
typedef AudioEffectX AudioEffect;

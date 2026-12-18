#!/bin/sh
# Compile et lance les tests du moteur sur une machine ordinaire (sans Android).
set -e
C=app/src/main/cpp
g++ -std=c++17 -O2 -w -DTEST -I $C -I $C/tiers -I $C/tiers/open303 -o /tmp/test_moteur \
  tests-moteur/test_moteur.cpp $C/moteur.cpp $C/kit.cpp $C/synth.cpp \
  $(find $C/tiers -name '*.cc') $C/tiers/open303/*.cpp -lpthread
/tmp/test_moteur

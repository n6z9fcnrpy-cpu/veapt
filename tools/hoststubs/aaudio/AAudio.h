#pragma once
#include <stdint.h>
typedef struct AAudioStreamStruct AAudioStream; typedef struct AAudioStreamBuilderStruct AAudioStreamBuilder; typedef int32_t aaudio_result_t; typedef int32_t aaudio_data_callback_result_t;
enum { AAUDIO_OK = 0, AAUDIO_CALLBACK_RESULT_CONTINUE = 0, AAUDIO_DIRECTION_OUTPUT = 0, AAUDIO_FORMAT_PCM_I16 = 1, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY = 12, AAUDIO_USAGE_GAME = 14 };
typedef aaudio_data_callback_result_t (*AAudioStream_dataCallback)(AAudioStream*, void*, void*, int32_t);
static inline int AAudio_createStreamBuilder(AAudioStreamBuilder**) { return 1; }
static inline void AAudioStreamBuilder_setDirection(AAudioStreamBuilder*, int) {} static inline void AAudioStreamBuilder_setFormat(AAudioStreamBuilder*, int) {} static inline void AAudioStreamBuilder_setChannelCount(AAudioStreamBuilder*, int) {}
static inline void AAudioStreamBuilder_setSampleRate(AAudioStreamBuilder*, int) {} static inline void AAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder*, int) {} static inline void AAudioStreamBuilder_setUsage(AAudioStreamBuilder*, int) {}
static inline void AAudioStreamBuilder_setDataCallback(AAudioStreamBuilder*, AAudioStream_dataCallback, void*) {} static inline int AAudioStreamBuilder_openStream(AAudioStreamBuilder*, AAudioStream**) { return 1; }
static inline void AAudioStreamBuilder_delete(AAudioStreamBuilder*) {} static inline int AAudioStream_getSampleRate(AAudioStream*) { return 48000; } static inline int AAudioStream_requestStart(AAudioStream*) { return 0; }

#pragma once
#include <stdio.h>
#define ANDROID_LOG_INFO 4
#define ANDROID_LOG_ERROR 6
#define __android_log_print(p, t, ...) (printf("[%s] ", t), printf(__VA_ARGS__), printf("\n"))

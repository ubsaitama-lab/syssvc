/* C · so/log.h · stage1 shared log sink: logcat + best-effort mirror file
   mirror: /sdcard/Android/data/com.dts.freefireth/files/door.log (shell/MT Manager readable) */
#ifndef STAGE1_LOG_H
#define STAGE1_LOG_H

#include <android/log.h>

#ifdef __cplusplus
extern "C" {
#endif

int  stage1_log_open(void);
void stage1_log(int prio, const char *fmt, ...) __attribute__((format(printf, 2, 3)));

#ifdef __cplusplus
}
#endif

#endif /* STAGE1_LOG_H */

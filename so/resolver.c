/* C · so/resolver.c · Android 14 arm64-v8a · walks registry.h through the il2cpp runtime API
   runtime: same process as door.c, dlopen("libil2cpp.so") + dlsym only, no engine headers
   output:  one logcat line per failed row, one summary line, all mirrored to door.log */
#include <dlfcn.h>
#include <stdint.h>
#include <stdio.h>
#include <stddef.h>
#include <string.h>

#include "log.h"
#include "registry.h"

#define LOGI(...) stage1_log(ANDROID_LOG_INFO, __VA_ARGS__)
#define LOGE(...) stage1_log(ANDROID_LOG_ERROR, __VA_ARGS__)

/* ---- il2cpp entry points, all dlsym'd: zero compile-time dependency on the engine ---- */
typedef void *(*cls_from_name_fn)(void *image, const char *ns, const char *name);
typedef void *(*field_from_name_fn)(void *cls, const char *name);
typedef size_t (*field_offset_fn)(void *field);

static cls_from_name_fn g_cls;
static field_from_name_fn g_field;
static field_offset_fn g_foffset;
static void *g_assembly; /* Assembly-CSharp image asset */

static int bind_api(void) {
    void *h = dlopen("libil2cpp.so", RTLD_NOW | RTLD_GLOBAL);
    if (!h) { LOGE("dlopen libil2cpp.so failed: %s", dlerror()); return -1; }
    g_cls     = (cls_from_name_fn)dlsym(h, "il2cpp_class_from_name");
    g_field   = (field_from_name_fn)dlsym(h, "il2cpp_class_get_field_from_name");
    g_foffset = (field_offset_fn)dlsym(h, "il2cpp_field_get_offset");
    if (!g_cls || !g_field || !g_foffset) { LOGE("dlsym missing api symbol"); return -1; }
    return 0;
}

static void *get_assembly(void) {
    typedef void *(*domain_get_fn)(void);
    typedef void *(*domain_assembly_fn)(void *domain, const char *name);
    void *h = dlopen("libil2cpp.so", RTLD_NOW | RTLD_GLOBAL);
    if (!h) return NULL;
    domain_get_fn dget = (domain_get_fn)dlsym(h, "il2cpp_domain_get");
    domain_assembly_fn dasm = (domain_assembly_fn)dlsym(h, "il2cpp_domain_assembly_open");
    if (!dget || !dasm) { LOGE("dlsym missing domain api"); return NULL; }
    return dasm(dget(), "Assembly-CSharp");
}

/* one row -> one verdict, tallied, detail logged only on failure */
static void probe_row(const struct row_s *r, int *ok, int *mismatch, int *absent, int *engine) {
    if (r->status == ROW_ENGINE) { (*engine)++; return; }
    if (r->status == ROW_FIELD_ABSENT) {
        (*absent)++;
        LOGI("absent  #%d %s::%s (%s)", r->id, r->cls, r->field, r->note ? r->note : "");
        return;
    }
    void *cls = g_cls(g_assembly, "", r->cls);
    if (!cls) {
        (*absent)++;
        LOGI("missing #%d %s::%s (class not found at runtime)", r->id, r->cls, r->field);
        return;
    }
    void *f = g_field(cls, r->field);
    if (!f) {
        (*absent)++;
        LOGI("missing #%d %s::%s (field not found)", r->id, r->cls, r->field);
        return;
    }
    if (g_foffset(f) == (size_t)r->offset) {
        (*ok)++;
    } else {
        (*mismatch)++;
        LOGI("drift   #%d %s::%s registry=0x%x runtime=0x%zx",
             r->id, r->cls, r->field, r->offset, (size_t)g_foffset(f));
    }
}

void resolver_run(void *il2cpp_base) {
    (void)il2cpp_base;
    LOGI("resolver start rows=%d sha=%s", registry_count, REGISTRY_SHA);
    if (bind_api() != 0) { LOGE("bind failed, no matrix"); return; }
    g_assembly = get_assembly();
    LOGI("assembly=%p", g_assembly);
    int ok = 0, mm = 0, ab = 0, eng = 0;
    for (int i = 0; i < registry_count; i++) probe_row(&registry_rows[i], &ok, &mm, &ab, &eng);
    LOGI("matrix done rows=%d ok=%d mismatch=%d absent=%d engine=%d%s",
         ok + mm + ab + eng, ok, mm, ab, eng, (mm || ab) ? " NON-CLEAN" : "");
}

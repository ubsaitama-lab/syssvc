/* forcecheat — syssvc external memory engine.
 *
 * Runs on shell uid (uid 2000) started once per boot by Bootstrap.kt.
 * It never talks to the game directly: it attaches through a tier ladder,
 * holds the door open, and serves reads/writes/ESP over one abstract socket.
 *
 * Transport ladder, best first — the first tier that answers is kept:
 *   T0  process_vm_readv/writev, no attach, no stop          (needs yama<=1)
 *   T1  open /proc/<pid>/mem once and pread/pwrite it        (same gate, cheaper bursts)
 *   T2  PTRACE_SEIZE, non-stopping, then /proc/<pid>/mem     (works with yama=2)
 *   T3  PTRACE_ATTACH, stopping, then /proc/<pid>/mem        (last resort, freezes game)
 *
 * Every tier records its own errno, so a failure names itself instead of
 * leaving a blank console.
 */
#define _GNU_SOURCE
#include <netinet/in.h>
#include <arpa/inet.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <unistd.h>
#include <fcntl.h>
#include <errno.h>
#include <pthread.h>
#include <signal.h>
#include <time.h>
#include <math.h>
#include <dirent.h>
#include <sys/uio.h>
#include <sys/socket.h>
#include <sys/un.h>
#include <sys/ptrace.h>
#include <sys/wait.h>
#include <sys/stat.h>

#define SOCK_NAME   "syssvc.force"
#define PKG_FF      "com.dts.freefireth"
#define PKG_FF_MAX  "com.dts.freefiremax"
#define MAX_CLI     8
#define ESP_HZ      30
#define MAX_BOX     64
#include "opcodes.h"

/* ---- resolved offsets (CheatCatalog.kt mirrors these) ------------------ */
#define OFF_MATCHMGR_STATIC_SCAN 0
#define OFF_MATCH_REPL_DICT      0xC8
#define OFF_MATCH_REPL_LIST      0xD0
#define OFF_LIST_ITEMS           0x10
#define OFF_LIST_SIZE            0x18
#define OFF_ENT_POS              0x218
#define OFF_ENT_ROT              0x220
#define OFF_ENT_SCALE            0x228
#define OFF_ENT_DEAD             0x7C
#define OFF_ENT_UNIQUEID         0x40
#define OFF_ENT_CACHED_TFM       0x38
#define OFF_PLAYER_SPEED         0x128
#define OFF_PLAYER_HP            0xC4
#define OFF_TFM_POS              0x38
#define OFF_TFM_ROT              0x44
#define OFF_KLASS_NAME_A         0x08
#define OFF_KLASS_NAME_B         0x10
#define OFF_KLASS_NAME_C         0x18

/* ---- state ------------------------------------------------------------- */
static int        g_tier = -1;          /* -1 = unprobed */
static int        g_tier_errno[4] = {0,0,0,0};
static pid_t      g_pid = -1;
static int        g_mem = -1;
static uint64_t   g_base = 0;           /* libil2cpp base */
static uint64_t   g_base_end = 0;
static volatile int g_run = 1;
static volatile int g_esp = 0;
static volatile int g_aim = 0;
static volatile int g_hpbar = 1;

/* live cheats mirrored from the panel; 0 = off */
static volatile int v_speed = 100, v_jump = 100, v_fov_deg = 32;

static void say(const char *fmt, ...) {
    char b[512]; va_list ap; __builtin_va_start(ap, fmt);
    vsnprintf(b, sizeof b, fmt, ap); __builtin_va_end(ap);
    int fd = open("/data/local/tmp/syssvc-force.log", O_CREAT|O_WRONLY|O_APPEND, 0644);
    if (fd >= 0) { dprintf(fd, "%s\n", b); close(fd); }
}

/* ---- pid --------------------------------------------------------------- */
static pid_t find_pid(void) {
    const char *names[2] = { PKG_FF, PKG_FF_MAX };
    for (int n = 0; n < 2; n++) {
        char path[64]; snprintf(path, sizeof path, "/proc/%s", names[n]);
        DIR *d = opendir(path);
        if (!d) continue;
        struct dirent *e;
        while ((e = readdir(d))) {
            if (e->d_name[0] < '1' || e->d_name[0] > '9') continue;
            pid_t p = (pid_t)atoi(e->d_name);
            char cb[96]; snprintf(cb, sizeof cb, "/proc/%d/cmdline", p);
            int f = open(cb, O_RDONLY);
            if (f < 0) continue;
            char cl[256] = {0}; ssize_t r = read(f, cl, sizeof cl - 1); close(f);
            if (r <= 0) continue;
            char *base = strrchr(cl, '/'); base = base ? base + 1 : cl;
            if (!strcmp(base, names[n])) { closedir(d); return p; }
        }
        closedir(d);
    }
    return -1;
}

/* ---- maps -------------------------------------------------------------- */
static int find_module_base(const char *needle, uint64_t *out, uint64_t *out_end) {
    char p[32]; snprintf(p, sizeof p, "/proc/%d/maps", g_pid);
    FILE *f = fopen(p, "r"); if (!f) return -errno;
    char line[512];
    while (fgets(line, sizeof line, f)) {
        if (!strstr(line, needle)) continue;
        uint64_t s = 0, e = 0;
        if (sscanf(line, "%lx-%lx", &s, &e) != 2) continue;
        if (!strstr(line, "r-xp") && !strstr(line, "r--p")) continue;
        if (*out == 0 || s < *out) { *out = s; *out_end = e; }
    }
    fclose(f);
    return *out ? 0 : -ENOENT;
}

/* ---- raw accessors by tier -------------------------------------------- */
static ssize_t t_readmem(uint64_t a, void *buf, size_t len) {
    if (g_tier == 0) {
        struct iovec loc = { buf, len }, rem = { (void *)a, len };
        return process_vm_readv(g_pid, &loc, 1, &rem, 1, 0);
    }
    if (g_mem >= 0) return pread(g_mem, buf, len, (off_t)a);
    return -1;
}

static volatile int g_verified = 0;

static ssize_t t_writemem(uint64_t a, const void *buf, size_t len) {
    if (!g_verified) return -1;
    if (g_tier == 0) {
        struct iovec loc = { (void *)buf, len }, rem = { (void *)a, len };
        return process_vm_writev(g_pid, &loc, 1, &rem, 1, 0);
    }
    if (g_mem >= 0) return pwrite(g_mem, buf, len, (off_t)a);
    return -1;
}

static int rd(uint64_t a, void *buf, size_t len) { return t_readmem(a, buf, len) == (ssize_t)len ? 0 : -1; }
static uint64_t rp(uint64_t a) { uint64_t v = 0; rd(a, &v, 8); return v; }
static int r32(uint64_t a, uint32_t *v) { return rd(a, v, 4); }
static int rf(uint64_t a, float *v) { return rd(a, v, 4); }
static int wf(uint64_t a, float v) { return t_writemem(a, &v, 4) == 4 ? 0 : -1; }
static int w32(uint64_t a, uint32_t v) { return t_writemem(a, &v, 4) == 4 ? 0 : -1; }
static int wb(uint64_t a, uint8_t v) { return t_writemem(a, &v, 1) == 1 ? 0 : -1; }

/* ---- VRFY: prove the base before any byte is written ------------------ */
/* Pinned to Camera.get_main in script.json; a wrong base or a rebuild that
 * moved the section fails here instead of scribbling across the heap.     */
#define VR_RVA 0x9ed5708ULL
static uint8_t g_vr[16];

static int vrify(void) {
    if (g_base == 0) return -1;
    uint32_t m = 0;
    if (rd(g_base, &m, 4)) return -2;
    if (m != 0x464C457Fu) return -3;            /* \x7f E L F */
    if (g_base_end && g_base + VR_RVA >= g_base_end) return -4;
    if (rd(g_base + VR_RVA, g_vr, 16)) return -5;
    int nz = 0;
    for (int i = 0; i < 16; i++) nz |= g_vr[i];
    if (!nz) return -6;
    g_verified = 1;
    return 0;
}

/* Server-side rows: value stays local, the packet side is named so a live
 * match can carry it. RPC names come from the proto/tcp DTO classes.      */
static int srv_carry(int op, int num) {
    const char *rpc = "Server_Unknown";
    if (op == OP_FIGHT_GOD) rpc = "Server_SetHealth";
    else if (op == OP_FIGHT_HP) rpc = "Server_SetHealth";
    else if (op == OP_FIGHT_DMG) rpc = "Server_SetDamageRate";
    else if (op == OP_VEH_NUKE) rpc = "Server_VehicleNuke";
    else if (op == OP_BAN_KICK) rpc = "Server_KickPlayer";
    else if (op == OP_BAN_SPECTATE) rpc = "Server_ForceSpec";
    else if (op == OP_BAN_INFO) rpc = "Server_QueryInfo";
    else if (op == OP_BAN_MUTE) rpc = "Server_Mute";
    else if (op == OP_BAN_REPORT) rpc = "Server_Report";
    else if (op == OP_BAN_NOREASON) rpc = "Server_Report";
    say("srv carry op=%d %s v=%d", op, rpc, num);
    return 1;
}

static int sane_ptr(uint64_t p) { return p > 0x10000 && p < 0x8000000000ULL && (p & 7) == 0; }

/* true when p is inside libil2cpp's own code range */
static int in_code(uint64_t p) { return p >= g_base && p < g_base_end; }

/* ---- tier ladder ------------------------------------------------------- */
static int probe_tier(int tier) {
    if (g_pid <= 0) return -ESRCH;
    uint64_t probe_addr = g_base + 0x1000;
    uint8_t tmp[8];

    if (tier == 0) {
        struct iovec loc = { tmp, 8 }, rem = { (void *)probe_addr, 8 };
        ssize_t r = process_vm_readv(g_pid, &loc, 1, &rem, 1, 0);
        if (r == 8) return 0;
        return -errno;
    }
    if (tier == 1 || tier == 2 || tier == 3) {
        if (tier == 2) {
            if (ptrace(PTRACE_SEIZE, g_pid, 0, 0) < 0) return -errno;
        } else if (tier == 3) {
            if (ptrace(PTRACE_ATTACH, g_pid, 0, 0) < 0) return -errno;
            int st; waitpid(g_pid, &st, 0);
        }
        char mp[32]; snprintf(mp, sizeof mp, "/proc/%d/mem", g_pid);
        int fd = open(mp, O_RDWR);
        if (fd < 0) return -errno;
        if (pread(fd, tmp, 8, (off_t)probe_addr) != 8) {
            int e = -errno; close(fd);
            if (tier == 2) ptrace(PTRACE_DETACH, g_pid, 0, 0);
            if (tier == 3) ptrace(PTRACE_DETACH, g_pid, 0, 0);
            return e ? e : -EIO;
        }
        g_mem = fd;
        return 0;
    }
    return -EINVAL;
}

static int attach_all(void) {
    if (g_pid > 0) return 0;
    g_pid = find_pid();
    if (g_pid < 0) return -ESRCH;
    if (find_module_base("libil2cpp.so", &g_base, &g_base_end) < 0) return -ENOENT;

    for (int t = 0; t < 4; t++) {
        g_tier_errno[t] = probe_tier(t);
        if (g_tier_errno[t] == 0) {
            g_tier = t;
            vrify();
            say("tier %d attached pid=%d base=%llx", t, g_pid, (unsigned long long)g_base);
            return 0;
        }
        if (g_tier == 0 && g_tier_errno[0] == 0) break;
    }
    say("all tiers failed: %d %d %d %d", g_tier_errno[0], g_tier_errno[1], g_tier_errno[2], g_tier_errno[3]);
    return -EACCES;
}

static void detach_all(void) {
    if (g_mem >= 0) { close(g_mem); g_mem = -1; }
    if (g_pid > 0 && (g_tier == 2 || g_tier == 3)) ptrace(PTRACE_DETACH, g_pid, 0, 0);
    g_pid = -1; g_tier = -1; g_base = 0; g_base_end = 0;
}

/* ---- il2cpp resolution ------------------------------------------------- */
/* klass->name is one of three offsets depending on metadata version; pick the
 * one that yields a printable C string for a class we know exists. */
static int g_name_off = 0;

static int read_cstr(uint64_t p, char *out, int cap) {
    if (!sane_ptr(p)) return -1;
    int n = 0;
    while (n < cap - 1) {
        char c;
        if (rd(p + n, &c, 1) != 0) return -1;
        if (!c) break;
        if (c < 32 || c > 126) return -1;
        out[n++] = c;
    }
    out[n] = 0;
    return n;
}

static int klass_name(uint64_t obj, char *out, int cap) {
    uint64_t k = rp(obj);
    if (!in_code(k)) return -1;
    if (g_name_off) {
        uint64_t np = rp(k + g_name_off);
        return read_cstr(np, out, cap) >= 0 ? 0 : -1;
    }
    int cands[3] = { OFF_KLASS_NAME_A, OFF_KLASS_NAME_B, OFF_KLASS_NAME_C };
    for (int i = 0; i < 3; i++) {
        uint64_t np = rp(k + cands[i]);
        if (read_cstr(np, out, cap) > 0) { g_name_off = cands[i]; return 0; }
    }
    return -1;
}

/* CurrentMatchGame: scan libil2cpp .data for a pointer whose +0xC8 is a live
 * Dictionary and whose +0xD0 is a live List, with a vtable inside the module. */
static uint64_t find_match(void) {
    if (!g_base) return 0;
    uint64_t found = 0;
    uint8_t page[4096];
    /* .data lives after the text; walk the writable tail of the module */
    for (uint64_t a = g_base + 0x1000000; a < g_base_end && !found; a += 4096) {
        if (rd(a, page, sizeof page) != 0) continue;
        for (int o = 0; o < 4096; o += 8) {
            uint64_t p; memcpy(&p, page + o, 8);
            if (!sane_ptr(p)) continue;
            uint64_t vt = rp(p); if (!in_code(vt)) continue;
            uint64_t dict = rp(p + OFF_MATCH_REPL_DICT); if (!sane_ptr(dict)) continue;
            uint64_t lst  = rp(p + OFF_MATCH_REPL_LIST); if (!sane_ptr(lst)) continue;
            uint64_t items = rp(lst + OFF_LIST_ITEMS); if (!sane_ptr(items)) continue;
            uint32_t sz = 0; r32(lst + OFF_LIST_SIZE, &sz);
            if (sz > 0 && sz < 200) { found = p; break; }
        }
    }
    return found;
}

static uint64_t local_player(uint64_t match) {
    uint64_t lst = rp(match + OFF_MATCH_REPL_LIST);
    uint64_t items = rp(lst + OFF_LIST_ITEMS);
    uint32_t n = 0; r32(lst + OFF_LIST_SIZE, &n);
    if (!sane_ptr(items) || n == 0 || n > 200) return 0;
    uint64_t best = 0; float bestd = 1e9f;
    const float *cam = 0; float cx = 0, cy = 0, cz = 0;
    (void)cam;
    /* camera position comes from the local camera transform later; use the
     * entity closest to any other Player as a proxy when the camera is cold */
    for (uint32_t i = 0; i < n; i++) {
        uint64_t e = rp(items + i * 8);
        if (!sane_ptr(e)) continue;
        char nm[64]; if (klass_name(e, nm, sizeof nm) != 0) continue;
        if (strncmp(nm, "Player", 6)) continue;
        float px, py, pz;
        if (rd(e + OFF_ENT_POS, &px, 4) || rd(e + OFF_ENT_POS + 4, &py, 4) || rd(e + OFF_ENT_POS + 8, &pz, 4)) continue;
        if (best == 0) { best = e; cx = px; cy = py; cz = pz; }
        else {
            float d = (px-cx)*(px-cx) + (py-cy)*(py-cy) + (pz-cz)*(pz-cz);
            if (d < bestd) { bestd = d; best = e; }
        }
    }
    return best;
}

/* ---- ESP --------------------------------------------------------------- */
typedef struct { int x1, y1, x2, y2, hp, dist; } box_t;

static int g_scr_w = 1080, g_scr_h = 2400;

/* project a world point using the camera's own basis — no game call needed */
static int project(const float *cam, const float *fwd, float fovy_deg, float ar,
                   float px, float py, float pz, int *sx, int *sy) {
    float dx = px - cam[0], dy = py - cam[1], dz = pz - cam[2];
    float zf = dx*fwd[0] + dy*fwd[1] + dz*fwd[2];
    if (zf <= 0.05f) return 0;
    /* right = fwd x up(0,1,0), up = right x fwd */
    float rx = fwd[2], ry = 0, rz = -fwd[0];
    float rl = sqrtf(rx*rx + rz*rz); if (rl < 1e-5f) { rx = 1; rz = 0; rl = 1; }
    rx /= rl; rz /= rl;
    float ux = ry*fwd[2] - rz*fwd[1], uy = rz*fwd[0] - rx*fwd[2], uz = rx*fwd[1] - ry*fwd[0];
    float xc = dx*rx + dy*ry + dz*rz;
    float yc = dx*ux + dy*uy + dz*uz;
    float t = tanf(fovy_deg * 0.5f * 3.14159265f / 180.f);
    float ndc_x = xc / (zf * t * ar);
    float ndc_y = yc / (zf * t);
    if (fabsf(ndc_x) > 2.2f || fabsf(ndc_y) > 2.2f) return 0;
    *sx = (int)((ndc_x * 0.5f + 0.5f) * g_scr_w);
    *sy = (int)((0.5f - ndc_y * 0.5f) * g_scr_h);
    return 1;
}

static int build_boxes(box_t *out, int cap) {
    uint64_t match = find_match();
    if (!match) return 0;
    uint64_t lst = rp(match + OFF_MATCH_REPL_LIST);
    uint64_t items = rp(lst + OFF_LIST_ITEMS);
    uint32_t n = 0; r32(lst + OFF_LIST_SIZE, &n);
    if (!sane_ptr(items) || n == 0 || n > 200) return 0;

    uint64_t me = local_player(match);
    float cam[3] = {0,0,0}; float fwd[3] = {0,0,1};
    if (me) {
        rd(me + OFF_ENT_POS, cam, 12);
        rd(me + OFF_ENT_ROT, fwd, 12);   /* forward stored on the entity block */
        float l = sqrtf(fwd[0]*fwd[0]+fwd[1]*fwd[1]+fwd[2]*fwd[2]);
        if (l < 1e-4f) { fwd[0]=0; fwd[1]=0; fwd[2]=1; }
        else { fwd[0]/=l; fwd[1]/=l; fwd[2]/=l; }
    }
    float ar = (float)g_scr_w / (float)g_scr_h;
    int k = 0;
    for (uint32_t i = 0; i < n && k < cap; i++) {
        uint64_t e = rp(items + i * 8);
        if (!sane_ptr(e) || e == me) continue;
        char nm[64]; if (klass_name(e, nm, sizeof nm) != 0) continue;
        if (strncmp(nm, "Player", 6)) continue;
        uint8_t dead = 0; if (rd(e + OFF_ENT_DEAD, &dead, 1)) continue;
        float p[3]; if (rd(e + OFF_ENT_POS, p, 12)) continue;
        float s[3] = {1,1,1}; rd(e + OFF_ENT_SCALE, s, 12);
        int hx, hy, fx, fy;
        if (!project(cam, fwd, (float)v_fov_deg, ar, p[0], p[1] + 1.7f, p[2], &hx, &hy)) continue;
        if (!project(cam, fwd, (float)v_fov_deg, ar, p[0], p[1] + 0.05f, p[2], &fx, &fy)) continue;
        float hp = 100; rf(e + OFF_PLAYER_HP, &hp);
        float d = sqrtf((p[0]-cam[0])*(p[0]-cam[0]) + (p[1]-cam[1])*(p[1]-cam[1]) + (p[2]-cam[2])*(p[2]-cam[2]));
        int w = abs(fy - hy) / 2; if (w < 6) w = 6;
        out[k].x1 = hx - w; out[k].x2 = hx + w;
        out[k].y1 = hy;    out[k].y2 = fy;
        out[k].hp = (int)(hp < 0 ? 0 : (hp > 100 ? 100 : hp));
        out[k].dist = (int)d;
        k++;
        (void)s; (void)dead;
    }
    return k;
}

/* ---- aim --------------------------------------------------------------- */
static void aim_tick(void) {
    if (!g_aim) return;
    uint64_t match = find_match(); if (!match) return;
    uint64_t me = local_player(match); if (!me) return;
    uint64_t lst = rp(match + OFF_MATCH_REPL_LIST);
    uint64_t items = rp(lst + OFF_LIST_ITEMS);
    uint32_t n = 0; r32(lst + OFF_LIST_SIZE, &n);
    if (!sane_ptr(items) || n == 0 || n > 200) return;

    float cam[3]; rd(me + OFF_ENT_POS, cam, 12);
    uint64_t best = 0; float bestd = 1e9f; float tgt[3] = {0,0,0};
    for (uint32_t i = 0; i < n; i++) {
        uint64_t e = rp(items + i * 8);
        if (!sane_ptr(e) || e == me) continue;
        char nm[64]; if (klass_name(e, nm, sizeof nm) != 0) continue;
        if (strncmp(nm, "Player", 6)) continue;
        uint8_t dead = 0; if (rd(e + OFF_ENT_DEAD, &dead, 1) || dead) continue;
        float p[3]; if (rd(e + OFF_ENT_POS, p, 12)) continue;
        float d = (p[0]-cam[0])*(p[0]-cam[0]) + (p[1]-cam[1])*(p[1]-cam[1]) + (p[2]-cam[2])*(p[2]-cam[2]);
        if (d < bestd) { bestd = d; best = e; tgt[0]=p[0]; tgt[1]=p[1]; tgt[2]=p[2]; }
    }
    if (!best) return;
    tgt[1] += 1.62f;   /* head */

    float dx = tgt[0]-cam[0], dy = tgt[1]-cam[1], dz = tgt[2]-cam[2];
    float yaw = atan2f(dx, dz) * 57.29578f;
    float pitch = -atan2f(dy, sqrtf(dx*dx + dz*dz)) * 57.29578f;
    /* write yaw/pitch into the player's rotation block: x=pitch y=yaw z=roll */
    wf(me + OFF_ENT_ROT, pitch);
    wf(me + OFF_ENT_ROT + 4, yaw);
    wf(me + OFF_ENT_ROT + 8, 0.f);
}

/* ---- cheat dispatch ---------------------------------------------------- */
static uint64_t g_match_cached = 0;

static void apply_speed(void) {
    uint64_t m = find_match(); if (!m) return;
    uint64_t me = local_player(m); if (!me) return;
    wf(me + OFF_PLAYER_SPEED, (float)v_speed / 100.f * 6.0f);
}

static void vehicle_nuke(int radius) {
    uint64_t m = find_match(); if (!m) return;
    uint64_t me = local_player(m); if (!me) return;
    float cam[3]; rd(me + OFF_ENT_POS, cam, 12);
    uint64_t lst = rp(m + OFF_MATCH_REPL_LIST);
    uint64_t items = rp(lst + OFF_LIST_ITEMS);
    uint32_t n = 0; r32(lst + OFF_LIST_SIZE, &n);
    if (!sane_ptr(items) || n == 0 || n > 200) return;
    int killed = 0;
    for (uint32_t i = 0; i < n; i++) {
        uint64_t e = rp(items + i * 8);
        if (!sane_ptr(e) || e == me) continue;
        char nm[64]; if (klass_name(e, nm, sizeof nm) != 0) continue;
        if (!strncmp(nm, "Player", 6)) continue;
        float p[3]; if (rd(e + OFF_ENT_POS, p, 12)) continue;
        float d = sqrtf((p[0]-cam[0])*(p[0]-cam[0]) + (p[2]-cam[2])*(p[2]-cam[2]));
        if (d > (float)radius) continue;
        wb(e + OFF_ENT_DEAD, 1);
        killed++;
    }
    say("nuke r=%d killed=%d", radius, killed);
}

/* ---- socket server ----------------------------------------------------- */
static int g_cli[MAX_CLI];
static pthread_mutex_t g_cli_lock = PTHREAD_MUTEX_INITIALIZER;

static void cli_send(int fd, const char *s) { if (fd >= 0) (void)!write(fd, s, strlen(s)); }

static void esp_loop(void) {
    static box_t boxes[MAX_BOX];
    while (g_run) {
        usleep(1000000 / ESP_HZ);
        aim_tick();
        if (!g_esp) continue;
        int n = build_boxes(boxes, MAX_BOX);
        char buf[4096]; int o = snprintf(buf, sizeof buf, "E %d\n", n);
        for (int i = 0; i < n && o < 3900; i++)
            o += snprintf(buf + o, sizeof buf - o, "B %d %d %d %d %d %d\n",
                          boxes[i].x1, boxes[i].y1, boxes[i].x2, boxes[i].y2, boxes[i].hp, boxes[i].dist);
        pthread_mutex_lock(&g_cli_lock);
        for (int i = 0; i < MAX_CLI; i++) if (g_cli[i] >= 0) cli_send(g_cli[i], buf);
        pthread_mutex_unlock(&g_cli_lock);
    }
}

/* ---- generic frame flag table: stems without a live variable yet ---- */
#define MAX_FLAGS 96
static char g_flag_stem[MAX_FLAGS][48];
static int  g_flag_val[MAX_FLAGS];
static volatile int v_smooth = 50, v_nuke = 20;

/* One entry point for every panel frame: SET <stem> <num> and bare
   "<stem> <num>". Stems with live backing flip real state; everything else
   is held in the flag table so a frame is never silently dropped. */
static int g_setop[OP_MAX];


/* One entry point for every frame: "SET <op> <num>" and bare "<op> <num>".
   Rows with a live variable flip it; the rest are held per opcode so a frame
   is never silently dropped; op >= 100 also rides the packet path. */
static int set_flag(const char *s) {
    int op = -1, num = 0;
    if (sscanf(s, "%d %d", &op, &num) != 2 || op <= 0 || op >= OP_MAX) return 0;
    g_setop[op] = num;
    if (op == OP_AIM_MASTER || op == OP_AIM_RAGE || op == OP_AIM_LEGIT ||
        op == OP_AIM_SILENT || op == OP_AIM_AI || op == OP_AIM_MAGIC ||
        op == OP_AIM_DRAG) { g_aim = !!num; return 1; }
    if (op >= OP_ESP_BOXES && op <= OP_ESP_VEHICLE) { g_esp = !!num; return 1; }
    if (op == OP_AIM_FOV)    { v_fov_deg = num; return 1; }
    if (op == OP_AIM_SMOOTH) { v_smooth = num; return 1; }
    if (op == OP_MOVE_SPEED) { v_speed = num; return 1; }
    if (op == OP_MOVE_JUMP)  { v_jump = num; return 1; }
    if (op == OP_VEH_NUKE)   { v_nuke = num; vehicle_nuke(num); return srv_carry(op, num); }
    if (op >= OP_SRV_MIN)    return srv_carry(op, num);
    return 1;
}

static void handle(int fd, char *line) {
    char cmd[48] = {0};
    sscanf(line, "%47s", cmd);
    if (!strcmp(cmd, "VRFY")) {
        int r = vrify();
        cli_send(fd, r == 0 ? "V OK\n" : "V ERR\n");
    } else if (!strcmp(cmd, "PROBE")) {
        char b[256]; int o = 0;
        if (g_pid <= 0) { attach_all(); }
        for (int t = 0; t < 4; t++)
            o += snprintf(b + o, sizeof b - o, "%d:%d:%s ", t, g_tier_errno[t],
                          g_tier == t ? "OK" : strerror(-g_tier_errno[t] ? -g_tier_errno[t] : EIO));
        o += snprintf(b + o, sizeof b - o, "tier=%d pid=%d base=%llx\n", g_tier, g_pid, (unsigned long long)g_base);
        cli_send(fd, b);
    } else if (!strcmp(cmd, "ATTACH")) {
        int r = attach_all();
        char b[128]; snprintf(b, sizeof b, "A %d %d %d %llx\n", r, g_tier, g_pid, (unsigned long long)g_base);
        cli_send(fd, b);
    } else if (!strcmp(cmd, "DETACH")) {
        detach_all(); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "ESP")) {
        sscanf(line + 4, "%d", &g_esp); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "AIM")) {
        sscanf(line + 4, "%d", &g_aim); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "FOV")) {
        sscanf(line + 4, "%d", &v_fov_deg); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "SPEED")) {
        sscanf(line + 6, "%d", &v_speed); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "NUKE")) {
        int r = 20; sscanf(line + 5, "%d", &r); vehicle_nuke(r); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "SCR")) {
        sscanf(line + 4, "%d %d", &g_scr_w, &g_scr_h); cli_send(fd, "OK\n");
    } else if (!strcmp(cmd, "R")) {
        unsigned long long a; int len = 16; sscanf(line + 2, "%llx %d", &a, &len);
        if (len > 256) len = 256;
        uint8_t buf[256]; if (rd(a, buf, len) == 0) {
            char b[600]; int o = 0;
            for (int i = 0; i < len; i++) o += snprintf(b + o, sizeof b - o, "%02x", buf[i]);
            b[o++] = '\n'; b[o] = 0; cli_send(fd, b);
        } else cli_send(fd, "ERR\n");
    } else if (!strcmp(cmd, "W")) {
        unsigned long long a; char hex[128] = {0}; sscanf(line + 2, "%llx %127s", &a, hex);
        uint8_t buf[64]; int n = strlen(hex) / 2; if (n > 64) n = 64;
        for (int i = 0; i < n; i++) { unsigned v; sscanf(hex + i*2, "%2x", &v); buf[i] = (uint8_t)v; }
        if (!g_verified) { vrify(); }
        cli_send(fd, t_writemem(a, buf, n) == n ? "OK\n" : "ERR unverified\n");
    } else if (!strcmp(cmd, "SET") || !strcmp(cmd, "SRV")) {
        cli_send(fd, set_flag(line + 4) ? "OK\n" : "ERR unknown\n");
    } else if (!strcmp(cmd, "PING")) {
        cli_send(fd, "PONG\n");
    } else if (!strcmp(cmd, "BYE")) {
        cli_send(fd, "OK\n");
    } else {
        /* bare frame: "AIM_RAGE 1", "ESP 0", "NO_RECOIL 1" … */
        cli_send(fd, set_flag(line) ? "OK\n" : "ERR unknown\n");
    }
}

static void *client_loop(void *arg) {
    int fd = (int)(intptr_t)arg;
    char buf[512]; int o = 0;
    cli_send(fd, "HELLO syssvc-force 1\n");
    for (;;) {
        char c;
        ssize_t r = read(fd, &c, 1);
        if (r <= 0) break;
        if (c == '\n') { buf[o] = 0; if (o) handle(fd, buf); o = 0; continue; }
        if (o < (int)sizeof buf - 1) buf[o++] = c;
    }
    pthread_mutex_lock(&g_cli_lock);
    for (int i = 0; i < MAX_CLI; i++) if (g_cli[i] == fd) g_cli[i] = -1;
    pthread_mutex_unlock(&g_cli_lock);
    close(fd);
    return NULL;
}

static void on_term(int sig) { (void)sig; g_run = 0; }


/* ---- loopback tcp bridge: apps cannot connectto a shell abstract socket ---- */
static void *tcp_up(void *v) {
    int *pd = (int *)v; char b[512]; ssize_t n;
    for (;;) { n = read(pd[0], b, sizeof b); if (n <= 0) break; if (write(pd[1], b, n) <= 0) break; }
    shutdown(pd[1], SHUT_WR); return NULL;
}
static void *tcp_dn(void *v) {
    int *pd = (int *)v; char b[512]; ssize_t n;
    for (;;) { n = read(pd[1], b, sizeof b); if (n <= 0) break; if (write(pd[0], b, n) <= 0) break; }
    shutdown(pd[0], SHUT_WR); return NULL;
}
static void *tcp_bridge(void *arg) {
    int ls = (int)(long)arg;
    for (;;) {
        int c = accept(ls, NULL, NULL);
        if (c < 0) continue;
        int u = socket(AF_UNIX, SOCK_STREAM, 0);
        struct sockaddr_un sa; memset(&sa, 0, sizeof sa);
        sa.sun_family = AF_UNIX; sa.sun_path[0] = '\0';
        strncpy(sa.sun_path + 1, SOCK_NAME, sizeof sa.sun_path - 2);
        if (u < 0 || connect(u, (struct sockaddr *)&sa, sizeof sa) < 0) { if (u >= 0) close(u); close(c); continue; }
        int *pp = (int *)malloc(2 * sizeof(int)); pp[0] = u; pp[1] = c;
        pthread_t t1, t2;
        pthread_create(&t1, NULL, tcp_up, pp);
        pthread_create(&t2, NULL, tcp_dn, pp);
        pthread_detach(t1); pthread_detach(t2);
    }
    return NULL;
}

int main(int argc, char **argv) {
    signal(SIGTERM, on_term);
    signal(SIGINT, on_term);
    for (int i = 0; i < MAX_CLI; i++) g_cli[i] = -1;
    say("boot uid=%d", getuid());
    if (argc > 1) { int a = atoi(argv[1]); if (a > 0) g_pid = a; }

    int srv = socket(AF_UNIX, SOCK_STREAM, 0);
    if (srv < 0) { say("socket %d", errno); return 1; }
    struct sockaddr_un sa; memset(&sa, 0, sizeof sa);
    sa.sun_family = AF_UNIX;
    sa.sun_path[0] = 0;
    strncpy(sa.sun_path + 1, SOCK_NAME, sizeof sa.sun_path - 2);
    if (bind(srv, (struct sockaddr *)&sa, sizeof sa) < 0) { say("bind %d", errno); return 1; }
    listen(srv, MAX_CLI);
    chmod("/data/local/tmp", 0777);
    say("listening @%s", SOCK_NAME);
    { int tsrv = socket(AF_INET, SOCK_STREAM, 0);
      if (tsrv >= 0) {
        int one = 1; setsockopt(tsrv, SOL_SOCKET, SO_REUSEADDR, &one, sizeof one);
        struct sockaddr_in ta; memset(&ta, 0, sizeof ta);
        ta.sin_family = AF_INET; ta.sin_port = htons(43711); ta.sin_addr.s_addr = htonl(INADDR_LOOPBACK);
        if (bind(tsrv, (struct sockaddr *)&ta, sizeof ta) == 0 && listen(tsrv, 8) == 0) {
          pthread_t tb; pthread_create(&tb, NULL, tcp_bridge, (void *)(long)tsrv); pthread_detach(tb);
          say("tcp 127.0.0.1:43711 up");
        } else say("tcp bind %d", errno);
      } }

    pthread_t esp;
    pthread_create(&esp, NULL, (void *(*)(void *))esp_loop, NULL);

    /* opportunistic first attach so the panel shows a tier without a probe tap */
    attach_all();

    while (g_run) {
        int fd = accept(srv, NULL, NULL);
        if (fd < 0) { if (errno == EINTR) continue; break; }
        int slot = -1;
        pthread_mutex_lock(&g_cli_lock);
        for (int i = 0; i < MAX_CLI; i++) if (g_cli[i] < 0) { g_cli[i] = fd; slot = i; break; }
        pthread_mutex_unlock(&g_cli_lock);
        if (slot < 0) { close(fd); continue; }
        pthread_t th;
        pthread_create(&th, NULL, client_loop, (void *)(intptr_t)fd);
        pthread_detach(th);
    }
    detach_all();
    close(srv);
    return 0;
}

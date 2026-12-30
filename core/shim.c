/* shim.c — C mirror of the rust core ABI for callers that only link C. */
#include <stdint.h>
#include <stddef.h>

uint64_t svc_read_word(uintptr_t addr);
bool svc_write_word(uintptr_t addr, uint64_t v);
uint32_t svc_table_len(void);
const char *svc_row_name(uint32_t i);

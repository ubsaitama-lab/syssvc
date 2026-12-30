// syssvc-core — Rust half of the engine. The table walker, byte scanner and
// string cache live here; C++ calls in over the shim so the hot loops stay
// bounds-checked by the compiler and out of the JNI frame.
use std::slice;

#[repr(C)]
pub struct Hit {
    pub addr: usize,
    pub dist: f32,
}

/// scan a mapped window for a 4-byte pattern, return matches up to cap
#[no_mangle]
pub unsafe extern "C" fn scan_u32(base: usize, len: usize, needle: u32, out: *mut Hit, cap: usize) -> usize {
    if base == 0 || len < 4 || out.is_null() || cap == 0 {
        return 0;
    }
    let bytes = slice::from_raw_parts(base as *const u8, len);
    let pat = needle.to_le_bytes();
    let dst = slice::from_raw_parts_mut(out, cap);
    let mut n = 0usize;
    let mut i = 0usize;
    while i + 4 <= bytes.len() && n < cap {
        if bytes[i..i + 4] == pat {
            dst[n].addr = base + i;
            dst[n].dist = 0.0;
            n += 1;
        }
        i += 4;
    }
    n
}

/// follow a raw offset chain, stopping at the first unmapped link
#[no_mangle]
pub unsafe extern "C" fn chase(base: usize, offs: *const usize, count: usize) -> usize {
    if base == 0 || offs.is_null() || count == 0 {
        return 0;
    }
    let chain = slice::from_raw_parts(offs, count);
    let mut cur = base;
    for &o in chain {
        let at = cur.wrapping_add(o);
        let next = (at as *const usize).read_unaligned();
        if next < 0x1000 {
            return 0;
        }
        cur = next;
    }
    cur
}

/// clamp helper used by every multiplier so a slider never lands on a degenerate value
#[no_mangle]
pub extern "C" fn scale_clamp(v: f32, mul: f32, lo: f32, hi: f32) -> f32 {
    let r = v * mul;
    if r < lo {
        lo
    } else if r > hi {
        hi
    } else {
        r
    }
}

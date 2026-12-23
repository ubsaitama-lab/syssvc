//! syssvc rust cheat kernel — no_std. Offsets live in table.rs, generated
//! from names.tsv + cheats.json. Raw word ops on resolved addresses only.
#![no_std]
#![allow(non_snake_case)]

mod table;

use core::ffi::c_void;

#[repr(C)]
pub struct Row {
    pub name: *const u8,
    pub offset: u32,
    pub slider: u32,
}

pub static TABLE: &[Row] = table::ROWS;

#[inline(always)]
unsafe fn read_word(addr: usize) -> u64 {
    (addr as *const u64).read_volatile()
}

#[inline(always)]
unsafe fn write_word(addr: usize, v: u64) {
    (addr as *mut u64).write_volatile(v);
}

/// C ABI: read a 64-bit word at an absolute address.
#[no_mangle]
pub unsafe extern "C" fn svc_read_word(addr: usize) -> u64 {
    read_word(addr)
}

/// C ABI: write a 64-bit word at an absolute address.
#[no_mangle]
pub unsafe extern "C" fn svc_write_word(addr: usize, v: u64) -> bool {
    write_word(addr, v);
    true
}

/// C ABI: row count of the static table.
#[no_mangle]
pub extern "C" fn svc_table_len() -> u32 {
    TABLE.len() as u32
}

/// C ABI: name pointer of row i, or null.
#[no_mangle]
pub extern "C" fn svc_row_name(i: u32) -> *const u8 {
    TABLE.get(i as usize).map(|r| r.name).unwrap_or(core::ptr::null())
}

/// C ABI: offset of row i, or 0.
#[no_mangle]
pub extern "C" fn svc_row_offset(i: u32) -> u32 {
    TABLE.get(i as usize).map(|r| r.offset).unwrap_or(0)
}

#[no_mangle]
pub extern "C" fn svc_hello() -> *const u8 {
    b"syssvc-rust-core\0".as_ptr()
}

#[panic_handler]
fn panic(_: &core::panic::PanicInfo) -> ! {
    loop {}
}

#[allow(dead_code)]
fn _touch(_: *mut c_void) {}

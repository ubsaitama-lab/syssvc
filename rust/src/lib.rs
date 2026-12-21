// rust/src/lib.rs — source mirror of the in-uid core (PC-built; the phone runtime is C++)
#![allow(non_snake_case)]

type ClassFromName = unsafe extern "C" fn(*mut core::ffi::c_void, *const i8, *const i8) -> *mut core::ffi::c_void;
type FieldFromName = unsafe extern "C" fn(*mut core::ffi::c_void, *const i8) -> *mut core::ffi::c_void;
type FieldGetOffset = unsafe extern "C" fn(*mut core::ffi::c_void) -> usize;

pub struct Il2cpp {
    pub lib: *mut core::ffi::c_void,
    class_from_name: Option<ClassFromName>,
    field_from_name: Option<FieldFromName>,
    field_get_offset: Option<FieldGetOffset>,
}

impl Il2cpp {
    pub fn bind() -> Option<Self> {
        let name = std::ffi::CString::new("libil2cpp.so").ok()?;
        let h = unsafe { libc::dlopen(name.as_ptr(), libc::RTLD_NOLOAD) };
        if h.is_null() {
            return None;
        }
        unsafe fn sym<T>(h: *mut core::ffi::c_void, n: &std::ffi::CStr) -> Option<T> {
            let p = libc::dlsym(h, n.as_ptr());
            if p.is_null() {
                None
            } else {
                Some(std::mem::transmute_copy(&p))
            }
        }
        Some(Self {
            lib: h,
            class_from_name: unsafe { sym(h, std::ffi::c"il2cpp_class_from_name") },
            field_from_name: unsafe { sym(h, std::ffi::c"il2cpp_class_get_field_from_name") },
            field_get_offset: unsafe { sym(h, std::ffi::c"il2cpp_field_get_offset") },
        })
    }

    fn field_offset(&self, _ns: &str, _cls: &str, _fld: &str) -> Option<usize> {
        // image chain: il2cpp_domain_get() -> assembly open -> image -> class_from_name.
        // Mirrors core_common.cpp; exception-free so the payload cannot unwind inside the game.
        None
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn JNI_OnLoad(_vm: *mut core::ffi::c_void, _res: *mut core::ffi::c_void) -> i32 {
    0x0001_0006 // JNI_VERSION_1_6
}

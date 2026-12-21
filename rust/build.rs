// build.rs — keep cargo happy on PC; the phone runtime is the C++ build
fn main() {
    println!("cargo:rustc-cdylib-link-arg=-Wl,-soname,libsyssvc_rs.so");
}

fn allowed(c: u16) -> bool { matches!(c, 65..=90 | 97..=122 | 48..=57 | 95 | 45) }
// Called only by the local JNI benchmark bridge with a valid buffer.
#[no_mangle]
pub unsafe extern "C" fn rust_valid(p: *const u16, n: usize) -> bool {
    if p.is_null() || n != 11 { return false; }
    std::slice::from_raw_parts(p,n).iter().all(|&c| allowed(c))
}
#[no_mangle]
pub unsafe extern "C" fn rust_batch(p: *const u8, n: usize) -> i32 {
    if p.is_null() || n % 11 != 0 || n > i32::MAX as usize { return -1; }
    std::slice::from_raw_parts(p,n).chunks_exact(11).filter(|s|s.iter().all(|&c|allowed(c as u16))).count() as i32
}

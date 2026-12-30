// Stable UTF-16 order matches String.compareTo, including supplementary characters.
fn order(data: &[u16], offsets: &[u32], output: &mut [u32]) -> bool {
    if offsets.len() != output.len()+1 || offsets[0] != 0 ||
        offsets.last().copied() != Some(data.len() as u32) ||
        offsets.windows(2).any(|pair| pair[0] > pair[1]) { return false; }
    for (i, slot) in output.iter_mut().enumerate() { *slot = i as u32; }
    let key = |i: usize| &data[offsets[i] as usize..offsets[i+1] as usize];
    output.sort_unstable_by(|&a, &b| key(a as usize).cmp(key(b as usize)).then(a.cmp(&b)));
    true
}

/// # Safety
/// Caller supplies three disjoint aligned buffers of length, count+1 and count elements.
/// All memory remains owned by the caller. No pointers escape the call.
#[no_mangle]
pub unsafe extern "C" fn wave_sort(data: *const u16, length: i32, offsets: *const u32,
                                   count: i32, output: *mut u32) -> i32 {
    if data.is_null() || offsets.is_null() || output.is_null() ||
       !(1..=16_000_000).contains(&length) || !(1..=1_000_000).contains(&count) { return 0; }
    let n = count as usize;
    order(std::slice::from_raw_parts(data, length as usize),
          std::slice::from_raw_parts(offsets, n+1),
          std::slice::from_raw_parts_mut(output, n)) as i32
}

#[test]
fn stable_and_bounded() {
    let mut out = [0; 4];
    assert!(order(&[98,97,97], &[0,1,1,2,3], &mut out));
    assert_eq!(out, [1,2,3,0]);
    assert!(!order(&[98,97,97], &[0,1,5,2,3], &mut out));
}
#[test]
fn large_library() {
    let keys = (0..10000u16).rev().collect::<Vec<_>>();
    let mut output = vec![0;10000];
    assert!(order(&keys, &(0..=10000).collect::<Vec<_>>(), &mut output));
    assert!(output.into_iter().eq((0..10000).rev()));
}
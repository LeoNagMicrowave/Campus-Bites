- [x] Enforce Student ID format `00-00-0000` in registration and guide form input.
- [x] Update demo/test IDs and add regression coverage for invalid formats.
- [x] Run the test suite and review the diff.

Review: `:app:test --no-daemon --console=plain` passed. Regression tests cover invalid IDs, valid IDs, typing, pasting, and editing. `git diff --check` passed. Existing SellerApplicationDAO changes were left untouched.

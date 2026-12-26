#!/usr/bin/env bash
# Prints the current 6-digit authenticator code for a seeded demo user.
# Usage: scripts/totp.sh [base32-secret]   (default: the secret shared by the demo users)
set -euo pipefail
python3 - "${1:-JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP}" <<'PY'
import base64, hashlib, hmac, struct, sys, time
now = time.time()
mac = hmac.new(base64.b32decode(sys.argv[1]), struct.pack(">Q", int(now // 30)), hashlib.sha1).digest()
o = mac[-1] & 15
code = (struct.unpack(">I", mac[o:o + 4])[0] & 0x7FFFFFFF) % 10**6
print(f"{code:06d}  (valid for {30 - int(now % 30)}s)")
PY

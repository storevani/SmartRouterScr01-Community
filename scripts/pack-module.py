"""Đóng gói một module trong modules/ thành zip KernelSU, luôn dùng LF và thứ tự cố định.

Nếu module có payload.json, tải gói đã ghim SHA-256 và lấy thêm tệp nhị phân từ đó. Kho không chứa APK.
"""
import hashlib
import io
import json
import pathlib
import sys
import urllib.request
import zipfile

root = pathlib.Path(__file__).resolve().parent.parent
src = root / "modules" / sys.argv[1]
out = pathlib.Path(sys.argv[2])
files = {f.relative_to(src).as_posix(): f.read_bytes().replace(b"\r\n", b"\n") for f in src.rglob("*") if f.is_file()}
if "payload.json" in files:
    spec = json.loads(files.pop("payload.json"))
    with urllib.request.urlopen(spec["url"], timeout=60) as r:
        data = r.read()
    if hashlib.sha256(data).hexdigest() != spec["sha256"]:
        sys.exit("Gói nguồn không khớp SHA-256")
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for name, digest in spec["files"].items():
            files[name] = z.read(name)
            if hashlib.sha256(files[name]).hexdigest() != digest:
                sys.exit(f"{name} không khớp SHA-256")
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for name in sorted(files, key=lambda n: n.lower().split("/")):
        info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
        info.external_attr = 0o100644 << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, files[name])
print(hashlib.sha256(out.read_bytes()).hexdigest(), out.name)

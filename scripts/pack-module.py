"""Đóng gói một module trong modules/ thành zip KernelSU, luôn dùng LF và thứ tự cố định."""
import hashlib
import pathlib
import sys
import zipfile

root = pathlib.Path(__file__).resolve().parent.parent
src = root / "modules" / sys.argv[1]
out = pathlib.Path(sys.argv[2])
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for f in sorted(p for p in src.rglob("*") if p.is_file()):
        info = zipfile.ZipInfo(f.relative_to(src).as_posix(), (2026, 1, 1, 0, 0, 0))
        info.external_attr = 0o100644 << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, f.read_bytes().replace(b"\r\n", b"\n"))
print(hashlib.sha256(out.read_bytes()).hexdigest(), out.name)

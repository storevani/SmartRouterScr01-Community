"""Dựng app/src/main/res/raw/ttl_loader, bộ nạp đổi TTL cho SCR01 (arm64, Linux 4.14).

Nhân SCR01 không có đích iptables TTL/HL, tc của Android 11 bị bỏ phần BPF. Tệp này tự ghép:
- chương trình eBPF tc: gói IPv4/IPv6 có TTL/hop limit từ MIN trở lên và khác TTL đã chọn được đặt thành TTL đó.
  Giữ TTL nhỏ để traceroute từ máy khách vẫn chạy.
- chương trình ELF tĩnh: đọc ifindex và TTL từ hai đối số, ghi TTL vào chương trình trên, gọi bpf(PROG_LOAD), gắn vào clsact egress ưu tiên 49.
  Trả mã thoát bằng errno của nhân, 0 là thành công.

Chạy: python scripts/build-ttl-loader.py [tệp đích] [MIN]. Cùng đầu vào cho cùng từng byte.
"""
import struct
import sys
from pathlib import Path

TTL, PRIORITY = 64, 49
BASE = 0x400000


def program(minimum):
    out, labels, jumps, slots = [], {}, [], []

    def target():  # lệnh kế tiếp có hằng số là TTL, bộ nạp sẽ ghi giá trị thật
        slots.append(len(out) * 8 + 4)

    def ins(op, dst=0, src=0, off=0, imm=0):
        out.append([op, dst, src, off, imm])

    def jump(op, dst, imm, label):
        jumps.append((len(out), label))
        ins(op, dst, 0, 0, imm)

    def load(offset, size):  # bpf_skb_load_bytes(skb, offset, fp-8, size)
        ins(0xBF, 1, 6); ins(0xB7, 2, imm=offset); ins(0xBF, 3, 10); ins(0x07, 3, imm=-8)
        ins(0xB7, 4, imm=size); ins(0x85, imm=26)
        jump(0x55, 0, 0, "out")

    def store(offset):  # bpf_skb_store_bytes(skb, offset, fp-8, 1, 0)
        ins(0xBF, 1, 6); ins(0xB7, 2, imm=offset); ins(0xBF, 3, 10); ins(0x07, 3, imm=-8)
        ins(0xB7, 4, imm=1); ins(0xB7, 5); ins(0x85, imm=9)

    def select():
        ins(0x71, 8, 10, -8)
        target(); jump(0x15, 8, TTL, "out")
        jump(0xA5, 8, minimum, "out")

    ins(0xBF, 6, 1)
    ins(0x61, 7, 6, 16)  # skb->protocol, network order
    jump(0x15, 7, 0x0008, "ipv4")
    jump(0x15, 7, 0xDD86, "ipv6")
    jump(0x05, 0, 0, "out")
    labels["ipv4"] = len(out)
    load(8, 2)
    select()
    ins(0x69, 9, 10, -8)
    target(); ins(0xB7, 1, imm=TTL); ins(0x73, 10, 1, -8)
    ins(0x69, 4, 10, -8)
    ins(0xBF, 1, 6); ins(0xB7, 2, imm=10); ins(0xBF, 3, 9); ins(0xB7, 5, imm=2)
    ins(0x85, imm=10)  # bpf_l3_csum_replace
    jump(0x55, 0, 0, "out")
    store(8)
    jump(0x05, 0, 0, "out")
    labels["ipv6"] = len(out)
    load(7, 1)
    select()
    target(); ins(0xB7, 1, imm=TTL); ins(0x73, 10, 1, -8)
    store(7)
    labels["out"] = len(out)
    ins(0xB7, 0, imm=-1)  # TC_ACT_UNSPEC: các bộ lọc khác vẫn chạy
    ins(0x95)
    for index, label in jumps:
        out[index][3] = labels[label] - index - 1
    return b"".join(struct.pack("<BBhi", op, src << 4 | dst, off, imm) for op, dst, src, off, imm in out), len(out), slots


def attribute(kind, payload):
    size = 4 + len(payload)
    return struct.pack("<HH", size, kind) + payload + bytes(-size % 4)


def build(minimum=32):
    bpf, count, slots = program(minimum)
    data_address = BASE + 0x10000
    # data: insns | license | attr | netlink message | reply buffer (bss)
    license_at = data_address + len(bpf)
    data = bytearray(bpf + b"MIT\0" + bytes(4))
    attr_at = data_address + len(data)
    data += struct.pack("<IIQQIIQII", 3, count, data_address, license_at, 0, 0, 0, 0, 0)
    message_at = data_address + len(data)
    head = struct.pack("<BxxxiIII", 0, 0, 1, 0xFFFFFFF3, PRIORITY << 16 | 0x0300)
    kind = attribute(1, b"bpf\0")
    options = attribute(6, bytes(4)) + attribute(7, b"smartrouter_ttl\0") + attribute(8, struct.pack("<I", 1))
    body = head + kind + attribute(2, options)
    data += struct.pack("<IHHII", 16 + len(body), 44, 0x605, 1, 0) + body
    ifindex_at = message_at + 16 + 4
    fd_at = message_at + 16 + len(head) + len(kind) + 4 + 4
    message_size = 16 + len(body)
    data += bytes(-len(data) % 16)
    reply_at = data_address + len(data)

    code, labels, branches = [], {}, []
    emit = code.append

    def mov(reg, value):
        emit(0xD2800000 | (value & 0xFFFF) << 5 | reg)
        if value >> 16:
            emit(0xF2A00000 | (value >> 16) << 5 | reg)

    def call(number):
        mov(8, number)
        emit(0xD4000001)

    def branch(word, label):
        branches.append((len(code), label))
        emit(word)

    def check():  # x0 < 0: thoát bằng -x0
        emit(0xF100001F)  # cmp x0, #0
        branch(0x5400000B, "error")  # b.lt

    emit(0xF94003E9)  # ldr x9, [sp]
    emit(0xF1000D3F)  # cmp x9, #3
    branch(0x54000001, "usage")  # b.ne
    mov(12, 10)
    for reg, load in ((19, 0xF9400BEA), (21, 0xF9400FEA)):  # ldr x10, [sp, #16] rồi [sp, #24]
        emit(load)
        mov(reg, 0)
        labels[f"digit{reg}"] = len(code)
        emit(0x3840154B)  # ldrb w11, [x10], #1
        branch(0x3400000B, f"parsed{reg}")  # cbz w11
        emit(0x5100C16B)  # sub w11, w11, #48
        emit(0x7100257F)  # cmp w11, #9
        branch(0x54000008, "usage")  # b.hi
        emit(0x1B0C2C00 | reg << 5 | reg)  # madd w[reg], w[reg], w12, w11
        branch(0x14000000, f"digit{reg}")
        labels[f"parsed{reg}"] = len(code)
        branch(0x34000000 | reg, "usage")  # cbz w[reg]
    emit(0x7103FEBF)  # cmp w21, #255
    branch(0x54000008, "usage")  # b.hi
    for slot in slots:
        mov(9, data_address + slot); emit(0xB9000135)  # str w21, [x9]
    mov(0, 5); mov(1, attr_at); mov(2, 48); call(280)  # bpf(BPF_PROG_LOAD)
    check()
    mov(9, fd_at); emit(0xB9000120)  # str w0, [x9]
    mov(9, ifindex_at); emit(0xB9000133)  # str w19, [x9]
    mov(0, 16); mov(1, 3); mov(2, 0); call(198)  # socket(AF_NETLINK, SOCK_RAW, NETLINK_ROUTE)
    check()
    emit(0xAA0003F4)  # mov x20, x0
    mov(1, message_at); mov(2, message_size); call(64)
    check()
    emit(0xAA1403E0)  # mov x0, x20
    mov(1, reply_at); mov(2, 1024); call(63)
    check()
    mov(9, reply_at); emit(0xB9801120)  # ldrsw x0, [x9, #16]
    labels["error"] = len(code)
    emit(0xCB0003E0)  # neg x0, x0
    call(93)
    labels["usage"] = len(code)
    mov(0, 125); call(93)
    for index, label in branches:
        delta = labels[label] - index
        code[index] |= delta & 0x3FFFFFF if code[index] >> 26 == 5 else (delta & 0x7FFFF) << 5

    text = struct.pack(f"<{len(code)}I", *code)
    text_at = 64 + 56 * 2
    data_offset = text_at + len(text)
    data_offset += -data_offset % 4096
    header = b"\x7fELF\x02\x01\x01" + bytes(9) + struct.pack(
        "<HHIQQQIHHHHHH", 2, 183, 1, BASE + text_at, 64, 0, 0, 64, 56, 2, 0, 0, 0)
    segments = struct.pack("<IIQQQQQQ", 1, 5, 0, BASE, BASE, text_at + len(text), text_at + len(text), 4096)
    segments += struct.pack("<IIQQQQQQ", 1, 6, data_offset, data_address, data_address, len(data), len(data) + 1024, 4096)
    image = header + segments + text
    return image + bytes(data_offset - len(image)) + bytes(data)


if __name__ == "__main__":
    root = Path(__file__).resolve().parent.parent
    target = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "app/src/main/res/raw/ttl_loader"
    target.write_bytes(build(int(sys.argv[2]) if len(sys.argv) > 2 else 32))
    print(target, target.stat().st_size, "byte")

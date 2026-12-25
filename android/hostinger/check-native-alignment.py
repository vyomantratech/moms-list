"""Verify ELF PT_LOAD alignment in 64-bit native libraries bundled with Play AAB."""
import struct
import sys
import zipfile

failures = []
with zipfile.ZipFile(sys.argv[1]) as archive:
    paths = [n for n in archive.namelist() if n.endswith(".so") and
             ("/arm64-v8a/" in n or "/x86_64/" in n)]
    if not paths:
        raise SystemExit("Expected WebRTC 64-bit native libraries in AAB")
    for path in paths:
        elf = archive.read(path)
        if elf[:5] != b"\x7fELF\x02" or elf[5] not in (1, 2):
            failures.append(path + ": not an ELF64 native object"); continue
        end = "<" if elf[5] == 1 else ">"
        offset = struct.unpack_from(end+"Q",elf,32)[0]
        size, count = struct.unpack_from(end+"HH",elf,54)
        if size < 56 or offset + size*count > len(elf):
            failures.append(path + ": invalid program headers");continue
        loads = [struct.unpack_from(end+"IIQQQQQQ",elf,offset+i*size)
                 for i in range(count) if struct.unpack_from(end+"I",elf,offset+i*size)[0] == 1]
        if not loads or any(seg[7] < 16384 or (seg[3]-seg[2])%16384 for seg in loads):
            failures.append(path + ": PT_LOAD not aligned to 16 KB")
        else:
            print(path + ": 16 KB ELF alignment OK")
if failures:
    raise SystemExit("\n".join(failures))

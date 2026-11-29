"""Check Android ELF 16 KiB PT_LOAD alignment in packaged ARM64 libraries.

This checks ELF program headers. It is not a substitute for zipalign verification
or execution on a real 16 KiB page-size Android device.
"""
from pathlib import Path
from zipfile import ZipFile
import argparse
import struct

def audit(apk: Path) -> tuple[int,int]:
    issues=[]
    count=0
    with ZipFile(apk) as z:
        libs=[n for n in z.namelist() if n.startswith("lib/arm64-v8a/") and n.endswith(".so")]
        count=len(libs)
        for name in libs:
            data=z.read(name)
            if data[:4]!=b"\x7fELF" or data[4]!=2:
                issues.append((name,"not a valid 64-bit ELF"))
                continue
            endian="<" if data[5]==1 else ">"
            phoff=struct.unpack_from(endian+"Q",data,32)[0]
            entsize=struct.unpack_from(endian+"H",data,54)[0]
            entries=struct.unpack_from(endian+"H",data,56)[0]
            aligned=[]
            for i in range(entries):
                j=phoff+i*entsize
                if struct.unpack_from(endian+"I",data,j)[0]==1:
                    aligned.append(struct.unpack_from(endian+"Q",data,j+48)[0])
            least=min(aligned,default=0)
            print(f"{name}: min PT_LOAD alignment {least}")
            if least < 16384:
                issues.append((name,least))
    print(f"ARM64_NATIVE_LIBS={count}; ELF_16KB_INCOMPATIBLE={len(issues)}")
    for name,reason in issues: print(f"ERROR {name}: {reason}")
    return count,len(issues)

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("apk",type=Path)
    args=p.parse_args()
    if not args.apk.is_file():
        p.error(f"APK not found: {args.apk}")
    count,bad=audit(args.apk)
    raise SystemExit(0 if count>0 and bad==0 else 1)

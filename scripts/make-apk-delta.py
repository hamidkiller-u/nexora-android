"""Create an exact binary patch using unchanged compressed APK entries (no external tools).

Usage: python scripts/make-apk-delta.py previous.apk next.apk update.nxd
The Android client verifies both hashes, package identity and the signing certificate.
"""
import argparse, gzip, hashlib, pathlib, struct, zipfile

def compressed_entries(path, data):
    result = {}
    with zipfile.ZipFile(path) as apk:
        for entry in apk.infolist():
            start = entry.header_offset
            name_length, extra_length = struct.unpack_from('<HH', data, start + 26)
            offset = start + 30 + name_length + extra_length
            block = data[offset:offset + entry.compress_size]
            if len(block) > 64:
                result[hashlib.sha256(block).digest()] = (offset, len(block))
    return result

def create(base_path, target_path, output):
    base, target = base_path.read_bytes(), target_path.read_bytes()
    available = compressed_entries(base_path, base)
    pieces = []
    with zipfile.ZipFile(target_path) as apk:
        for entry in apk.infolist():
            offset = entry.header_offset + 30 + struct.unpack_from('<H',target,entry.header_offset+26)[0] + struct.unpack_from('<H',target,entry.header_offset+28)[0]
            block = target[offset:offset+entry.compress_size]
            match = available.get(hashlib.sha256(block).digest())
            if match and base[match[0]:match[0]+match[1]] == block:
                pieces.append((offset, *match))
    pieces.sort()
    operations, cursor = [], 0
    for position, offset, size in pieces:
        if position > cursor: operations.append((1, target[cursor:position]))
        operations.append((0, offset, size))
        cursor = position + size
    if cursor < len(target): operations.append((1, target[cursor:]))
    with gzip.open(output,'wb',compresslevel=9) as out:
        out.write(struct.pack('>IQ',0x4e584431,len(target)))
        out.write(hashlib.sha256(base).digest()+hashlib.sha256(target).digest())
        out.write(struct.pack('>I',len(operations)))
        for operation in operations:
            if operation[0] == 0: out.write(struct.pack('>BQI',*operation))
            else: out.write(struct.pack('>BI',1,len(operation[1]))+operation[1])
    print(f'Patch: {output.stat().st_size:,} / APK: {len(target):,} bytes; saved {100*(1-output.stat().st_size/len(target)):.1f}%')

if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('base',type=pathlib.Path);parser.add_argument('target',type=pathlib.Path);parser.add_argument('output',type=pathlib.Path)
    args=parser.parse_args();create(args.base,args.target,args.output)

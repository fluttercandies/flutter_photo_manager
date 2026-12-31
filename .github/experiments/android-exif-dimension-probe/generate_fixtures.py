#!/usr/bin/env python3
# Tiny synthetic fixtures generated from a solid 32x24 RGB image. No external media.
import base64, hashlib, pathlib, struct, sys
P = lambda fmt, *v: struct.pack('<' + fmt, *v)
out = pathlib.Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
FIXED = {
    'control.jpg': ('/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAYACADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDIooor7o+HCiiigAooooAKKKKAP//Z', '3c568c477f9c2e7d1e9bedb203bd59a424d861ef56267a47370d16cbd9b1ef2a'),
    'rotated.jpg': ('/9j/4AAQSkZJRgABAQAAAQABAAD/4QAiRXhpZgAATU0AKgAAAAgAAQESAAMAAAABAAYAAAAAAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAYACADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDIooor7o+HCiiigAooooAKKKKAP//Z', '2d1b648babdbd883d88e0057b5f08ce90d8ace8de32902ddd081b064fc38ee8f'),
    'control.png': ('iVBORw0KGgoAAAANSUhEUgAAACAAAAAYCAIAAAAUMWhjAAAAJklEQVR4nGMUbLjLQEvARFPTRy0YtWDUglELRi0YtWDUglELqAYA4MMBnlkGstIAAAAASUVORK5CYII=', 'df66c2254f179bcd87330ee3de94c510f07ad45454f22ad6e66051e10dc7ec78'),
    'control.webp': ('UklGRkoAAABXRUJQVlA4ID4AAACQAwCdASogABgAPm0ylkekIqIhKAgAgA2JZQB2APwA/AAAiITgAP7paR//9Jo1T8faW//+jBcBwPeEAAAAAA==', '201297a03a0a3d198228063c8ae6eefc6748263937d6582a36e2a53ba853885e'),
    'control.heic': ('AAAAHGZ0eXBoZWljAAAAAG1pZjFoZWljbWlhZgAAAWltZXRhAAAAAAAAACFoZGxyAAAAAAAAAABwaWN0AAAAAAAAAAAAAAAAAAAAAA5waXRtAAAAAAABAAAAImlsb2MAAAAAREAAAQABAAAAAAGNAAEAAAAAAAAANgAAACNpaW5mAAAAAAABAAAAFWluZmUCAAAAAAEAAGh2YzEAAAAA6WlwcnAAAADKaXBjbwAAAHZodmNDAQNwAAAAAAAAAAAAHvAA/P34+AAADwMgAAEAGEABDAH//wNwAAADAJAAAAMAAAMAHroCQCEAAQAqQgEBA3AAAAMAkAAAAwAAAwAeoCCBBZbqrprm4CGgwIAAAAMAgAAAAwCEIgABAAZEAcFzwYkAAAAUaXNwZQAAAAAAAABAAAAAQAAAAChjbGFwAAAAIAAAAAEAAAAYAAAAAf///+AAAAAC////2AAAAAIAAAAQcGl4aQAAAAADCAgIAAAAF2lwbWEAAAAAAAAAAQABBIECBIMAAAA+bWRhdAAAADIoAa8E8haHNHFk0t/4kf/I/Z+P//yMFBJtUI7P0FLEYCa/deugZMTNE6ls0CgrqKdepg==', '3e6b67b2c7cf29df42ba71a84431b59b855d2210e2a4935943a64765b7097c15'),
    'control.avif': ('AAAAIGZ0eXBhdmlmAAAAAGF2aWZtaWYxbWlhZk1BMUEAAAD5bWV0YQAAAAAAAAAvaGRscgAAAAAAAAAAcGljdAAAAAAAAAAAAAAAAFBpY3R1cmVIYW5kbGVyAAAAAA5waXRtAAAAAAABAAAAHmlsb2MAAAAARAAAAQABAAAAAQAAASEAAAAiAAAAKGlpbmYAAAAAAAEAAAAaaW5mZQIAAAAAAQAAYXYwMUNvbG9yAAAAAGppcHJwAAAAS2lwY28AAAAUaXNwZQAAAAAAAAAgAAAAGAAAABBwaXhpAAAAAAMICAgAAAAMYXYxQ4EgAAAAAAATY29scm5jbHgAAgACAACAAAAAF2lwbWEAAAAAAAAAAQABBAECgwQAAAAqbWRhdAoMIAAAAifubXyQENACMhIQALwAAAJAAAANwL0fRzkzC4A=', '8b3d1116671ea41b1e0e84f93d8407bebc8b67524c3ee492a4d5a6f2863cb6db'),
}
for name, (encoded, expected) in FIXED.items():
    data = base64.b64decode(encoded)
    assert hashlib.sha256(data).hexdigest() == expected
    (out / name).write_bytes(data)
# Two valid 2x2 TIFF files. Far IFD stays below 4 MiB total.
for name, offset in [('near-ifd.tiff', 8), ('far-ifd.tiff', 4*1024*1024-4096)]:
    tags = [(256,4,1,2),(257,4,1,2),(258,3,1,8),(259,3,1,1),
            (262,3,1,1),(273,4,1,offset+2+10*12+4),(277,3,1,1),
            (278,4,1,2),(279,4,1,4),(284,3,1,1)]
    with (out / name).open('wb') as f:
        f.write(P('2sHI',b'II',42,offset)); f.seek(offset); f.write(P('H',len(tags)))
        for tag in tags: f.write(P('HHII',*tag))
        f.write(P('I',0)); f.write(bytes([0,85,170,255]))
# Synthetic DNG: preview 16x12, CFA raw sensor 64x48, declared default crop 56x40.
W,H=64,48
# Field type widths: BYTE=1, ASCII=1, SHORT=2, LONG=4, RATIONAL=8, SRATIONAL=8.
def field(tag,typ,vals):
 if typ in (1,2,7): b=bytes(vals); count=len(b)
 elif typ==3: b=P('H'*len(vals),*vals); count=len(vals)
 elif typ==4: b=P('I'*len(vals),*vals); count=len(vals)
 elif typ in (5,10):
  v=[x for pair in vals for x in pair]; b=P(('I' if typ==5 else 'i')*len(v),*v); count=len(vals)
 else: raise Exception(typ)
 return tag,typ,count,b
raw=[field(254,4,[0]),field(256,4,[W]),field(257,4,[H]),field(258,3,[16]),field(259,3,[1]),field(262,3,[32803]),field(271,2,b'Synthetic\0'),field(272,2,b'BoundsProbe\0'),field(273,4,[0]),field(274,3,[1]),field(277,3,[1]),field(278,4,[H]),field(279,4,[W*H*2]),field(284,3,[1]),field(33421,3,[2,2]),field(33422,1,[0,1,1,2]),field(50706,1,[1,4,0,0]),field(50707,1,[1,1,0,0]),field(50708,2,b'Synthetic Camera BoundsProbe\0'),field(50710,1,[0,1,2]),field(50711,3,[1]),field(50714,5,[(0,1)]),field(50717,4,[4095]),field(50718,5,[(1,1),(1,1)]),field(50719,4,[4,4]),field(50720,3,[56,40]),field(50721,10,[(1,1),(0,1),(0,1),(0,1),(1,1),(0,1),(0,1),(0,1),(1,1)]),field(50728,5,[(1,1),(1,1),(1,1)]),field(50778,3,[21]),field(50829,4,[0,0,H,W])]
preview=[field(254,4,[1]),field(256,4,[16]),field(257,4,[12]),field(258,3,[8,8,8]),field(259,3,[1]),field(262,3,[2]),field(273,4,[0]),field(277,3,[3]),field(278,4,[12]),field(279,4,[16*12*3]),field(284,3,[1])]
preview.extend([field(330,4,[0]),field(50706,1,[1,4,0,0]),field(50707,1,[1,1,0,0]),field(50708,2,b'Synthetic Camera BoundsProbe\0')])
raw.sort();preview.sort(); preoff=8; rawoff=preoff+2+12*len(preview)+4; dataoff=rawoff+2+12*len(raw)+4
extra=bytearray()
def ifd(entries,nextoff,strip):
 out=bytearray(P('H',len(entries)))
 for tag,typ,count,b in entries:
  if tag==273:b=P('I',strip)
  if tag==330:b=P('I',rawoff)
  if len(b)>4:
   if len(extra)%2:extra.append(0)
   value=P('I',dataoff+len(extra)); extra.extend(b)
  else:value=b.ljust(4,b'\0')
  out.extend(P('HHI',tag,typ,count)+value)
 out+=P('I',nextoff);return out
# Compute actual strip positions after external field storage; all fields are small and fixed.
b=ifd(preview,0,0);a=ifd(raw,0,0);strip=dataoff+len(extra);extra.clear();b=ifd(preview,0,strip+W*H*2);a=ifd(raw,0,strip)
assert dataoff+len(extra)==strip
pixels=P('H'*(W*H),*[((i*17)%4096) for i in range(W*H)])
(out / 'crop-preview.dng').write_bytes(P('2sHI',b'II',42,preoff)+b+a+extra+pixels+bytes([12,100,200])*(16*12))

# Additional tiny metadata-only fixtures for the bounded TIFF parser, never fed to AndroidX/native decoders.
def entry(tag, typ, count, value, endian='<'):
    return struct.pack(endian+'HHI',tag,typ,count)+value

def scalar_entry(tag, value, endian='<'):
    return entry(tag,4,1,struct.pack(endian+'I',value),endian)

def classic(entries, payload=b'', endian='<', first=8):
    return struct.pack(endian+'2sHI',b'II' if endian=='<' else b'MM',42,first)+struct.pack(endian+'H',len(entries))+b''.join(entries)+struct.pack(endian+'I',0)+payload
# Valid ordinary TIFF dimensions with 8192-byte unrelated description. It must be skipped, not allocated.
entries=[scalar_entry(256,2),scalar_entry(257,2),entry(270,2,8192,struct.pack('<I',8+2+3*12+4))]
(out/'bounded-valid-metadata.tif').write_bytes(classic(entries,b'A'*8191+b'\0'))
(out/'bounded-valid-big-endian.tif').write_bytes(classic([scalar_entry(256,2,'>'),scalar_entry(257,2,'>')],endian='>'))
# A first IFD outside a very small file, and an impossibly large declared component count.
(out/'bounded-invalid-offset.tif').write_bytes(struct.pack('<2sHI',b'II',42,0xfffffff0)+b'\0'*16)
(out/'bounded-invalid-count.tif').write_bytes(classic([entry(256,4,0x7fffffff,struct.pack('<I',38)),scalar_entry(257,2)]))
# Width is not a scalar: a valid in-file long array whose allocation must be skipped.
(out/'bounded-oversized-dimension.tif').write_bytes(classic([entry(256,4,17,struct.pack('<I',38)),scalar_entry(257,2)],struct.pack('<17I',*([2]*17))))
# A self-referencing IFD; the released reader's visited-offset guard must prevent a loop.
(out/'bounded-cycle.tif').write_bytes(classic([scalar_entry(256,2),scalar_entry(257,2),scalar_entry(330,8)]))
# 17 child IFDs fit in a few hundred bytes; independent IFD-attempt cap must reject traversal.
child=struct.pack('<H',2)+scalar_entry(256,2)+scalar_entry(257,2)+struct.pack('<I',0)
root_end=8+2+3*12+4
child_start=root_end+17*4
pointers=struct.pack('<17I',*[child_start+i*len(child) for i in range(17)])
(out/'bounded-many-ifds.tif').write_bytes(classic([scalar_entry(256,2),scalar_entry(257,2),entry(330,4,17,struct.pack('<I',root_end))],pointers+17*child))
# Small directory with many tiny unknown fields; read-call budget must reject before unbounded work.
(out/'bounded-read-budget.tif').write_bytes(classic([entry(65000,3,1,struct.pack('<H',1)+b'\0\0')]*1025))
for path in sorted(out.iterdir()):
    assert path.stat().st_size <= 4*1024*1024
    print(path.name, path.stat().st_size, hashlib.sha256(path.read_bytes()).hexdigest())

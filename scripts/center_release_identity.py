"""Validate release metadata and candidate identities for Center CI."""
import json, os, re, sys
from pathlib import Path
PACKAGE="com.apkhub.app"
CERT="cc2d43572db186ebbbd12a19ad13ff495a145853529a8514f62c62b111f63389"
VERSION_RE=r"(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)"
def version(s):
    if not isinstance(s,str) or not re.fullmatch(VERSION_RE,s):
        raise ValueError("Invalid version")
    return tuple(map(int,s.split(".")))
def identity(data, source, run):
    if data.get("packageName") != PACKAGE or data.get("certificateSha256") != CERT or data.get("sourceSha") != source or data.get("runId") != run:
        raise ValueError("Unexpected signed candidate identity")
    ver=data.get("versionName");version(ver)
    code=data.get("versionCode")
    if type(code) is not int or not 0 < code <= 2100000000:
        raise ValueError("Invalid version code")
    return ver, code
def release_identity(data):
    tag=data.get("tag_name")
    if data.get("draft") is not False or data.get("prerelease") is not False or not isinstance(tag,str) or not tag.startswith("v"):
        raise ValueError("Expected stable release")
    version(tag[1:])
    assets=[a for a in data.get("assets",[]) if a.get("name")=="phantom-center.apk"]
    if len(assets)!=1:
        raise ValueError("Expected one predecessor APK")
    digest=assets[0].get("digest");size=assets[0].get("size")
    if not isinstance(digest,str) or not re.fullmatch(r"sha256:[0-9a-f]{64}",digest) or type(size) is not int or not 0<size<=128*1024*1024:
        raise ValueError("Invalid predecessor digest or size")
    return tag,digest[7:],size
def badging(text):
    m=re.search(r"^package: name='([^']+)' versionCode='([1-9]\d*)' versionName='([^']+)'",text,re.M)
    if not m or m[1]!=PACKAGE or "application-debuggable" in text:
        raise ValueError("Unexpected APK identity")
    version(m[3]);return m[3],int(m[2])
def require_upgrade(before,after):
    if version(before[0])>=version(after[0]) or before[1]>=after[1]:
        raise ValueError("Non-increasing update")
if __name__=="__main__":
    cmd,path=sys.argv[1:3]
    if cmd=="candidate": print(*identity(json.loads(Path(path).read_text()),os.environ["CANDIDATE_SOURCE"],os.environ["CANDIDATE_RUN"]))
    elif cmd=="release": print(*release_identity(json.loads(Path(path).read_text())))
    elif cmd=="predecessor":
        before=badging(Path(path).read_text())
        require_upgrade(before,(os.environ["VERSION"],int(os.environ["CODE"])))
        print(*before)
    else: raise SystemExit("Unknown command")

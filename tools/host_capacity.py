"""Measure a clean Android build host. No source download or device access."""
import json
import os
from pathlib import Path
import platform
import shutil

def measure():
    ram = os.sysconf("SC_PHYS_PAGES") * os.sysconf("SC_PAGE_SIZE")
    for path in ("/sys/fs/cgroup/memory.max","/sys/fs/cgroup/memory/memory.limit_in_bytes"):
        cap=Path(path)
        if cap.is_file() and cap.read_text().strip().isdigit():
            ram=min(ram,int(cap.read_text().strip()))
    disk=shutil.disk_usage(".").free
    arch=platform.machine()
    blockers=[]
    if ram<64_000_000_000:
        blockers.append("less than 64 GB memory")
    if disk<400_000_000_000:
        blockers.append("less than 400 GB free storage")
    if platform.system()!="Linux" or arch!="x86_64":
        blockers.append("requires x86-64 Linux")
    return dict(os=platform.system(),arch=arch,cpus=len(os.sched_getaffinity(0)),
                ram_gb=round(ram/1e9,2),free_gb=round(disk/1e9,2),
                repo_tool=bool(shutil.which("repo")),clean_sync_capacity=not blockers,
                blockers=blockers,release_ready=False)

if __name__=="__main__":
    print(json.dumps(measure(),indent=2))

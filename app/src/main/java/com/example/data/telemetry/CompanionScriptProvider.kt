package com.example.data.telemetry

object CompanionScriptProvider {

    const val AGENT_FILENAME = "rigpulse_agent.py"
    const val QUICK_RUN_COMMAND = "pip install psutil && python3 rigpulse_agent.py"

    val PYTHON_AGENT_SCRIPT: String = """
#!/usr/bin/env python3
${"\"\"\""}
RigPulse Companion Agent (Windows / macOS / Linux)
Exposes cached real-time PC specs and hardware stats on http://0.0.0.0:8765/stats
${"\"\"\""}
import json
import platform
import shutil
import socket
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

try:
    import psutil
except ImportError:
    raise SystemExit("Please install psutil first: pip install psutil")

PORT = 8765
REFRESH_SEC = 1.0
HAS_NVIDIA = bool(shutil.which("nvidia-smi"))

_lock = threading.Lock()
_cached_stats = b"{}"
_prev_net = psutil.net_io_counters()
_prev_time = time.time()

# Prime CPU counters once so the first snapshot has real numbers
psutil.cpu_percent(interval=0.1, percpu=True)


def get_gpu():
    if not HAS_NVIDIA:
        return None
    try:
        out = subprocess.check_output(
            [
                "nvidia-smi",
                "--query-gpu=name,utilization.gpu,temperature.gpu,memory.used,memory.total,clocks.gr,power.draw",
                "--format=csv,noheader,nounits",
            ],
            stderr=subprocess.DEVNULL,
            timeout=1.5,
        ).decode().strip()
        if out:
            parts = [p.strip() for p in out.splitlines()[0].split(",")]
            return {
                "name": parts[0],
                "usage_percent": float(parts[1]),
                "temp_c": float(parts[2]),
                "vram_used_bytes": int(float(parts[3]) * 1024 * 1024),
                "vram_total_bytes": int(float(parts[4]) * 1024 * 1024),
                "clock_mhz": float(parts[5]),
                "power_watts": float(parts[6]) if parts[6] != "[N/A]" else None,
            }
    except Exception:
        pass
    return None


def get_local_ip():
    try:
        return socket.gethostbyname(socket.gethostname())
    except Exception:
        return "127.0.0.1"


def collect_stats():
    global _prev_net, _prev_time
    now = time.time()
    elapsed = max(now - _prev_time, 0.1)
    net = psutil.net_io_counters()
    if net is not None and _prev_net is not None:
        rx_bps = max(0, int((net.bytes_recv - _prev_net.bytes_recv) / elapsed))
        tx_bps = max(0, int((net.bytes_sent - _prev_net.bytes_sent) / elapsed))
    else:
        rx_bps = 0
        tx_bps = 0
    _prev_net, _prev_time = net, now

    freq = psutil.cpu_freq()
    vm = psutil.virtual_memory()
    sw = psutil.swap_memory()
    per_core = psutil.cpu_percent(interval=None, percpu=True)

    sensors = []
    cpu_temp = None
    if hasattr(psutil, "sensors_temperatures"):
        try:
            for group, entries in (psutil.sensors_temperatures() or {}).items():
                for e in entries:
                    if e.current is None:
                        continue
                    if cpu_temp is None and any(
                        k in (group + e.label).lower()
                        for k in ("cpu", "core", "package", "k10temp")
                    ):
                        cpu_temp = e.current
                    sensors.append({
                        "label": f"{group} {e.label}".strip(),
                        "value": f"{e.current:.1f} °C",
                        "category": "Thermal",
                        "warning": bool(e.high and e.current >= e.high),
                    })
        except Exception:
            pass

    disks = []
    for part in psutil.disk_partitions(all=False):
        try:
            u = psutil.disk_usage(part.mountpoint)
            disks.append({
                "name": part.device,
                "mount": part.mountpoint,
                "fstype": part.fstype,
                "used_bytes": u.used,
                "total_bytes": u.total,
            })
        except Exception:
            pass

    procs = []
    raw_procs = []
    for p in psutil.process_iter(["pid", "name", "cpu_percent", "memory_percent"]):
        try:
            info = p.info
            if info.get("pid") == 0:
                continue
            raw_procs.append(info)
        except Exception:
            pass

    for info in sorted(
        raw_procs,
        key=lambda x: x.get("cpu_percent") or 0.0,
        reverse=True,
    )[:8]:
        procs.append({
            "pid": info["pid"],
            "name": info.get("name") or "proc",
            "cpu_percent": round(info.get("cpu_percent") or 0.0, 1),
            "mem_percent": round(info.get("memory_percent") or 0.0, 1),
        })

    return {
        "system": {
            "hostname": socket.gethostname(),
            "os": f"{platform.system()} {platform.release()}",
            "os_version": platform.version(),
            "kernel": platform.release(),
            "arch": platform.machine(),
            "uptime_sec": int(now - psutil.boot_time()),
        },
        "cpu": {
            "model": platform.processor() or platform.machine(),
            "usage_percent": round(sum(per_core) / max(len(per_core), 1), 1),
            "physical_cores": psutil.cpu_count(logical=False) or len(per_core),
            "logical_cores": psutil.cpu_count(logical=True) or len(per_core),
            "freq_mhz": round(freq.current, 0) if freq else None,
            "max_freq_mhz": round(freq.max, 0) if freq and freq.max else None,
            "temp_c": cpu_temp,
            "per_core": [round(c, 1) for c in per_core],
        },
        "memory": {
            "used_bytes": vm.used,
            "total_bytes": vm.total,
            "available_bytes": vm.available,
            "swap_used_bytes": sw.used,
            "swap_total_bytes": sw.total,
        },
        "gpu": get_gpu(),
        "disks": disks,
        "network": {
            "interface": "LAN",
            "ip": get_local_ip(),
            "rx_bytes_per_sec": rx_bps,
            "tx_bytes_per_sec": tx_bps,
        },
        "sensors": sensors[:16],
        "processes": procs,
    }


def refresh_once():
    global _cached_stats
    payload = json.dumps(collect_stats(), separators=(",", ":")).encode("utf-8")
    with _lock:
        _cached_stats = payload


def refresh_loop():
    while True:
        time.sleep(REFRESH_SEC)
        try:
            refresh_once()
        except Exception:
            pass


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def _send_bytes(self, code, body=b"", content_type="application/json; charset=utf-8", head_only=False):
        try:
            self.send_response(code)
            if body or code == 200:
                self.send_header("Content-Type", content_type)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-store")
            self.send_header("Connection", "close")
            self.end_headers()
            if not head_only and body:
                self.wfile.write(body)
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, OSError):
            pass

    def _handle(self, head_only=False):
        path = self.path.split("?", 1)[0]
        if path.startswith("/stats"):
            with _lock:
                payload = _cached_stats
            self._send_bytes(200, payload, head_only=head_only)
        elif path == "/health":
            self._send_bytes(200, b'{"ok":true}', head_only=head_only)
        else:
            self._send_bytes(404, b"", head_only=head_only)

    def do_GET(self):
        self._handle(head_only=False)

    def do_HEAD(self):
        self._handle(head_only=True)

    def log_message(self, format, *args):
        return


class Server(ThreadingHTTPServer):
    allow_reuse_address = True
    daemon_threads = True


if __name__ == "__main__":
    refresh_once()
    threading.Thread(target=refresh_loop, daemon=True).start()
    print(f"RigPulse Agent listening on http://0.0.0.0:{PORT}/stats")
    Server(("0.0.0.0", PORT), Handler).serve_forever()
""".trimIndent()
}
